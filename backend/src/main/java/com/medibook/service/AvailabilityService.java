package com.medibook.service;

import com.medibook.dto.Api.*;
import com.medibook.entity.*;
import com.medibook.exception.AvailabilityOverlapException;
import com.medibook.exception.ResourceNotFoundException;
import com.medibook.mapper.Views;
import com.medibook.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.List;

@Service
public class AvailabilityService {
    private static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");
    private final AvailabilityRepository availabilities;
    private final BlockedPeriodRepository blockedPeriods;
    private final DoctorRepository doctors;
    private final UserRepository users;

    public AvailabilityService(AvailabilityRepository availabilities, BlockedPeriodRepository blockedPeriods,
                               DoctorRepository doctors, UserRepository users) {
        this.availabilities = availabilities;
        this.blockedPeriods = blockedPeriods;
        this.doctors = doctors;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public AvailabilityBoard board(String email) {
        return new AvailabilityBoard(availabilities.mine(email).stream().map(Views::availability).toList(),
                blockedPeriods.mine(email).stream().map(Views::blocked).toList());
    }

    @Transactional
    public AvailabilityView add(String email, AvailabilityForm form) {
        LocalTime start = LocalTime.parse(form.startTime());
        LocalTime end = LocalTime.parse(form.endTime());
        if (!end.isAfter(start)) throw new IllegalArgumentException();
        if (Duration.between(start,end).toMinutes() < form.slotDurationMinutes()) throw new IllegalArgumentException();
        LocalDate from = form.validFrom() == null ? LocalDate.now(ZONE) : form.validFrom();
        if (form.validUntil() != null && form.validUntil().isBefore(from)) throw new IllegalArgumentException();
        LocalDate until = form.validUntil() == null ? LocalDate.of(9999, 12, 31) : form.validUntil();
        if (availabilities.overlapping(email,form.dayOfWeek(),start,end,from,until) > 0) throw new AvailabilityOverlapException();
        var a = new Availability();
        a.setDoctor(doctor(email));
        a.setDayOfWeek(form.dayOfWeek());
        a.setStartTime(start);
        a.setEndTime(end);
        a.setSlotDurationMinutes(form.slotDurationMinutes());
        a.setValidFrom(from);
        a.setValidUntil(form.validUntil());
        availabilities.save(a);
        return Views.availability(a);
    }

    @Transactional
    public void remove(String email, Long id) {
        var a = availabilities.findById(id)
                .filter(x -> x.getDoctor().getUser().getEmail().equalsIgnoreCase(email))
                .orElseThrow(ResourceNotFoundException::new);
        a.setActive(false);
    }

    @Transactional
    public BlockedPeriodView block(String email, BlockedPeriodForm form) {
        Instant start = instant(form.start());
        Instant end = instant(form.end());
        if (!end.isAfter(start)) throw new IllegalArgumentException();
        var b = new BlockedPeriod();
        b.setDoctor(doctor(email));
        b.setStartDatetime(start);
        b.setEndDatetime(end);
        b.setReason(form.reason() == null || form.reason().isBlank() ? null : form.reason().strip());
        b.setCreatedBy(users.byEmail(email).orElseThrow(ResourceNotFoundException::new));
        blockedPeriods.save(b);
        return Views.blocked(b);
    }

    @Transactional
    public void unblock(String email, Long id) {
        var b = blockedPeriods.findById(id)
                .filter(x -> x.getDoctor().getUser().getEmail().equalsIgnoreCase(email))
                .orElseThrow(ResourceNotFoundException::new);
        blockedPeriods.delete(b);
    }

    private Doctor doctor(String email) {
        return doctors.byUserEmail(email).orElseThrow(ResourceNotFoundException::new);
    }

    private static Instant instant(String value) {
        try {
            return LocalDateTime.parse(value).atZone(ZONE).toInstant();
        } catch (java.time.format.DateTimeParseException e) {
            throw new IllegalArgumentException();
        }
    }
}
