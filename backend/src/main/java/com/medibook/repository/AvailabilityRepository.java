package com.medibook.repository;

import com.medibook.entity.Availability;
import org.springframework.data.jpa.repository.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface AvailabilityRepository extends JpaRepository<Availability,Long> {
    @Query("""
        select a from Availability a
        where a.doctor.user.email = :email and a.active
        order by a.dayOfWeek, a.startTime
        """)
    List<Availability> mine(String email);

    @Query("""
        select a from Availability a
        where a.doctor.id = :doctorId and a.active
          and a.validFrom <= :until
          and (a.validUntil is null or a.validUntil >= :from)
        order by a.dayOfWeek, a.startTime
        """)
    List<Availability> forDoctorBetween(Long doctorId, LocalDate from, LocalDate until);

    @Query("""
        select count(a) from Availability a
        where a.doctor.user.email = :email and a.active
          and a.dayOfWeek = :dayOfWeek
          and a.startTime < :endTime and a.endTime > :startTime
          and a.validFrom <= :validUntil
          and (a.validUntil is null or a.validUntil >= :validFrom)
        """)
    long overlapping(String email, int dayOfWeek, LocalTime startTime, LocalTime endTime,
                     LocalDate validFrom, LocalDate validUntil);
}
