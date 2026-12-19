package com.medibook.service;

import com.medibook.dto.Api.*;
import com.medibook.entity.*;
import com.medibook.enums.Role;
import com.medibook.exception.EmailAlreadyExistsException;
import com.medibook.mapper.Views;
import com.medibook.repository.UserRepository;
import com.medibook.security.JwtService;
import jakarta.persistence.EntityManager;
import org.springframework.security.authentication.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.nio.charset.StandardCharsets;

@Service
public class AuthService {
    private final UserRepository users;
    private final EntityManager db;
    private final BCryptPasswordEncoder encoder;
    private final AuthenticationManager manager;
    private final JwtService jwt;

    public AuthService(UserRepository users, EntityManager db, BCryptPasswordEncoder encoder,
                       AuthenticationManager manager, JwtService jwt) {
        this.users = users;
        this.db = db;
        this.encoder = encoder;
        this.manager = manager;
        this.jwt = jwt;
    }

    @Transactional
    public Account register(Register data) {
        String email = data.email().toLowerCase(Locale.ROOT);
        if (users.byEmail(email).isPresent()) throw new EmailAlreadyExistsException();
        if (data.password().getBytes(StandardCharsets.UTF_8).length > 72) throw new IllegalArgumentException();
        var u = new User();
        u.setFirstName(data.firstName().strip());
        u.setLastName(data.lastName().strip());
        u.setPhone(data.phone());
        u.setPasswordHash(encoder.encode(data.password()));
        u.setEmail(email);
        try {
            users.saveAndFlush(u);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            if (e.getMostSpecificCause() instanceof java.sql.SQLException sql && "23505".equals(sql.getSQLState()))
                throw new EmailAlreadyExistsException();
            throw e;
        }
        var role = db.createQuery("from RoleEntity where name = :name", RoleEntity.class)
                .setParameter("name",Role.PATIENT).getSingleResult();
        db.persist(u.assign(role));
        var patient = new Patient();
        patient.setUser(u);
        db.persist(patient);
        return Views.account(u);
    }

    public Token login(Login data) {
        if (data.password().getBytes(StandardCharsets.UTF_8).length > 72) throw new BadCredentialsException("Invalide");
        var auth = manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(data.email(),data.password()));
        var user = users.byEmail(auth.getName()).orElseThrow(() -> new BadCredentialsException("Invalide"));
        var roles = user.roles();
        // US02 : un compte sans rôle n’a aucun espace à ouvrir, la connexion est refusée comme un mauvais mot de passe.
        if (roles.isEmpty()) throw new BadCredentialsException("Invalide");
        // Les rôles partent avec la réponse pour que l’interface ouvre le bon espace. Ils ne sont pas dans le jeton :
        // ils sont relus en base à chaque requête, un changement de rôle s’applique donc tout de suite.
        return new Token(jwt.issue(user.getEmail()), roles);
    }

    public Account me(String email) { return Views.account(users.byEmail(email).orElseThrow()); }
}
