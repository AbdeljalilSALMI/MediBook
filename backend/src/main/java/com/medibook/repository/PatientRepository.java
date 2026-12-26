package com.medibook.repository;

import com.medibook.entity.Patient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import java.util.List;
import java.util.Optional;

public interface PatientRepository extends JpaRepository<Patient,Long> {
    @EntityGraph(attributePaths = "user")
    @Query("""
        select p
        from Patient p join p.user u
        where u.enabled and (
            locate(lower(:q), lower(concat(u.firstName, ' ', u.lastName))) > 0 or
            locate(lower(:q), lower(concat(u.lastName, ' ', u.firstName))) > 0 or
            locate(lower(:q), lower(u.email)) > 0)
        order by u.lastName, u.firstName, p.id
        """)
    List<Patient> search(String q, Pageable pageable);

    String REGISTERED = """
        from Patient p join p.user u
        where locate(lower(:q), lower(concat(u.firstName, ' ', u.lastName))) > 0 or
              locate(lower(:q), lower(concat(u.lastName, ' ', u.firstName))) > 0 or
              locate(lower(:q), lower(u.email)) > 0
        """;

    // Administration : tous les patients inscrits, comptes désactivés compris.
    @EntityGraph(attributePaths = "user")
    @Query(value = "select p " + REGISTERED + " order by u.createdAt desc, p.id desc",
           countQuery = "select count(p) " + REGISTERED)
    Page<Patient> registered(String q, Pageable pageable);

    Optional<Patient> findByIdAndUserEnabledTrue(Long id);
}
