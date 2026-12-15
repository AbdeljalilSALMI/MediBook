package com.medibook;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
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
class DoctorSlotsTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired BCryptPasswordEncoder encoder;

    static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");
    static final LocalDate TODAY = LocalDate.now(ZONE);
    static final LocalDate FROM = TODAY.plusDays(7);
    static int count = 0;

    long user(String firstName) {
        return db.queryForObject("""
            insert into users(first_name,last_name,email,phone,password_hash)
            values(?,'Demo',?,'0000000000',?) returning id
            """,Long.class,firstName,firstName.toLowerCase(Locale.ROOT)+"@slots.test",encoder.encode("TestCase123"));
    }

    long doctor(String firstName, boolean active) {
        long id = user(firstName);
        db.update("insert into user_roles select ?,id from roles where name='DOCTOR'",id);
        long spec = db.queryForObject("insert into specialties(name) values(?) returning id",Long.class,"Spec "+firstName);
        return db.queryForObject("""
            insert into doctors(user_id,specialty_id,professional_address,city,consultation_price,years_of_experience,active)
            values(?,?,'Cabinet','Rabat',300,7,?) returning id
            """,Long.class,id,spec,active);
    }

    long doctor(String firstName) { return doctor(firstName,true); }

    long patient(String firstName) {
        long id = user(firstName);
        db.update("insert into user_roles select ?,id from roles where name='PATIENT'",id);
        return db.queryForObject("insert into patients(user_id) values(?) returning id",Long.class,id);
    }
    long availability(long doctor, int day, String start, String end, int step, LocalDate from, LocalDate until) {
        return db.queryForObject("""
            insert into availabilities(doctor_id,day_of_week,start_time,end_time,slot_duration_minutes,valid_from,valid_until)
            values(?,?,?::time,?::time,?,?,?) returning id
            """,Long.class,doctor,day,start,end,step,from,until);
    }

    long window(long doctor, LocalDate date, String start, String end, int step) {
        return availability(doctor,date.getDayOfWeek().getValue(),start,end,step,date,date);
    }

    long block(long doctor, LocalDate date, String start, String end) {
        long creator = db.queryForObject("select user_id from doctors where id=?",Long.class,doctor);
        return db.queryForObject("""
            insert into blocked_periods(doctor_id,start_datetime,end_datetime,reason,created_by)
            values(?,?,?,'Congé',?) returning id
            """,Long.class,doctor,ts(date,start),ts(date,end),creator);
    }

    long appointment(long doctor, LocalDate date, String start, String end, String status) {
        long pat = patient("Pat"+(count++));
        long creator = db.queryForObject("select user_id from doctors where id=?",Long.class,doctor);
        return db.queryForObject("""
            insert into appointments(patient_id,doctor_id,start_datetime,end_datetime,status,consultation_price,created_by)
            values(?,?,?,?,?,300,?) returning id
            """,Long.class,pat,doctor,ts(date,start),ts(date,end),status,creator);
    }

    static Instant instant(LocalDate date, String time) {
        return date.atTime(LocalTime.parse(time)).atZone(ZONE).toInstant();
    }

    static java.sql.Timestamp ts(LocalDate date, String time) {
        return java.sql.Timestamp.from(instant(date,time));
    }

    String url(long doctor, LocalDate from, int days) {
        return "/api/doctors/"+doctor+"/slots?from="+from+"&days="+days;
    }

    @Test void publicWithoutLogin() throws Exception {
        long doc = doctor("Lina");
        window(doc,FROM,"09:00","11:00",30);
        mvc.perform(get(url(doc,FROM,7)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.doctorId").value(doc))
            .andExpect(jsonPath("$.zone").value("Africa/Casablanca"))
            .andExpect(jsonPath("$.days.length()").value(7))
            .andExpect(jsonPath("$.days[0].date").value(FROM.toString()))
            .andExpect(jsonPath("$.days[0].slots.length()").value(4))
            .andExpect(jsonPath("$.days[0].slots[0].start").value(instant(FROM,"09:00").toString()))
            .andExpect(jsonPath("$.days[0].slots[3].end").value(instant(FROM,"11:00").toString()));
    }

    @Test void defaultsToToday() throws Exception {
        long doc = doctor("Lina");
        mvc.perform(get("/api/doctors/"+doc+"/slots"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.days.length()").value(7))
            .andExpect(jsonPath("$.days[0].date").value(TODAY.toString()));
    }

    @Test void unknownOrInactiveDoctorIsNotFound() throws Exception {
        long doc = doctor("Lina",false);
        mvc.perform(get(url(doc,FROM,7))).andExpect(status().isNotFound());
        mvc.perform(get(url(999999,FROM,7))).andExpect(status().isNotFound());
    }

    @Test void onlyTheRightWeekdayHasSlots() throws Exception {
        long doc = doctor("Lina");
        window(doc,FROM,"09:00","10:00",30);
        mvc.perform(get(url(doc,FROM,7)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.days[0].slots.length()").value(2))
            .andExpect(jsonPath("$.days[1].slots.length()").value(0))
            .andExpect(jsonPath("$.days[7]").doesNotExist());
    }

    @Test void respectsValidityDates() throws Exception {
        long doc = doctor("Lina");
        int day = FROM.getDayOfWeek().getValue();
        availability(doc,day,"09:00","10:00",30,FROM.plusDays(7),null);
        availability(doc,day,"14:00","15:00",30,FROM.minusDays(7),FROM);
        mvc.perform(get(url(doc,FROM,8)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.days[0].slots.length()").value(2))
            .andExpect(jsonPath("$.days[0].slots[0].start").value(instant(FROM,"14:00").toString()))
            .andExpect(jsonPath("$.days[1].slots.length()").value(0))
            .andExpect(jsonPath("$.days[7].slots.length()").value(2))
            .andExpect(jsonPath("$.days[7].slots[0].start").value(instant(FROM.plusDays(7),"09:00").toString()));
    }

    @Test void blockedPeriodRemovesSlots() throws Exception {
        long doc = doctor("Lina");
        window(doc,FROM,"09:00","11:00",30);
        block(doc,FROM,"09:30","10:00");
        mvc.perform(get(url(doc,FROM,1)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.days[0].slots.length()").value(3))
            .andExpect(jsonPath("$.days[0].slots[0].start").value(instant(FROM,"09:00").toString()))
            .andExpect(jsonPath("$.days[0].slots[1].start").value(instant(FROM,"10:00").toString()))
            .andExpect(jsonPath("$.days[0].slots[2].start").value(instant(FROM,"10:30").toString()));
    }

    @Test void bookedAppointmentRemovesSlot() throws Exception {
        long doc = doctor("Lina");
        window(doc,FROM,"09:00","11:00",30);
        appointment(doc,FROM,"10:00","10:30","CONFIRMED");
        mvc.perform(get(url(doc,FROM,1)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.days[0].slots.length()").value(3))
            .andExpect(jsonPath("$.days[0].slots[0].start").value(instant(FROM,"09:00").toString()))
            .andExpect(jsonPath("$.days[0].slots[1].start").value(instant(FROM,"09:30").toString()))
            .andExpect(jsonPath("$.days[0].slots[2].start").value(instant(FROM,"10:30").toString()));
    }

    @Test void cancelledAppointmentFreesSlot() throws Exception {
        long doc = doctor("Lina");
        window(doc,FROM,"09:00","11:00",30);
        appointment(doc,FROM,"10:00","10:30","CANCELLED");
        mvc.perform(get(url(doc,FROM,1)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.days[0].slots.length()").value(4));
    }

    @Test void hidesSlotsInsideTheNotice() throws Exception {
        long doc = doctor("Lina");
        window(doc,TODAY,"00:00","23:59",30);
        var body = mvc.perform(get(url(doc,TODAY,1))).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString();
        List<String> starts = com.jayway.jsonpath.JsonPath.read(body,"$.days[0].slots[*].start");
        var earliest = Instant.now().plus(Duration.ofHours(1)).minus(Duration.ofMinutes(1));
        for (String start : starts) {
            Assertions.assertFalse(Instant.parse(start).isBefore(earliest));
        }
    }

    @Test void rejectsBadRange() throws Exception {
        long doc = doctor("Lina");
        mvc.perform(get(url(doc,FROM,0))).andExpect(status().isBadRequest());
        mvc.perform(get(url(doc,FROM,32))).andExpect(status().isBadRequest());
        mvc.perform(get(url(doc,TODAY.minusDays(1),7))).andExpect(status().isBadRequest());
        mvc.perform(get(url(doc,TODAY.plusDays(31),1))).andExpect(status().isBadRequest());
        mvc.perform(get(url(doc,TODAY.plusDays(30),2))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/doctors/"+doc+"/slots?from=2026-13-99")).andExpect(status().isBadRequest());
    }
}
