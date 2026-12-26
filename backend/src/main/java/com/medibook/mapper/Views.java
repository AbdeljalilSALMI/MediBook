package com.medibook.mapper;

import com.medibook.dto.Api.*;
import com.medibook.entity.*;

public final class Views {
    private Views() {}
    public static Account account(User u) {
        return new Account(u.getId(), u.getFirstName(), u.getLastName(), u.getEmail(), u.roles());
    }
    public static AppointmentView appointment(Appointment a) {
        return new AppointmentView(a.getId(), a.getStartDatetime(), a.getEndDatetime(), a.getStatus(),
                a.getConsultationPrice(), card(a.getDoctor()), a.getCancellationReason());
    }
    public static DoctorAccountView doctorAccount(Doctor d) {
        var u = d.getUser();
        return new DoctorAccountView(d.getId(), u.getFirstName(), u.getLastName(), u.getEmail(), u.getPhone(),
                d.getSpecialty().getName(), d.getLicenseNumber(), d.getProfessionalAddress(), d.getCity(),
                d.getConsultationPrice(), d.getYearsOfExperience(), d.getBiography(),
                d.getApprovalStatus(), u.getEnabled(), d.getCreatedAt());
    }
    public static PatientView patient(Patient p) {
        var u = p.getUser();
        return new PatientView(p.getId(), u.getFirstName(), u.getLastName(), u.getEmail(), u.getPhone(),
                p.getCity(), u.getEnabled(), u.getCreatedAt());
    }
    public static SpecialtyAdminView specialtyAdmin(Specialty s, long doctors) {
        return new SpecialtyAdminView(s.getId(), s.getName(), s.getDescription(), s.getActive(), doctors);
    }
    public static AvailabilityView availability(Availability a) {
        return new AvailabilityView(a.getId(), a.getDayOfWeek(), a.getStartTime().toString(),
                a.getEndTime().toString(), a.getSlotDurationMinutes(), a.getValidFrom(), a.getValidUntil());
    }
    public static BlockedPeriodView blocked(BlockedPeriod b) {
        return new BlockedPeriodView(b.getId(), b.getStartDatetime(), b.getEndDatetime(), b.getReason());
    }
    public static Card card(Doctor d) {
        var u = d.getUser();
        return new Card(d.getId(), u.getFirstName()+" "+u.getLastName(), d.getSpecialty().getName(),
                d.getCity(), d.getProfileImage(), d.getYearsOfExperience(), d.getConsultationPrice());
    }
}
