package com.medibook.controller;

import com.medibook.dto.Api.*;
import com.medibook.service.SpecialtyAdminService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/specialties")
public record AdminSpecialtyController(SpecialtyAdminService service) {
    @GetMapping
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name="jwt")
    public List<SpecialtyAdminView> all() { return service.all(); }

    @PostMapping
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name="jwt")
    public SpecialtyAdminView create(@Valid @RequestBody SpecialtyForm form) { return service.create(form); }

    @PutMapping("/{id}")
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name="jwt")
    public SpecialtyAdminView update(@PathVariable Long id, @Valid @RequestBody SpecialtyForm form) {
        return service.update(id,form);
    }

    @DeleteMapping("/{id}")
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name="jwt")
    public SpecialtyAdminView deactivate(@PathVariable Long id) { return service.deactivate(id); }

    @PostMapping("/{id}/activation")
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name="jwt")
    public SpecialtyAdminView activate(@PathVariable Long id) { return service.activate(id); }
}
