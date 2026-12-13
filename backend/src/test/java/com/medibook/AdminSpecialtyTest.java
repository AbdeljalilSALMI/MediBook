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

@SpringBootTest(properties={"spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/medibook_test}"})
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class AdminSpecialtyTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate db;
    @Autowired BCryptPasswordEncoder encoder;

    static final String PASSWORD = "TestCase123";

    long user(String firstName, String email) {
        return db.queryForObject("""
            insert into users(first_name,last_name,email,phone,password_hash)
            values(?,'Demo',?,'0000000000',?) returning id
            """,Long.class,firstName,email,encoder.encode(PASSWORD));
    }

    long admin(String email) {
        long id = user("Admin",email);
        db.update("insert into user_roles select ?,id from roles where name='ADMIN'",id);
        return id;
    }

    long patient(String email) {
        long id = user("Nora",email);
        db.update("insert into user_roles select ?,id from roles where name='PATIENT'",id);
        db.update("insert into patients(user_id) values(?)",id);
        return id;
    }

    long doctor(String email, String specialty) {
        long id = user("Lina",email);
        db.update("insert into user_roles select ?,id from roles where name='DOCTOR'",id);
        long spec = db.queryForObject("insert into specialties(name) values(?) returning id",Long.class,specialty);
        db.update("""
            insert into doctors(user_id,specialty_id,professional_address,city,consultation_price,years_of_experience)
            values(?,?,'Cabinet','Rabat',300,7)
            """,id,spec);
        return spec;
    }

    String token(String email) throws Exception {
        var body = json.writeValueAsString(Map.of("email",email,"password",PASSWORD));
        var result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    static final String CARDIO = """
        {"name":"Cardiologie","description":"Coeur et vaisseaux","active":true}
        """;

    @Test void requiresLogin() throws Exception {
        mvc.perform(get("/api/admin/specialties")).andExpect(status().isUnauthorized());
    }

    @Test void patientIsForbidden() throws Exception {
        patient("nora@example.test");
        String jwt = token("nora@example.test");
        mvc.perform(get("/api/admin/specialties").header("Authorization","Bearer "+jwt))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/specialties").header("Authorization","Bearer "+jwt)
                .contentType(MediaType.APPLICATION_JSON).content(CARDIO))
            .andExpect(status().isForbidden());
    }

    @Test void listsAllSpecialtiesWithDoctorCount() throws Exception {
        admin("admin@example.test");
        doctor("lina@doctors.test","Cardiologie");
        db.update("insert into specialties(name,active) values('Ancienne',false)");
        mvc.perform(get("/api/admin/specialties").header("Authorization","Bearer "+token("admin@example.test")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].name").value("Ancienne"))
            .andExpect(jsonPath("$[0].active").value(false))
            .andExpect(jsonPath("$[0].doctors").value(0))
            .andExpect(jsonPath("$[1].name").value("Cardiologie"))
            .andExpect(jsonPath("$[1].active").value(true))
            .andExpect(jsonPath("$[1].doctors").value(1));
    }

    @Test void createsAndRenames() throws Exception {
        admin("admin@example.test");
        String jwt = token("admin@example.test");
        mvc.perform(post("/api/admin/specialties").header("Authorization","Bearer "+jwt)
                .contentType(MediaType.APPLICATION_JSON).content(CARDIO))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").exists())
            .andExpect(jsonPath("$.name").value("Cardiologie"))
            .andExpect(jsonPath("$.description").value("Coeur et vaisseaux"))
            .andExpect(jsonPath("$.active").value(true));
        var id = db.queryForObject("select id from specialties where name='Cardiologie'",Long.class);
        mvc.perform(put("/api/admin/specialties/"+id).header("Authorization","Bearer "+jwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content(CARDIO.replace("Cardiologie","Cardiologie interventionnelle")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Cardiologie interventionnelle"));
    }

    @Test void rejectsDuplicateName() throws Exception {
        admin("admin@example.test");
        String jwt = token("admin@example.test");
        mvc.perform(post("/api/admin/specialties").header("Authorization","Bearer "+jwt)
                .contentType(MediaType.APPLICATION_JSON).content(CARDIO))
            .andExpect(status().isOk());
        mvc.perform(post("/api/admin/specialties").header("Authorization","Bearer "+jwt)
                .contentType(MediaType.APPLICATION_JSON).content(CARDIO.replace("Cardiologie","cardiologie")))
            .andExpect(status().isConflict());
        var id = db.queryForObject("select id from specialties where name='Cardiologie'",Long.class);
        db.update("insert into specialties(name) values('Dermatologie')");
        var other = db.queryForObject("select id from specialties where name='Dermatologie'",Long.class);
        mvc.perform(put("/api/admin/specialties/"+other).header("Authorization","Bearer "+jwt)
                .contentType(MediaType.APPLICATION_JSON).content(CARDIO))
            .andExpect(status().isConflict());
    }

    @Test void rejectsInvalidName() throws Exception {
        admin("admin@example.test");
        mvc.perform(post("/api/admin/specialties").header("Authorization","Bearer "+token("admin@example.test"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"  \"}"))
            .andExpect(status().isBadRequest());
    }

    @Test void deactivatesWithoutDeleting() throws Exception {
        admin("admin@example.test");
        long spec = doctor("lina@doctors.test","Cardiologie");
        String jwt = token("admin@example.test");
        mvc.perform(delete("/api/admin/specialties/"+spec).header("Authorization","Bearer "+jwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.active").value(false))
            .andExpect(jsonPath("$.doctors").value(1));
        // la ligne existe toujours et le medecin garde sa specialite
        org.junit.jupiter.api.Assertions.assertEquals(1,
                db.queryForObject("select count(*) from specialties where id=?",Integer.class,spec));
        mvc.perform(get("/api/specialties")).andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(post("/api/admin/specialties/"+spec+"/activation").header("Authorization","Bearer "+jwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.active").value(true));
        mvc.perform(get("/api/specialties")).andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1));
    }

    @Test void unknownIdIsNotFound() throws Exception {
        admin("admin@example.test");
        String jwt = token("admin@example.test");
        mvc.perform(delete("/api/admin/specialties/-1").header("Authorization","Bearer "+jwt))
            .andExpect(status().isNotFound());
        mvc.perform(put("/api/admin/specialties/-1").header("Authorization","Bearer "+jwt)
                .contentType(MediaType.APPLICATION_JSON).content(CARDIO))
            .andExpect(status().isNotFound());
    }
}
