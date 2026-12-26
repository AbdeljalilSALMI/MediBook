package com.medibook.repository;

import com.medibook.entity.Doctor;
import com.medibook.enums.ApprovalStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.util.List;
import java.util.Optional;

public interface DoctorRepository extends JpaRepository<Doctor,Long> {
    String PUBLIC = "select d from Doctor d where d.active and d.user.enabled and d.specialty.active "
            + "and d.approvalStatus = com.medibook.enums.ApprovalStatus.APPROVED ";

    @EntityGraph(attributePaths = {"user","specialty"})
    @Query(PUBLIC + """
        and (:specialtyId is null or d.specialty.id = :specialtyId)
        and locate(lower(:name), lower(concat(d.user.firstName, ' ', d.user.lastName))) > 0
        order by d.id
        """)
    Page<Doctor> search(Long specialtyId, String name, Pageable pageable);


    @EntityGraph(attributePaths = {"user"})
    @Query("select d from Doctor d where lower(d.user.email) = lower(:email)")
    Optional<Doctor> byUserEmail(String email);

    String ASSIGNED = PUBLIC + """
        and exists (select 1 from DoctorSecretary ds where ds.doctor = d
            and ds.secretary.active and ds.secretary.user.email = :email)
        """;

    @EntityGraph(attributePaths = {"user","specialty"})
    @Query(ASSIGNED + " order by d.user.lastName, d.user.firstName, d.id")
    List<Doctor> assignedTo(String email);

    @EntityGraph(attributePaths = {"user","specialty"})
    @Query(ASSIGNED + " and d.id = :id")
    Optional<Doctor> assignedTo(String email, Long id);

    @EntityGraph(attributePaths = {"user","specialty"})
    @Query(PUBLIC + "and d.id = :id")
    Optional<Doctor> visible(Long id);

    // Administration : tous les comptes, les demandes les plus récentes d'abord.
    @EntityGraph(attributePaths = {"user","specialty"})
    @Query(value = """
        select d from Doctor d where (:status is null or d.approvalStatus = :status)
        order by d.createdAt desc, d.id desc
        """, countQuery = "select count(d) from Doctor d where (:status is null or d.approvalStatus = :status)")
    Page<Doctor> accounts(ApprovalStatus status, Pageable pageable);

    // Verrou : deux décisions simultanées sur le même compte sont traitées l'une après l'autre.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Doctor d where d.id = :id")
    Optional<Doctor> lockById(Long id);

    @Query("select d.specialty.id, count(d) from Doctor d group by d.specialty.id")
    List<Object[]> countBySpecialty();

    long countByApprovalStatus(ApprovalStatus status);

    long countByApprovalStatusAndUserEnabledTrue(ApprovalStatus status);
}
