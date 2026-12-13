package com.medibook.controller;

import com.medibook.dto.Api.*;
import com.medibook.service.AppointmentService;
import java.security.Principal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public record AppointmentController(AppointmentService service) {
    @GetMapping("/appointments")
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name="jwt")
    public Appointments mine(Principal principal, @RequestParam(defaultValue="UPCOMING") String scope,
                             @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="10") int size) {
        return service.mine(principal.getName(),scope,page,size);
    }
}
