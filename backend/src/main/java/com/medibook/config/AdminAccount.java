package com.medibook.config;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crée un administrateur avec un mot de passe connu, à partir de ADMIN_EMAIL et ADMIN_PASSWORD (profil dev).
 * Passe après DevData, qui ne peuple la base que si elle est vide. Un compte existant n'est jamais modifié.
 */
@Component
@Order(2)
@Profile("dev & !prod & !production")
public class AdminAccount implements CommandLineRunner {
    private final JdbcTemplate db;
    private final BCryptPasswordEncoder encoder;
    @Value("${ADMIN_EMAIL:}") private String email;
    @Value("${ADMIN_PASSWORD:}") private String password;

    public AdminAccount(JdbcTemplate db, BCryptPasswordEncoder encoder) {
        this.db = db;
        this.encoder = encoder;
    }

    @Override @Transactional
    public void run(String... args) {
        if (email.isBlank() && password.isBlank()) return;
        if (password.length()<8 || password.getBytes(StandardCharsets.UTF_8).length>72
                || !email.matches("[^@ ]+@[^@ ]+\\.[^@ ]+"))
            throw new IllegalArgumentException("Configuration administrateur invalide");
        String address = email.toLowerCase(Locale.ROOT);
        if (db.queryForObject("select exists(select 1 from users where lower(email)=?)",Boolean.class,address)) return;
        long id = db.queryForObject("""
            insert into users(first_name,last_name,email,password_hash,phone)
            values('Admin','MediBook',?,?,'0000000000') returning id
            """,Long.class,address,encoder.encode(password));
        db.update("insert into user_roles select ?,id from roles where name='ADMIN'",id);
    }
}
