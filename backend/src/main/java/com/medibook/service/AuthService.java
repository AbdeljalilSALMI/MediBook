package com.medibook.service;

import com.medibook.dto.Api.*;
import com.medibook.entity.*;
import com.medibook.enums.ApprovalStatus;
import com.medibook.enums.Role;
import com.medibook.exception.AccountNotApprovedException;
import com.medibook.exception.EmailAlreadyExistsException;
import com.medibook.mapper.Views;
import com.medibook.repository.DoctorRepository;
import com.medibook.repository.SpecialtyRepository;
import com.medibook.repository.UserRepository;
import com.medibook.security.JwtService;
import jakarta.persistence.EntityManager;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.nio.charset.StandardCharsets;

@Service
public class AuthService {
    private final UserRepository users;
    private final DoctorRepository doctors;
    private final SpecialtyRepository specialties;
    private final EntityManager db;
    private final BCryptPasswordEncoder encoder;
    private final AuthenticationManager manager;
    private final JwtService jwt;

    public AuthService(UserRepository users, DoctorRepository doctors, SpecialtyRepository specialties, EntityManager db, BCryptPasswordEncoder encoder,
                       AuthenticationManager manager, JwtService jwt) {
        this.users = users;
        this.doctors = doctors;
        this.specialties = specialties;
        this.db = db;
        this.encoder = encoder;
        this.manager = manager;
        this.jwt = jwt;
    }

    @Transactional
    public Account register(Register data) {
        var u = createUser(data.firstName(), data.lastName(), data.email(), data.phone(), data.password(), true);
        assign(u, Role.PATIENT);
        var patient = new Patient();
        patient.setUser(u);
        db.persist(patient);
        return Views.account(u);
    }

    // Le compte médecin reste fermé (enabled = false) tant que l'administrateur ne l'a pas accepté.
    @Transactional
    public Account registerDoctor(DoctorRegister data) {
        var specialty = specialties.findById(data.specialtyId()).filter(Specialty::getActive)
                .orElseThrow(IllegalArgumentException::new);
        var u = createUser(data.firstName(), data.lastName(), data.email(), data.phone(), data.password(), false);
        assign(u, Role.DOCTOR);
        var doctor = new Doctor();
        doctor.setUser(u);
        doctor.setSpecialty(specialty);
        doctor.setLicenseNumber(data.licenseNumber().strip());
        doctor.setProfessionalAddress(data.professionalAddress().strip());
        doctor.setCity(data.city().strip());
        doctor.setConsultationPrice(data.consultationPrice());
        doctor.setYearsOfExperience(data.yearsOfExperience());
        doctor.setBiography(data.biography() == null || data.biography().isBlank() ? null : data.biography().strip());
        doctor.setApprovalStatus(ApprovalStatus.PENDING);
        db.persist(doctor);
        return Views.account(u);
    }

    private User createUser(String firstName, String lastName, String rawEmail, String phone,
                            String password, boolean enabled) {
        String email = rawEmail.toLowerCase(Locale.ROOT);
        if (users.byEmail(email).isPresent()) throw new EmailAlreadyExistsException();
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) throw new IllegalArgumentException();
        var u = new User();
        u.setFirstName(firstName.strip());
        u.setLastName(lastName.strip());
        u.setPhone(phone);
        u.setPasswordHash(encoder.encode(password));
        u.setEmail(email);
        u.setEnabled(enabled);
        try {
            users.saveAndFlush(u);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            if (e.getMostSpecificCause() instanceof java.sql.SQLException sql && "23505".equals(sql.getSQLState()))
                throw new EmailAlreadyExistsException();
            throw e;
        }
        return u;
    }

    private void assign(User u, Role name) {
        var role = db.createQuery("from RoleEntity where name = :name", RoleEntity.class)
                .setParameter("name",name).getSingleResult();
        db.persist(u.assign(role));
    }

    public Token login(Login data) {
        if (data.password().getBytes(StandardCharsets.UTF_8).length > 72) throw new BadCredentialsException("Invalide");
        Authentication auth;
        try {
            auth = manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(data.email(),data.password()));
        } catch (DisabledException e) {
            explainClosedDoctorAccount(data);
            throw e;
        }
        var user = users.byEmail(auth.getName()).orElseThrow(() -> new BadCredentialsException("Invalide"));
        var roles = user.roles();
        // US02 : un compte sans rôle n’a aucun espace à ouvrir, la connexion est refusée comme un mauvais mot de passe.
        if (roles.isEmpty()) throw new BadCredentialsException("Invalide");
        // Les rôles partent avec la réponse pour que l’interface ouvre le bon espace. Ils ne sont pas dans le jeton :
        // ils sont relus en base à chaque requête, un changement de rôle s’applique donc tout de suite.
        return new Token(jwt.issue(user.getEmail()), roles);
    }

    // Le motif n'est donné qu'à la personne qui connaît le mot de passe, pour ne pas révéler quels comptes existent.
    private void explainClosedDoctorAccount(Login data) {
        var user = users.byEmail(data.email()).orElse(null);
        if (user == null || !encoder.matches(data.password(), user.getPasswordHash())) return;
        var status = doctors.byUserEmail(data.email()).map(Doctor::getApprovalStatus).orElse(null);
        if (status == ApprovalStatus.PENDING)
            throw new AccountNotApprovedException("Votre demande d'inscription est en attente de validation par l'administrateur.");
        if (status == ApprovalStatus.REJECTED)
            throw new AccountNotApprovedException("Votre demande d'inscription a été refusée par l'administrateur.");
    }

    public Account me(String email) { return Views.account(users.byEmail(email).orElseThrow()); }
}
