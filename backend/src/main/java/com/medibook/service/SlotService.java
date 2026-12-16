package com.medibook.service;

import com.medibook.dto.Api.*;
import com.medibook.entity.*;
import com.medibook.enums.AppointmentStatus;
import com.medibook.exception.ResourceNotFoundException;
import com.medibook.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
public class SlotService {
    static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");
    static final int MAX_DAYS = 31;
    static final int HORIZON_DAYS = 30;
    static final Duration NOTICE = Duration.ofHours(1);
    private static final Set<AppointmentStatus> BUSY =
            EnumSet.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED);

    private final DoctorRepository doctors;
    private final AvailabilityRepository availabilities;
    private final BlockedPeriodRepository blockedPeriods;
    private final AppointmentRepository appointments;

    public SlotService(DoctorRepository doctors, AvailabilityRepository availabilities,
                       BlockedPeriodRepository blockedPeriods, AppointmentRepository appointments) {
        this.doctors = doctors;
        this.availabilities = availabilities;
        this.blockedPeriods = blockedPeriods;
        this.appointments = appointments;
    }

    @Transactional(readOnly = true)
    public DoctorSlots slots(Long doctorId, String from, int days) {
        var doctor = doctors.visible(doctorId).orElseThrow(ResourceNotFoundException::new);
        return slots(doctor,from,days);
    }

    // Appelé dans une transaction, après contrôle de l'accès au médecin.
    DoctorSlots slots(Doctor doctor, String from, int days) {
        var today = LocalDate.now(ZONE);
        var start = date(from, today);
        if (days < 1 || days > MAX_DAYS) throw new IllegalArgumentException();
        if (start.isBefore(today) || start.isAfter(today.plusDays(HORIZON_DAYS))) throw new IllegalArgumentException();
        var end = start.plusDays(days - 1L);
        if (end.isAfter(today.plusDays(HORIZON_DAYS))) throw new IllegalArgumentException();

        var windows = availabilities.forDoctorBetween(doctor.getId(), start, end);
        var blocks = blockedPeriods.overlapping(doctor.getId(),
                start.atStartOfDay(ZONE).toInstant(), end.plusDays(1).atStartOfDay(ZONE).toInstant());
        var busy = appointments.busy(doctor.getId(),
                start.atStartOfDay(ZONE).toInstant(), end.plusDays(1).atStartOfDay(ZONE).toInstant(), BUSY);
        var fallback = doctor.getConsultationDurationMinutes() == null ? 30 : doctor.getConsultationDurationMinutes();
        var earliest = Instant.now().plus(NOTICE);

        var result = new ArrayList<SlotDay>();
        for (var date = start; !date.isAfter(end); date = date.plusDays(1)) {
            var slots = new ArrayList<SlotView>();
            for (var w : windows) {
                if (w.getDayOfWeek() != date.getDayOfWeek().getValue()) continue;
                if (date.isBefore(w.getValidFrom())) continue;
                if (w.getValidUntil() != null && date.isAfter(w.getValidUntil())) continue;
                var step = w.getSlotDurationMinutes() == null || w.getSlotDurationMinutes() < 1
                        ? fallback : w.getSlotDurationMinutes();
                var cursor = date.atTime(w.getStartTime()).atZone(ZONE);
                var limit = date.atTime(w.getEndTime()).atZone(ZONE);
                while (!cursor.plusMinutes(step).isAfter(limit)) {
                    var slotStart = cursor.toInstant();
                    var slotEnd = cursor.plusMinutes(step).toInstant();
                    cursor = cursor.plusMinutes(step);
                    if (slotStart.isBefore(earliest)) continue;
                    if (taken(slotStart, slotEnd, blocks)) continue;
                    if (taken(slotStart, slotEnd, busy)) continue;
                    slots.add(new SlotView(slotStart, slotEnd));
                }
            }
            slots.sort(Comparator.comparing(SlotView::start));
            result.add(new SlotDay(date, slots));
        }
        return new DoctorSlots(doctor.getId(), ZONE.getId(), result);
    }

    private static LocalDate date(String value, LocalDate today) {
        if (value == null || value.isBlank()) return today;
        try {
            return LocalDate.parse(value.strip());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException();
        }
    }

    private static boolean taken(Instant start, Instant end, List<BlockedPeriod> blocks) {
        for (var b : blocks) {
            if (start.isBefore(b.getEndDatetime()) && end.isAfter(b.getStartDatetime())) return true;
        }
        return false;
    }

    private static boolean taken(Instant start, Instant end, Collection<Appointment> busy) {
        for (var a : busy) {
            if (start.isBefore(a.getEndDatetime()) && end.isAfter(a.getStartDatetime())) return true;
        }
        return false;
    }
}
