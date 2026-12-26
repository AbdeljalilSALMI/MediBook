package com.medibook.controller;

import com.medibook.dto.Api.*;
import com.medibook.enums.ApprovalStatus;
import com.medibook.service.AccountAdminService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@SecurityRequirement(name="jwt")
public record AdminAccountController(AccountAdminService service) {
    @GetMapping("/stats")
    public AdminStats stats() { return service.stats(); }

    @GetMapping("/doctors")
    public DoctorAccounts doctors(@RequestParam(required=false) ApprovalStatus status,
                                  @RequestParam(defaultValue="0") int page) {
        return service.doctors(status,page);
    }

    @GetMapping("/patients")
    public Patients patients(@RequestParam(defaultValue="") String q, @RequestParam(defaultValue="0") int page) {
        return service.patients(q,page);
    }

    @PostMapping("/doctors/{id}/approve")
    public DoctorAccountView approve(@PathVariable Long id) { return service.approve(id); }

    @PostMapping("/doctors/{id}/reject")
    public DoctorAccountView reject(@PathVariable Long id) { return service.reject(id); }

    @PostMapping("/doctors/{id}/disable")
    public DoctorAccountView disable(@PathVariable Long id) { return service.setEnabled(id,false); }

    @PostMapping("/doctors/{id}/enable")
    public DoctorAccountView enable(@PathVariable Long id) { return service.setEnabled(id,true); }
}
