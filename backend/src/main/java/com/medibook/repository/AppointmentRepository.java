package com.medibook.repository;

import com.medibook.entity.Appointment;
import com.medibook.enums.AppointmentStatus;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment,Long> {
    @EntityGraph(attributePaths = {"doctor","doctor.user","doctor.specialty"})
    @Query("""
        select a from Appointment a
        where a.patient.user.email = :email
        order by a.startDatetime desc
        """)
    Page<Appointment> mine(String email, Pageable pageable);

    @EntityGraph(attributePaths = {"doctor","doctor.user","doctor.specialty"})
    @Query("""
        select a from Appointment a
        where a.patient.user.email = :email
          and a.startDatetime >= :now
          and a.status in :statuses
        order by a.startDatetime asc
        """)
    Page<Appointment> upcoming(String email, Instant now, Collection<AppointmentStatus> statuses, Pageable pageable);

    @EntityGraph(attributePaths = {"doctor","doctor.user","doctor.specialty"})
    @Query("""
        select a from Appointment a
        where a.patient.user.email = :email
          and (a.startDatetime < :now or a.status not in :statuses)
        order by a.startDatetime desc
        """)
    Page<Appointment> past(String email, Instant now, Collection<AppointmentStatus> statuses, Pageable pageable);

    @Query("""
        select a from Appointment a
        where a.doctor.id = :doctorId
          and a.startDatetime < :until and a.endDatetime > :from
          and a.status in :statuses
        """)
    List<Appointment> busy(Long doctorId, Instant from, Instant until, Collection<AppointmentStatus> statuses);

    boolean existsByPatientIdAndStartDatetimeLessThanAndEndDatetimeGreaterThanAndStatusIn(
            Long patientId, Instant until, Instant from, Collection<AppointmentStatus> statuses);
}
