package com.medibook.service;

import com.medibook.dto.Api.*;
import com.medibook.entity.Specialty;
import com.medibook.exception.DuplicateResourceException;
import com.medibook.exception.ResourceNotFoundException;
import com.medibook.mapper.Views;
import com.medibook.repository.SpecialtyRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class SpecialtyAdminService {
    private final SpecialtyRepository specialties;

    public SpecialtyAdminService(SpecialtyRepository specialties) {
        this.specialties = specialties;
    }

    @Transactional(readOnly = true)
    public List<SpecialtyAdminView> all() {
        return specialties.findAllByOrderByNameAsc().stream()
                .map(s -> Views.specialtyAdmin(s, specialties.doctorsUsing(s.getId())))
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
        saveUnique(s);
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
        saveUnique(s);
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

    private void saveUnique(Specialty s) {
        try {
            specialties.saveAndFlush(s);
        } catch (DataIntegrityViolationException e) {
            if (e.getMostSpecificCause() instanceof java.sql.SQLException sql && "23505".equals(sql.getSQLState()))
                throw new DuplicateResourceException();
            throw e;
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
