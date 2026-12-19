package com.medibook;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * US02 : connexion et gestion des rôles. Un compte se connecte avec un seul formulaire,
 * la réponse indique ses rôles et chaque espace reste fermé aux autres rôles.
 */
@SpringBootTest(properties={"spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/medibook_test}"})
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class AuthRoleTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate db;
    @Autowired BCryptPasswordEncoder encoder;
    @Autowired jakarta.persistence.EntityManager em;

    static final String PASSWORD = "TestCase123";

    long account(String email, boolean enabled, String... roles) {
        long id = db.queryForObject("""
            insert into users(first_name,last_name,email,phone,password_hash,enabled)
            values('Nora','Demo',?,'0000000000',?,?) returning id
            """,Long.class,email,encoder.encode(PASSWORD),enabled);
        for (String role : roles) {
            db.update("insert into user_roles select ?,id from roles where name=?",id,role);
        }
        return id;
    }

    String token(String email) throws Exception {
        var body = json.writeValueAsString(Map.of("email",email,"password",PASSWORD));
        var result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    org.springframework.test.web.servlet.ResultActions login(String email) throws Exception {
        var body = json.writeValueAsString(Map.of("email",email,"password",PASSWORD));
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    org.springframework.test.web.servlet.ResultActions read(String url, String jwt) throws Exception {
        return mvc.perform(get(url).header("Authorization","Bearer "+jwt));
    }

    @Test void loginReturnsRoles() throws Exception {
        account("admin@example.test",true,"ADMIN");
        login("admin@example.test").andExpect(status().isOk())
            .andExpect(jsonPath("$.token").exists())
            .andExpect(jsonPath("$.roles.length()").value(1))
            .andExpect(jsonPath("$.roles[0]").value("ADMIN"));
    }

    @Test void loginReturnsEveryRoleOfTheAccount() throws Exception {
        account("double@example.test",true,"PATIENT","DOCTOR");
        login("double@example.test").andExpect(status().isOk())
            .andExpect(jsonPath("$.roles.length()").value(2));
    }

    @Test void accountWithoutRoleIsRefused() throws Exception {
        account("sansrole@example.test",true);
        login("sansrole@example.test").andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test void disabledAccountIsRefused() throws Exception {
        account("ferme@example.test",false,"PATIENT");
        login("ferme@example.test").andExpect(status().isUnauthorized());
    }

    @Test void unknownEmailIsRefused() throws Exception {
        login("inconnu@example.test").andExpect(status().isUnauthorized());
    }

    @Test void eachRoleReadsItsOwnAccount() throws Exception {
        for (String role : List.of("PATIENT","DOCTOR","SECRETARY","ADMIN")) {
            String email = role.toLowerCase(Locale.ROOT)+"@example.test";
            account(email,true,role);
            read("/api/auth/me",token(email)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.roles[0]").value(role))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        }
    }

    @Test void patientCannotOpenDoctorSpace() throws Exception {
        account("patient@example.test",true,"PATIENT");
        read("/api/doctor/availability",token("patient@example.test")).andExpect(status().isForbidden());
    }

    @Test void doctorCannotOpenPatientSpace() throws Exception {
        account("medecin@example.test",true,"DOCTOR");
        read("/api/appointments",token("medecin@example.test")).andExpect(status().isForbidden());
    }

    @Test void secretaryCannotOpenAdminSpace() throws Exception {
        account("secretariat@example.test",true,"SECRETARY");
        read("/api/admin/specialties",token("secretariat@example.test")).andExpect(status().isForbidden());
    }

    @Test void adminCannotOpenSecretarySpace() throws Exception {
        account("administration@example.test",true,"ADMIN");
        read("/api/secretary/patients?q=no",token("administration@example.test")).andExpect(status().isForbidden());
    }

    @Test void newRoleAppliesWithoutLoggingInAgain() throws Exception {
        long id = account("promu@example.test",true,"PATIENT");
        String jwt = token("promu@example.test");
        read("/api/admin/specialties",jwt).andExpect(status().isForbidden());
        db.update("insert into user_roles select ?,id from roles where name='ADMIN'",id);
        em.clear(); // le rôle est relu en base à chaque requête, pas gardé dans le jeton
        read("/api/admin/specialties",jwt).andExpect(status().isOk());
    }

    @Test void disabledAfterLoginLosesAccess() throws Exception {
        long id = account("revoque@example.test",true,"PATIENT");
        String jwt = token("revoque@example.test");
        read("/api/auth/me",jwt).andExpect(status().isOk());
        db.update("update users set enabled=false where id=?",id);
        em.clear();
        read("/api/auth/me",jwt).andExpect(status().isUnauthorized());
    }
}
