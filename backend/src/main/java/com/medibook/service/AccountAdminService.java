package com.medibook.service;

import com.medibook.dto.Api.*;
import com.medibook.entity.Doctor;
import com.medibook.enums.ApprovalStatus;
import com.medibook.exception.AccountStateException;
import com.medibook.exception.ResourceNotFoundException;
import com.medibook.mapper.Views;
import com.medibook.repository.DoctorRepository;
import com.medibook.repository.PatientRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountAdminService {
    private static final int SIZE = 10;

    private final DoctorRepository doctors;
    private final PatientRepository patients;

    public AccountAdminService(DoctorRepository doctors, PatientRepository patients) {
        this.doctors = doctors;
        this.patients = patients;
    }

    @Transactional(readOnly = true)
    public AdminStats stats() {
        return new AdminStats(doctors.countByApprovalStatus(ApprovalStatus.PENDING),
                doctors.countByApprovalStatusAndUserEnabledTrue(ApprovalStatus.APPROVED), patients.count());
    }

    @Transactional(readOnly = true)
    public DoctorAccounts doctors(ApprovalStatus status, int page) {
        if (page < 0 || page > 100_000) throw new IllegalArgumentException();
        var result = doctors.accounts(status, PageRequest.of(page, SIZE)).map(Views::doctorAccount);
        return new DoctorAccounts(result.getContent(), result.getTotalPages(), result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public Patients patients(String q, int page) {
        if (page < 0 || page > 100_000 || q.length() > 255) throw new IllegalArgumentException();
        var result = patients.registered(q.strip(), PageRequest.of(page, SIZE)).map(Views::patient);
        return new Patients(result.getContent(), result.getTotalPages(), result.getTotalElements());
    }

    // Une demande refusée peut encore être acceptée, par exemple après vérification des informations.
    @Transactional
    public DoctorAccountView approve(Long id) {
        var d = locked(id);
        if (d.getApprovalStatus() == ApprovalStatus.APPROVED) throw new AccountStateException();
        d.setApprovalStatus(ApprovalStatus.APPROVED);
        d.getUser().setEnabled(true);
        return Views.doctorAccount(d);
    }

    @Transactional
    public DoctorAccountView reject(Long id) {
        var d = locked(id);
        if (d.getApprovalStatus() != ApprovalStatus.PENDING) throw new AccountStateException();
        d.setApprovalStatus(ApprovalStatus.REJECTED);
        return Views.doctorAccount(d);
    }

    // Désactiver ferme la connexion et retire le médecin de l'annuaire, sans rien supprimer.
    @Transactional
    public DoctorAccountView setEnabled(Long id, boolean enabled) {
        var d = locked(id);
        if (d.getApprovalStatus() != ApprovalStatus.APPROVED || d.getUser().getEnabled() == enabled)
            throw new AccountStateException();
        d.getUser().setEnabled(enabled);
        return Views.doctorAccount(d);
    }

    private Doctor locked(Long id) {
        return doctors.lockById(id).orElseThrow(ResourceNotFoundException::new);
    }
}
