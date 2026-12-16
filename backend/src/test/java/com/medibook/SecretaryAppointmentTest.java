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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Timestamp;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/medibook_test}"})
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class SecretaryAppointmentTest {
    static final String ROOT = "/api/secretary";
    static final String SECRETARY = "secretary@us14.test";
    static final String PATIENT = "salma@us14.test";
    static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired BCryptPasswordEncoder encoder;
    @Autowired ObjectMapper json;

    long secretaryUser, secretary, doctor, patient;
    LocalDate date;
    String jwt;

    @BeforeEach void setup() throws Exception {
        date = LocalDate.now(ZONE).plusDays(7);
        secretaryUser = user("Sara",SECRETARY,"SECRETARY");
        secretary = db.queryForObject("insert into secretaries(user_id) values(?) returning id",Long.class,secretaryUser);
        doctor = doctor("Nora");
        db.update("insert into doctor_secretaries(doctor_id,secretary_id) values(?,?)",doctor,secretary);
        patient = patient("Salma",PATIENT);
        window(doctor,date,LocalTime.of(9,0),LocalTime.of(11,0),20);
        jwt = token(SECRETARY);
    }

    @Test void createsPendingAppointmentAndHistoryUsingServerSlotAndPrice() throws Exception {
        mvc.perform(auth(get("/api/auth/me")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.roles[0]").value("SECRETARY"));
        var result = mvc.perform(auth(post(ROOT+"/appointments").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("doctorId",doctor,"patientId",patient,
                    "start",instant("09:00").toString(),"end",instant("10:30").toString(),"consultationPrice",1,
                    "status","CONFIRMED","createdBy",0)))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.start").value(instant("09:00").toString()))
            .andExpect(jsonPath("$.end").value(instant("09:20").toString()))
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.consultationPrice").value(275.50))
            .andExpect(jsonPath("$.doctor.id").value(doctor)).andReturn();
        long id = json.readTree(result.getResponse().getContentAsString()).get("id").asLong();
        assertEquals(1,db.queryForObject("""
            select count(*) from appointments a join appointment_history h on h.appointment_id=a.id
            where a.id=? and a.doctor_id=? and a.patient_id=? and a.status='PENDING'
              and a.created_by=? and a.consultation_price=275.50
              and a.start_datetime=? and a.end_datetime=?
              and h.changed_by=a.created_by and h.action='SECRETARY_CREATED' and h.new_status=a.status
              and h.new_start_datetime=a.start_datetime and h.new_end_datetime=a.end_datetime
              and h.old_status is null and h.old_start_datetime is null and h.old_end_datetime is null
            """,Integer.class,id,doctor,patient,secretaryUser,stamp("09:00"),stamp("09:20")));
    }

    @Test void listsOnlyAssignedDoctorsAndRejectsForeignDoctor() throws Exception {
        long foreign = doctor("Rami");
        mvc.perform(auth(get(ROOT+"/doctors")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(doctor));
        mvc.perform(auth(get(ROOT+"/doctors/{id}/slots",foreign).param("date",date.toString())))
            .andExpect(status().isNotFound());
        create(foreign,patient,instant("09:00")).andExpect(status().isNotFound());
    }

    @Test void searchesEnabledPatientsByNameAndEmailWithoutSensitiveFields() throws Exception {
        long disabled = patient("Salma","disabled@us14.test");
        db.update("update users set enabled=false where id=(select user_id from patients where id=?)",disabled);
        user("Salma","notapatient@us14.test","DOCTOR");
        for (String q : new String[]{"SALMA demo","@us14.test"}) {
            mvc.perform(auth(get(ROOT+"/patients").param("q",q)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(patient)).andExpect(jsonPath("$[0].email").value(PATIENT))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist()).andExpect(jsonPath("$[0].phone").doesNotExist());
        }
        mvc.perform(auth(get(ROOT+"/patients"))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test void rejectsTimesOutsidePublishedWindowOrNotAlignedWithSlot() throws Exception {
        create(doctor,patient,instant("08:40")).andExpect(status().isConflict());
        create(doctor,patient,instant("09:15")).andExpect(status().isConflict());
        create(doctor,patient,instant("11:00")).andExpect(status().isConflict());
    }

    @Test void onlyOffersFreeSlotsAndRejectsBlockedAndOccupiedSlots() throws Exception {
        db.update("""
            insert into blocked_periods(doctor_id,start_datetime,end_datetime,created_by) values(?,?,?,?)
            """,doctor,stamp("09:25"),stamp("09:30"),secretaryUser);
        book(doctor,patient("Omar","omar@us14.test"),"09:40","10:00","CONFIRMED");
        book(doctor,patient,"10:00","10:20","CANCELLED");
        mvc.perform(auth(get(ROOT+"/doctors/{id}/slots",doctor).param("date",date.toString())))
            .andExpect(status().isOk()).andExpect(jsonPath("$.days[0].slots.length()").value(4))
            .andExpect(jsonPath("$.days[0].slots[1].start").value(instant("10:00").toString()));
        create(doctor,patient,instant("09:20")).andExpect(status().isConflict());
        create(doctor,patient,instant("09:40")).andExpect(status().isConflict());
    }

    @Test void refusesSlotInsideOneHourNotice() throws Exception {
        var start = ZonedDateTime.now(ZONE).truncatedTo(ChronoUnit.MINUTES).plusMinutes(15);
        if (start.toLocalTime().isAfter(LocalTime.of(23,40))) start = start.toLocalDate().plusDays(1).atStartOfDay(ZONE);
        window(doctor,start.toLocalDate(),start.toLocalTime(),start.toLocalTime().plusMinutes(10),10);
        create(doctor,patient,start.toInstant()).andExpect(status().isConflict());
    }

    @Test void rejectsPatientOverlapEvenWhenSelectedDoctorIsFree() throws Exception {
        long otherDoctor = doctor("Rami");
        book(otherDoctor,patient,"09:10","09:30","PENDING");
        create(doctor,patient,instant("09:00")).andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Ce patient a déjà un rendez-vous sur ce créneau."));
        assertEquals(0,db.queryForObject("select count(*) from appointments where doctor_id=?",Integer.class,doctor));
    }

    @Test void rejectsMissingAndInvalidFieldsAndUnknownPatient() throws Exception {
        mvc.perform(auth(post(ROOT+"/appointments").contentType(MediaType.APPLICATION_JSON).content("{}")))
            .andExpect(status().isBadRequest());
        mvc.perform(auth(request(doctor,patient,"demain"))).andExpect(status().isBadRequest());
        create(doctor,Long.MAX_VALUE,instant("09:00")).andExpect(status().isNotFound());
    }

    @Test void restrictsSecretaryEndpointsToSecretaryRole() throws Exception {
        mvc.perform(request(doctor,patient,instant("09:00").toString())).andExpect(status().isUnauthorized());
        String patientToken = token(PATIENT);
        for (var request : new MockHttpServletRequestBuilder[]{
                get(ROOT+"/doctors"),get(ROOT+"/patients").param("q","Salma"),
                get(ROOT+"/doctors/{id}/slots",doctor).param("date",date.toString()),
                request(doctor,patient,instant("09:00").toString())}) {
            mvc.perform(request.header("Authorization","Bearer "+patientToken)).andExpect(status().isForbidden());
        }
    }

    @Test void disabledSecretaryCannotListPatientsOrCreateAppointments() throws Exception {
        db.update("update secretaries set active=false where id=?",secretary);
        mvc.perform(auth(get(ROOT+"/doctors"))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(auth(get(ROOT+"/patients").param("q","Salma"))).andExpect(status().isNotFound());
        create(doctor,patient,instant("09:00")).andExpect(status().isNotFound());
    }

    private long user(String name, String email, String role) {
        long id = db.queryForObject("""
            insert into users(first_name,last_name,email,phone,password_hash)
            values(?,'Demo',?,'000000',?) returning id
            """,Long.class,name,email,encoder.encode("TestCase123"));
        db.update("insert into user_roles select ?,id from roles where name=?",id,role);
        return id;
    }

    private long doctor(String name) {
        long id = user(name,name+"@doctor.us14.test","DOCTOR");
        long spec = db.queryForObject("insert into specialties(name) values(?) returning id",Long.class,"Spec "+name);
        return db.queryForObject("""
            insert into doctors(user_id,specialty_id,professional_address,city,consultation_price,years_of_experience)
            values(?,?,'Cabinet','Rabat',275.50,7) returning id
            """,Long.class,id,spec);
    }

    private long patient(String name, String email) {
        return db.queryForObject("insert into patients(user_id) values(?) returning id",Long.class,user(name,email,"PATIENT"));
    }

    private void window(long id, LocalDate day, LocalTime start, LocalTime end, int step) {
        db.update("""
            insert into availabilities(doctor_id,day_of_week,start_time,end_time,slot_duration_minutes,valid_from,valid_until)
            values(?,?,?,?,?,?,?)
            """,id,day.getDayOfWeek().getValue(),start,end,step,day,day);
    }

    private void book(long doctorId, long patientId, String start, String end, String status) {
        db.update("""
            insert into appointments(patient_id,doctor_id,start_datetime,end_datetime,status,consultation_price,created_by)
            values(?,?,?,?,?,275.50,?)
            """,patientId,doctorId,stamp(start),stamp(end),status,secretaryUser);
    }

    private String token(String email) throws Exception {
        var result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("email",email,"password","TestCase123"))))
            .andExpect(status().isOk()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request) {
        return request.header("Authorization","Bearer "+jwt);
    }

    private MockHttpServletRequestBuilder request(long doctorId, long patientId, String start) throws Exception {
        return post(ROOT+"/appointments").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("doctorId",doctorId,"patientId",patientId,"start",start)));
    }

    private ResultActions create(long doctorId, long patientId, Instant start) throws Exception {
        return mvc.perform(auth(request(doctorId,patientId,start.toString())));
    }

    private Instant instant(String time) { return date.atTime(LocalTime.parse(time)).atZone(ZONE).toInstant(); }
    private Timestamp stamp(String time) { return Timestamp.from(instant(time)); }
}
