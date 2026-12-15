package com.medibook.controller;

import com.medibook.dto.Api.DoctorSlots;
import com.medibook.service.SlotService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public record SlotController(SlotService service) {
    @GetMapping("/doctors/{id}/slots")
    public DoctorSlots slots(@PathVariable Long id, @RequestParam(required=false) String from,
                             @RequestParam(defaultValue="7") int days) {
        return service.slots(id,from,days);
    }
}
