package com.medibook.config;

import java.util.*;
import java.time.*;
import java.sql.Timestamp;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@org.springframework.core.annotation.Order(1)
@Profile("dev & !prod & !production")
public class DevData implements CommandLineRunner {
    private final JdbcTemplate db;
    private final BCryptPasswordEncoder encoder;
    @Value("${DEMO_EMAIL:}") private String email;
    @Value("${DEMO_PASSWORD:}") private String password;

    public DevData(JdbcTemplate db, BCryptPasswordEncoder encoder) {
        this.db = db;
        this.encoder = encoder;
    }

    private long user(String name, String address, String role, String secret) {
        String[] parts = name.split(" ",2);
        long id = db.queryForObject("""
            insert into users(first_name,last_name,email,password_hash,phone)
            values(?,?,?,?,'0000000000') returning id
            """,Long.class,parts[0],parts[1],address,encoder.encode(secret));
        db.update("insert into user_roles select ?,id from roles where name=?",id,role);
        return id;
    }

    private long fixture(String name, String role, int i) {
        return user(name,role.toLowerCase(Locale.ROOT)+i+"@example.test",role,UUID.randomUUID().toString());
    }

    @Override @Transactional
    public void run(String... args) {
        if (db.queryForObject("select exists(select 1 from users union all select 1 from specialties)",Boolean.class)) return;
        if (password.isBlank() || password.length()<8 || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72
                || !email.matches("[^@ ]+@[^@ ]+\\.[^@ ]+")) throw new IllegalArgumentException("Configuration de démonstration invalide");
        String[] specialties = {"Médecine générale","Cardiologie","Dermatologie","Ophtalmologie",
                "Pédiatrie","Neurologie","Gynécologie","Psychiatrie"};
        String[] areas = {"au suivi de toute la famille","à la prévention cardiovasculaire","aux affections de la peau",
                "au dépistage des troubles visuels","au développement de l’enfant","aux troubles neurologiques",
                "au suivi gynécologique","à la santé mentale"};
        String[] cities = {"Casablanca","Rabat","Marrakech","Tanger","Fès","Agadir"};
        String[] names = {"Lina Amrani","Yassine Tazi","Salma Bennani","Omar Idrissi","Nour Alaoui",
                "Mehdi Azizi","Sara Kamal","Adam Fassi","Imane Radi","Ilyas Amine","Hiba Safi",
                "Karim Ziani","Rania Nouri","Anas Rami","Maya Kadi"};
        long[] spec = Arrays.stream(specialties).mapToLong(s -> db.queryForObject(
                "insert into specialties(name) values(?) returning id",Long.class,s)).toArray();
        long admin = fixture("Admin Démo","ADMIN",0);
        long[] assistants = new long[3];
        for (int i=0;i<3;i++) assistants[i] = db.queryForObject("insert into secretaries(user_id) values(?) returning id",
                Long.class,fixture("Inès Démo"+i,"SECRETARY",i));
        long[] patients = new long[5];
        for (int i=0;i<5;i++) patients[i] = db.queryForObject("insert into patients(user_id) values(?) returning id",
                Long.class,i==0 ? user("Amal Démo",email,"PATIENT",password) : fixture("Patient Démo"+i,"PATIENT",i));

        ZoneId zone = ZoneId.of("Africa/Casablanca");
        LocalDate monday = LocalDate.now(zone).with(DayOfWeek.MONDAY);
        for (int i=0;i<names.length;i++) {
            int price = 200 + i%7*50;
            String city = cities[i%6];
            long doctor = db.queryForObject("""
                insert into doctors(user_id,specialty_id,biography,professional_address,city,consultation_price,
                  years_of_experience,profile_image) values(?,?,?,?,?,?,?,?) returning id
                """,Long.class,fixture(names[i],"DOCTOR",i),spec[i%8],
                    "Dr "+names[i]+" exerce à "+city+" et consacre sa pratique "+areas[i%8]+
                    ". Les consultations se déroulent en français et en arabe.",(i+1)+" avenue des Jardins",
                    city,price,5+i,"/portraits.png#"+i);
            db.update("insert into doctor_secretaries(doctor_id,secretary_id) values(?,?)",doctor,assistants[i%3]);
            db.update("""
                insert into availabilities(doctor_id,day_of_week,start_time,end_time,slot_duration_minutes,valid_from)
                select ?,day_no,'09:00','17:00',30,? from generate_series(1,5) day_no
                """,doctor,monday.minusWeeks(8));
            if (i<3) db.update("""
                insert into blocked_periods(doctor_id,start_datetime,end_datetime,reason,created_by)
                values(?,?,?,'Absence fictive',?)
                """,doctor,at(monday.plusWeeks(3),9,zone),at(monday.plusWeeks(3),17,zone),admin);
            if (i>=5) continue;
            String status = List.of("PENDING","CONFIRMED","CANCELLED","COMPLETED","NO_SHOW").get(i);
            LocalDate day = monday.plusWeeks(i<3?1:-1);
            long appointment = db.queryForObject("""
                insert into appointments(patient_id,doctor_id,start_datetime,end_datetime,status,consultation_price,
                  created_by,cancelled_by,cancelled_at,confirmed_at,created_at)
                values(?,?,?,?,?,?,?,?,?,?,?) returning id
                """,Long.class,patients[i],doctor,at(day,10,zone),at(day,10,zone).toInstant().plusSeconds(1800)
                    .atOffset(ZoneOffset.UTC),status,price,admin,i==2?admin:null,i==2?at(monday,8,zone):null,
                    i==1?at(monday,8,zone):null,at(monday.minusWeeks(2),8,zone));
            db.update("""
                insert into appointment_history(appointment_id,changed_by,action,new_status,new_start_datetime,new_end_datetime)
                select id,created_by,'SEED',status,start_datetime,end_datetime from appointments where id=?
                """,appointment);
            if (i==1 || i==2) db.update("""
                insert into notifications(user_id,appointment_id,type,channel,title,message,status,sent_at)
                select user_id,?,?,'IN_APP','Rendez-vous',?,'SENT',now() from patients where id=?
                """,appointment,i==1?"APPOINTMENT_CONFIRMATION":"APPOINTMENT_CANCELLATION",
                    i==1?"Consultation confirmée":"Consultation annulée",patients[i]);
        }
    }

    private Timestamp at(LocalDate day, int hour, ZoneId zone) {
        return Timestamp.from(day.atTime(hour,0).atZone(zone).toInstant());
    }
}
