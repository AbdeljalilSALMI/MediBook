package com.medibook.controller;

import com.medibook.dto.Api.*;
import com.medibook.service.SecretaryAppointmentService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/secretary")
@SecurityRequirement(name="jwt")
public record SecretaryAppointmentController(SecretaryAppointmentService service) {
    @GetMapping("/doctors")
    public List<Card> doctors(Principal principal) { return service.doctors(principal.getName()); }

    @GetMapping("/doctors/{id}/slots")
    public DoctorSlots slots(Principal principal, @PathVariable Long id, @RequestParam String date) {
        return service.slots(principal.getName(),id,date);
    }

    @GetMapping("/patients")
    public List<PatientChoice> patients(Principal principal, @RequestParam(defaultValue="") String q) {
        return service.patients(principal.getName(),q);
    }

    @PostMapping("/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentView create(Principal principal, @Valid @RequestBody SecretaryAppointmentForm data) {
        return service.create(principal.getName(),data);
    }
}
