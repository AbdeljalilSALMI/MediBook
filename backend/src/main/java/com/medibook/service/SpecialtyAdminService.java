package com.medibook.service;

import com.medibook.dto.Api.*;
import com.medibook.entity.Specialty;
import com.medibook.exception.DuplicateResourceException;
import com.medibook.exception.ResourceNotFoundException;
import com.medibook.mapper.Views;
import com.medibook.repository.DoctorRepository;
import com.medibook.repository.SpecialtyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SpecialtyAdminService {
    private final SpecialtyRepository specialties;
    private final DoctorRepository doctors;

    public SpecialtyAdminService(SpecialtyRepository specialties, DoctorRepository doctors) {
        this.specialties = specialties;
        this.doctors = doctors;
    }

    @Transactional(readOnly = true)
    public List<SpecialtyAdminView> all() {
        Map<Long, Long> counts = doctors.countBySpecialty().stream()
                .collect(Collectors.toMap(row -> (Long) row[0], row -> (Long) row[1]));
        return specialties.findAllByOrderByNameAsc().stream()
                .map(s -> Views.specialtyAdmin(s, counts.getOrDefault(s.getId(), 0L)))
                .toList();
    }

    @Transactional
    public SpecialtyAdminView create(SpecialtyForm form) {
        String name = form.name().strip();
        if (specialties.existsByNameIgnoreCase(name)) throw new DuplicateResourceException();
        var s = new Specialty();
        s.setName(name);
        s.setDescription(blankToNull(form.description()));
        s.setActive(form.active() == null || form.active());
        specialties.save(s);
        return Views.specialtyAdmin(s, 0);
    }

    @Transactional
    public SpecialtyAdminView update(Long id, SpecialtyForm form) {
        var s = specialties.findById(id).orElseThrow(ResourceNotFoundException::new);
        String name = form.name().strip();
        if (specialties.existsByNameIgnoreCaseAndIdNot(name,id)) throw new DuplicateResourceException();
        s.setName(name);
        s.setDescription(blankToNull(form.description()));
        if (form.active() != null) s.setActive(form.active());
        return Views.specialtyAdmin(s, specialties.doctorsUsing(s.getId()));
    }

    @Transactional
    public SpecialtyAdminView deactivate(Long id) {
        var s = specialties.findById(id).orElseThrow(ResourceNotFoundException::new);
        s.setActive(false);
        return Views.specialtyAdmin(s, specialties.doctorsUsing(s.getId()));
    }

    @Transactional
    public SpecialtyAdminView activate(Long id) {
        var s = specialties.findById(id).orElseThrow(ResourceNotFoundException::new);
        s.setActive(true);
        return Views.specialtyAdmin(s, specialties.doctorsUsing(s.getId()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
