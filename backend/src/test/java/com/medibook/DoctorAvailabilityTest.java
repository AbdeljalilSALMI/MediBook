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
import java.time.*;
import java.util.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/medibook_test}"})
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class DoctorAvailabilityTest {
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

    long doctor(String firstName) {
        long id = user(firstName,firstName.toLowerCase(Locale.ROOT)+"@doctors.test");
        db.update("insert into user_roles select ?,id from roles where name='DOCTOR'",id);
        long spec = db.queryForObject("insert into specialties(name) values(?) returning id",Long.class,"Cardio "+firstName);
        return db.queryForObject("""
            insert into doctors(user_id,specialty_id,professional_address,city,consultation_price,years_of_experience)
            values(?,?,'Cabinet','Rabat',300,7) returning id
            """,Long.class,id,spec);
    }

    long availability(long doctor, int day, String start, String end) {
        return db.queryForObject("""
            insert into availabilities(doctor_id,day_of_week,start_time,end_time,slot_duration_minutes,valid_from)
            values(?,?,?::time,?::time,30,current_date) returning id
            """,Long.class,doctor,day,start,end);
    }

    String token(String email) throws Exception {
        var body = json.writeValueAsString(Map.of("email",email,"password",PASSWORD));
        var result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    static final String SLOT = """
        {"dayOfWeek":2,"startTime":"14:00","endTime":"17:00","slotDurationMinutes":30,"validFrom":"2026-12-01"}
        """;

    static final String PERIOD = """
        {"start":"2026-12-20T09:00","end":"2026-12-20T12:00","reason":"Congé"}
        """;

    @Test void requiresLogin() throws Exception {
        mvc.perform(get("/api/doctor/availability")).andExpect(status().isUnauthorized());
    }

    @Test void patientIsForbidden() throws Exception {
        patient("Nora","nora@example.test");
        String jwt = token("nora@example.test");
        mvc.perform(get("/api/doctor/availability").header("Authorization","Bearer "+jwt))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/doctor/availabilities").header("Authorization","Bearer "+jwt)
                .contentType(MediaType.APPLICATION_JSON).content(SLOT))
            .andExpect(status().isForbidden());
    }

    @Test void doctorReadsOwnBoard() throws Exception {
        long doc = doctor("Lina");
        availability(doc,1,"09:00","12:00");
        availability(doc,3,"14:00","18:00");
        mvc.perform(get("/api/doctor/availability").header("Authorization","Bearer "+token("lina@doctors.test")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.availabilities.length()").value(2))
            .andExpect(jsonPath("$.availabilities[0].dayOfWeek").value(1))
            .andExpect(jsonPath("$.availabilities[0].startTime").value("09:00"))
            .andExpect(jsonPath("$.availabilities[0].endTime").value("12:00"))
            .andExpect(jsonPath("$.availabilities[0].slotDurationMinutes").value(30))
            .andExpect(jsonPath("$.blockedPeriods").isEmpty());
    }

    @Test void doctorSeesOnlyOwnData() throws Exception {
        long mine = doctor("Lina");
        long other = doctor("Omar");
        availability(mine,1,"09:00","12:00");
        availability(other,1,"13:00","16:00");
        mvc.perform(get("/api/doctor/availability").header("Authorization","Bearer "+token("lina@doctors.test")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.availabilities.length()").value(1))
            .andExpect(jsonPath("$.availabilities[0].startTime").value("09:00"));
    }

    @Test void addsAndRemovesSlot() throws Exception {
        doctor("Lina");
        String jwt = token("lina@doctors.test");
        mvc.perform(post("/api/doctor/availabilities").header("Authorization","Bearer "+jwt)
                .contentType(MediaType.APPLICATION_JSON).content(SLOT))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.dayOfWeek").value(2))
            .andExpect(jsonPath("$.startTime").value("14:00"))
            .andExpect(jsonPath("$.validUntil").doesNotExist());
        var id = db.queryForObject("select max(id) from availabilities",Long.class);
        mvc.perform(delete("/api/doctor/availabilities/"+id).header("Authorization","Bearer "+jwt))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/doctor/availability").header("Authorization","Bearer "+jwt))
            .andExpect(jsonPath("$.availabilities").isEmpty());
    }

    @Test void rejectsOverlappingSlot() throws Exception {
        long doc = doctor("Lina");
        availability(doc,2,"09:00","12:00");
        mvc.perform(post("/api/doctor/availabilities").header("Authorization","Bearer "+token("lina@doctors.test"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(SLOT.replace("\"14:00\"","\"11:00\"").replace("\"17:00\"","\"13:00\"")))
            .andExpect(status().isConflict());
    }

    @Test void rejectsBadWindow() throws Exception {
        doctor("Lina");
        String jwt = token("lina@doctors.test");
        mvc.perform(post("/api/doctor/availabilities").header("Authorization","Bearer "+jwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content(SLOT.replace("\"14:00\"","\"17:00\"").replace("\"17:00\"","\"14:00\"")))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/doctor/availabilities").header("Authorization","Bearer "+jwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content(SLOT.replace("\"14:00\"","\"14:00\"").replace("\"17:00\"","\"14:20\"")))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/doctor/availabilities").header("Authorization","Bearer "+jwt)
                .contentType(MediaType.APPLICATION_JSON).content(SLOT.replace("\"14:00\"","\"9:00\"")))
            .andExpect(status().isBadRequest());
    }

    @Test void blocksAndUnblocksPeriod() throws Exception {
        doctor("Lina");
        String jwt = token("lina@doctors.test");
        mvc.perform(post("/api/doctor/blocked-periods").header("Authorization","Bearer "+jwt)
                .contentType(MediaType.APPLICATION_JSON).content(PERIOD))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.reason").value("Congé"))
            .andExpect(jsonPath("$.start").value(LocalDateTime.parse("2026-12-20T09:00")
                    .atZone(ZoneId.of("Africa/Casablanca")).toInstant().toString()));
        mvc.perform(get("/api/doctor/availability").header("Authorization","Bearer "+jwt))
            .andExpect(jsonPath("$.blockedPeriods.length()").value(1));
        var id = db.queryForObject("select max(id) from blocked_periods",Long.class);
        mvc.perform(delete("/api/doctor/blocked-periods/"+id).header("Authorization","Bearer "+jwt))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/doctor/availability").header("Authorization","Bearer "+jwt))
            .andExpect(jsonPath("$.blockedPeriods").isEmpty());
    }

    @Test void cannotTouchAnotherDoctorData() throws Exception {
        doctor("Lina");
        long other = doctor("Omar");
        long foreign = availability(other,1,"09:00","12:00");
        String jwt = token("lina@doctors.test");
        mvc.perform(delete("/api/doctor/availabilities/"+foreign).header("Authorization","Bearer "+jwt))
            .andExpect(status().isNotFound());
        mvc.perform(delete("/api/doctor/blocked-periods/-1").header("Authorization","Bearer "+jwt))
            .andExpect(status().isNotFound());
    }
}
