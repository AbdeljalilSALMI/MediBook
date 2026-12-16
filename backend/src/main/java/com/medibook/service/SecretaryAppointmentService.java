package com.medibook.service;

import com.medibook.dto.Api.*;
import com.medibook.entity.*;
import com.medibook.enums.AppointmentStatus;
import com.medibook.exception.*;
import com.medibook.mapper.Views;
import com.medibook.repository.*;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.sql.SQLException;
import java.time.*;
import java.util.*;

@Service
public class SecretaryAppointmentService {
    private static final Set<AppointmentStatus> BUSY =
            EnumSet.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED);
    private static final String SLOT_TAKEN = "Ce créneau n’est plus disponible.";
    private static final String PATIENT_BUSY = "Ce patient a déjà un rendez-vous sur ce créneau.";

    private final DoctorRepository doctors;
    private final PatientRepository patients;
    private final AppointmentRepository appointments;
    private final UserRepository users;
    private final SlotService slots;
    private final EntityManager db;

    public SecretaryAppointmentService(DoctorRepository doctors, PatientRepository patients,
            AppointmentRepository appointments, UserRepository users, SlotService slots, EntityManager db) {
        this.doctors = doctors;
        this.patients = patients;
        this.appointments = appointments;
        this.users = users;
        this.slots = slots;
        this.db = db;
    }

    @Transactional(readOnly = true)
    public List<Card> doctors(String email) {
        return doctors.assignedTo(email).stream().map(Views::card).toList();
    }

    @Transactional(readOnly = true)
    public DoctorSlots slots(String email, Long doctorId, String date) {
        return slots.slots(assignedDoctor(email,doctorId),date,1);
    }

    @Transactional(readOnly = true)
    public List<PatientChoice> patients(String email, String q) {
        // Le rôle seul ne suffit pas si le profil secrétaire est désactivé.
        if (db.createQuery("select s.id from Secretary s where s.active and s.user.email = :email",Long.class)
                .setParameter("email",email).setMaxResults(1).getResultList().isEmpty()) {
            throw new ResourceNotFoundException();
        }
        String term = q.strip();
        if (term.length() < 2) return List.of();
        if (term.length() > 100) throw new IllegalArgumentException();
        return patients.search(term,PageRequest.of(0,20)).stream().map(patient -> {
            var user = patient.getUser();
            return new PatientChoice(patient.getId(),user.getFirstName(),user.getLastName(),user.getEmail());
        }).toList();
    }

    @Transactional
    public AppointmentView create(String email, SecretaryAppointmentForm data) {
        var doctor = assignedDoctor(email,data.doctorId());
        var patient = patients.findByIdAndUserEnabledTrue(data.patientId())
                .orElseThrow(ResourceNotFoundException::new);
        Instant start;
        LocalDate date;
        try {
            start = Instant.parse(data.start());
            date = start.atZone(SlotService.ZONE).toLocalDate();
        } catch (DateTimeException e) {
            throw new IllegalArgumentException();
        }
        var slot = slots.slots(doctor,date.toString(),1).days().getFirst().slots().stream()
                .filter(candidate -> candidate.start().equals(start))
                .findFirst().orElseThrow(() -> new AppointmentConflictException(SLOT_TAKEN));
        if (appointments.existsByPatientIdAndStartDatetimeLessThanAndEndDatetimeGreaterThanAndStatusIn(
                patient.getId(),slot.end(),slot.start(),BUSY)) {
            throw new AppointmentConflictException(PATIENT_BUSY);
        }

        var secretary = users.byEmail(email).orElseThrow(ResourceNotFoundException::new);
        var appointment = new Appointment();
        appointment.setDoctor(doctor);
        appointment.setPatient(patient);
        appointment.setStartDatetime(slot.start());
        appointment.setEndDatetime(slot.end());
        appointment.setConsultationPrice(doctor.getConsultationPrice());
        appointment.setStatus(AppointmentStatus.PENDING);
        appointment.setCreatedBy(secretary);
        try {
            appointments.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException e) {
            // Une réservation concurrente peut passer les vérifications avant nous.
            if (e.getMostSpecificCause() instanceof SQLException sql && "23P01".equals(sql.getSQLState())) {
                throw new AppointmentConflictException("Le médecin ou le patient n’est plus disponible sur ce créneau.");
            }
            throw e;
        }

        var history = new AppointmentHistory();
        history.setAppointment(appointment);
        history.setChangedBy(secretary);
        history.setAction("SECRETARY_CREATED");
        history.setNewStatus(appointment.getStatus());
        history.setNewStartDatetime(appointment.getStartDatetime());
        history.setNewEndDatetime(appointment.getEndDatetime());
        db.persist(history);
        return Views.appointment(appointment);
    }

    private Doctor assignedDoctor(String email, Long doctorId) {
        return doctors.assignedTo(email,doctorId).orElseThrow(ResourceNotFoundException::new);
    }
}
