package com.sos.backend.admin.controller;

import com.sos.backend.admin.dto.AdminStatsResponse;
import com.sos.backend.admin.service.AdminStatsService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/stats")
@SecurityRequirement(name = "bearerAuth")
public class AdminStatsController {
    private final AdminStatsService stats;

    public AdminStatsController(AdminStatsService stats) {
        this.stats = stats;
    }

    @GetMapping
    public AdminStatsResponse getStats() {
        return stats.getStats();
    }
}
