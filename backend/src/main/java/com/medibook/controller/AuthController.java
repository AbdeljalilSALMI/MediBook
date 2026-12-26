package com.medibook.controller;

import com.medibook.dto.Api.*;
import com.medibook.service.AuthService;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/auth")
public record AuthController(AuthService service) {
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Account register(@Valid @RequestBody Register data) { return service.register(data); }

    @PostMapping("/register-doctor")
    @ResponseStatus(HttpStatus.CREATED)
    public Account registerDoctor(@Valid @RequestBody DoctorRegister data) { return service.registerDoctor(data); }

    @PostMapping("/login")
    public Token login(@Valid @RequestBody Login data) { return service.login(data); }

    @GetMapping("/me")
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name="jwt")
    public Account me(Principal principal) { return service.me(principal.getName()); }
}
