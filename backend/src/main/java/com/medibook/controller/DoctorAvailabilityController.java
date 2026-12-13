package com.medibook.controller;

import com.medibook.dto.Api.*;
import com.medibook.service.AvailabilityService;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/doctor")
public record DoctorAvailabilityController(AvailabilityService service) {
    @GetMapping("/availability")
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name="jwt")
    public AvailabilityBoard board(Principal principal) { return service.board(principal.getName()); }

    @PostMapping("/availabilities")
    @ResponseStatus(HttpStatus.CREATED)
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name="jwt")
    public AvailabilityView add(Principal principal, @Valid @RequestBody AvailabilityForm form) {
        return service.add(principal.getName(),form);
    }

    @DeleteMapping("/availabilities/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name="jwt")
    public void remove(Principal principal, @PathVariable Long id) { service.remove(principal.getName(),id); }

    @PostMapping("/blocked-periods")
    @ResponseStatus(HttpStatus.CREATED)
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name="jwt")
    public BlockedPeriodView block(Principal principal, @Valid @RequestBody BlockedPeriodForm form) {
        return service.block(principal.getName(),form);
    }

    @DeleteMapping("/blocked-periods/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name="jwt")
    public void unblock(Principal principal, @PathVariable Long id) { service.unblock(principal.getName(),id); }
}
