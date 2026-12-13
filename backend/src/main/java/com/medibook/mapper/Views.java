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
    public static Card card(Doctor d) {
        var u = d.getUser();
        return new Card(d.getId(), u.getFirstName()+" "+u.getLastName(), d.getSpecialty().getName(),
                d.getCity(), d.getProfileImage(), d.getYearsOfExperience(), d.getConsultationPrice());
    }
}
