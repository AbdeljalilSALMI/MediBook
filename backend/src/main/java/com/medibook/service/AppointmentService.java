package com.medibook.service;

import com.medibook.dto.Api.*;
import com.medibook.enums.AppointmentScope;
import com.medibook.enums.AppointmentStatus;
import com.medibook.mapper.Views;
import com.medibook.repository.AppointmentRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;

@Service
public class AppointmentService {
    public static final int MAX_SIZE = 100;
    private static final Set<AppointmentStatus> OPEN = EnumSet.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED);
    private final AppointmentRepository appointments;

    public AppointmentService(AppointmentRepository appointments) {
        this.appointments = appointments;
    }

    @Transactional(readOnly = true)
    public Appointments mine(String email, String scope, int page, int size) {
        if (page < 0 || size < 1 || size > MAX_SIZE || (long)page*size > Integer.MAX_VALUE)
            throw new IllegalArgumentException();
        var pageable = PageRequest.of(page,size);
        var now = Instant.now();
        var result = switch (scope(scope)) {
            case UPCOMING -> appointments.upcoming(email,now,OPEN,pageable);
            case PAST -> appointments.past(email,now,OPEN,pageable);
            case ALL -> appointments.mine(email,pageable);
        };
        return new Appointments(result.map(Views::appointment).getContent(),result.getTotalPages(),result.getTotalElements());
    }

    private static AppointmentScope scope(String value) {
        if (value == null) throw new IllegalArgumentException();
        try {
            return AppointmentScope.valueOf(value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException();
        }
    }
}
