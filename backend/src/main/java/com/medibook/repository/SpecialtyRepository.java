package com.medibook.repository;

import com.medibook.entity.Specialty;
import org.springframework.data.jpa.repository.*;
import java.util.List;

public interface SpecialtyRepository extends JpaRepository<Specialty,Long> {
    List<Specialty> findByActiveTrueOrderByName();

    List<Specialty> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    @Query("select count(d) from Doctor d where d.specialty.id = :id")
    long doctorsUsing(Long id);
}
