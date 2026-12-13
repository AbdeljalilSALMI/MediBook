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
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/medibook_test}"})
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class AppointmentTest {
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

    long patient(String firstName, String email) {
        long id = user(firstName,email);
        db.update("insert into user_roles select ?,id from roles where name='PATIENT'",id);
        return db.queryForObject("insert into patients(user_id) values(?) returning id",Long.class,id);
    }

    long doctor(String firstName, String specialty) {
        long id = user(firstName,firstName.toLowerCase(Locale.ROOT)+"@doctors.test");
        db.update("insert into user_roles select ?,id from roles where name='DOCTOR'",id);
        long spec = db.queryForObject("insert into specialties(name) values(?) returning id",Long.class,specialty);
        return db.queryForObject("""
            insert into doctors(user_id,specialty_id,professional_address,city,consultation_price,years_of_experience)
            values(?,?,'12 rue des Jardins','Rabat',300,7) returning id
            """,Long.class,id,spec);
    }

    long appointment(long patient, long doctor, Instant start, String status) {
        long creator = db.queryForObject("select user_id from patients where id=?",Long.class,patient);
        return db.queryForObject("""
            insert into appointments(patient_id,doctor_id,start_datetime,end_datetime,status,consultation_price,created_by)
            values(?,?,?,?,?,300,?) returning id
            """,Long.class,patient,doctor,Timestamp.from(start),Timestamp.from(start.plusSeconds(1800)),status,creator);
    }

    String token(String email) throws Exception {
        var body = json.writeValueAsString(Map.of("email",email,"password",PASSWORD));
        var result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    @Test void requiresLogin() throws Exception {
        mvc.perform(get("/api/appointments")).andExpect(status().isUnauthorized());
    }

    @Test void seesOnlyOwnAppointments() throws Exception {
        long doctor = doctor("Lina","Cardiologie");
        long mine = patient("Nora","nora@example.test");
        long other = patient("Omar","omar@example.test");
        Instant start = Instant.now().plus(Duration.ofDays(3));
        appointment(mine,doctor,start,"CONFIRMED");
        appointment(other,doctor,start.plusSeconds(7200),"CONFIRMED");
        mvc.perform(get("/api/appointments?scope=ALL").header("Authorization","Bearer "+token("nora@example.test")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].doctor.name").value("Lina Demo"))
            .andExpect(jsonPath("$.content[0].doctor.specialty").value("Cardiologie"))
            .andExpect(jsonPath("$.content[0].doctor.city").value("Rabat"))
            .andExpect(jsonPath("$.content[0].status").value("CONFIRMED"))
            .andExpect(jsonPath("$.content[0].patient").doesNotExist())
            .andExpect(jsonPath("$.content[0].doctor.email").doesNotExist());
    }

    @Test void splitsUpcomingAndPast() throws Exception {
        long doctor = doctor("Lina","Cardiologie");
        long id = patient("Nora","nora@example.test");
        Instant now = Instant.now();
        appointment(id,doctor,now.plus(Duration.ofDays(2)),"CONFIRMED");
        appointment(id,doctor,now.plus(Duration.ofDays(5)),"PENDING");
        appointment(id,doctor,now.minus(Duration.ofDays(2)),"COMPLETED");
        appointment(id,doctor,now.plus(Duration.ofDays(9)),"CANCELLED");
        String jwt = token("nora@example.test");
        mvc.perform(get("/api/appointments").header("Authorization","Bearer "+jwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.content[0].status").value("CONFIRMED"))
            .andExpect(jsonPath("$.content[1].status").value("PENDING"));
        mvc.perform(get("/api/appointments?scope=past").header("Authorization","Bearer "+jwt))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.content[0].status").value("CANCELLED"))
            .andExpect(jsonPath("$.content[1].status").value("COMPLETED"));
        mvc.perform(get("/api/appointments?scope=ALL").header("Authorization","Bearer "+jwt))
            .andExpect(jsonPath("$.totalElements").value(4));
    }

    @Test void paginates() throws Exception {
        long doctor = doctor("Lina","Cardiologie");
        long id = patient("Nora","nora@example.test");
        Instant now = Instant.now();
        for (int i=1;i<=3;i++) appointment(id,doctor,now.plus(Duration.ofDays(i)),"CONFIRMED");
        mvc.perform(get("/api/appointments?size=2").header("Authorization","Bearer "+token("nora@example.test")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(2))
            .andExpect(jsonPath("$.totalPages").value(2))
            .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test void emptyForNewPatient() throws Exception {
        patient("Nora","nora@example.test");
        mvc.perform(get("/api/appointments").header("Authorization","Bearer "+token("nora@example.test")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isEmpty())
            .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test void rejectsBadParameters() throws Exception {
        patient("Nora","nora@example.test");
        String jwt = token("nora@example.test");
        mvc.perform(get("/api/appointments?scope=SOON").header("Authorization","Bearer "+jwt)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/appointments?size=500").header("Authorization","Bearer "+jwt)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/appointments?page=-1").header("Authorization","Bearer "+jwt)).andExpect(status().isBadRequest());
    }
}
