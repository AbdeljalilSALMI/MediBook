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
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Inscription des médecins et validation des comptes par l'administrateur. */
@SpringBootTest(properties={"spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/medibook_test}"})
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class AdminDoctorTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate db;
    @Autowired BCryptPasswordEncoder encoder;

    static final String PASSWORD = "TestCase123";
    static final String DOCTOR = "lina@doctors.test";

    ResultActions post_(String url, Object body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    ResultActions login(String email, String password) throws Exception {
        return post_("/api/auth/login",Map.of("email",email,"password",password));
    }

    Map<String,Object> form() {
        long spec = db.queryForObject("insert into specialties(name) values('Cardiologie') returning id",Long.class);
        var form = new HashMap<String,Object>(Map.of("firstName","Lina","lastName","Demo","email",DOCTOR,
                "phone","0600000000","password",PASSWORD,"specialtyId",spec));
        form.putAll(Map.of("licenseNumber","MA-1234","professionalAddress","1 avenue des Jardins",
                "city","Rabat","consultationPrice",300,"yearsOfExperience",7));
        return form;
    }

    String admin() throws Exception {
        long id = db.queryForObject("""
            insert into users(first_name,last_name,email,phone,password_hash)
            values('Admin','Demo','admin@example.test','0000000000',?) returning id
            """,Long.class,encoder.encode(PASSWORD));
        db.update("insert into user_roles select ?,id from roles where name='ADMIN'",id);
        var result = login("admin@example.test",PASSWORD).andExpect(status().isOk()).andReturn();
        return "Bearer "+json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    long register() throws Exception {
        post_("/api/auth/register-doctor",form()).andExpect(status().isCreated())
            .andExpect(jsonPath("$.roles[0]").value("DOCTOR"));
        return db.queryForObject("select d.id from doctors d join users u on u.id=d.user_id where u.email=?",
                Long.class,DOCTOR);
    }

    ResultActions decide(long id, String action, String jwt) throws Exception {
        return mvc.perform(post("/api/admin/doctors/"+id+"/"+action).header("Authorization",jwt));
    }

    @Test void pendingDoctorIsHiddenAndCannotLogIn() throws Exception {
        long id = register();
        login(DOCTOR,PASSWORD).andExpect(status().isForbidden());
        login(DOCTOR,"MauvaisMotDePasse").andExpect(status().isUnauthorized());
        mvc.perform(get("/api/doctors/"+id)).andExpect(status().isNotFound());
    }

    @Test void approvalOpensTheAccount() throws Exception {
        long id = register();
        String jwt = admin();
        mvc.perform(get("/api/admin/doctors?status=PENDING").header("Authorization",jwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].licenseNumber").value("MA-1234"));
        decide(id,"approve",jwt).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        login(DOCTOR,PASSWORD).andExpect(status().isOk());
        mvc.perform(get("/api/doctors/"+id)).andExpect(status().isOk());
        decide(id,"approve",jwt).andExpect(status().isConflict());
    }

    @Test void rejectionKeepsTheAccountClosed() throws Exception {
        long id = register();
        String jwt = admin();
        decide(id,"reject",jwt).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"));
        login(DOCTOR,PASSWORD).andExpect(status().isForbidden());
        decide(id,"enable",jwt).andExpect(status().isConflict());
    }

    @Test void disableThenEnable() throws Exception {
        long id = register();
        String jwt = admin();
        decide(id,"approve",jwt).andExpect(status().isOk());
        decide(id,"disable",jwt).andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
        login(DOCTOR,PASSWORD).andExpect(status().isUnauthorized());
        decide(id,"enable",jwt).andExpect(status().isOk());
        login(DOCTOR,PASSWORD).andExpect(status().isOk());
    }

    @Test void adminListsPatients() throws Exception {
        post_("/api/auth/register",Map.of("firstName","Nora","lastName","Demo","email","nora@example.test",
                "phone","0600000000","password",PASSWORD)).andExpect(status().isCreated());
        String jwt = admin();
        mvc.perform(get("/api/admin/patients?q=nora").header("Authorization",jwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].email").value("nora@example.test"));
        mvc.perform(get("/api/admin/stats").header("Authorization",jwt))
            .andExpect(status().isOk()).andExpect(jsonPath("$.patients").value(1));
    }

    @Test void adminRoutesAreClosedToOthers() throws Exception {
        mvc.perform(get("/api/admin/patients")).andExpect(status().isUnauthorized());
    }
}
