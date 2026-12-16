package com.twinspace.controller;

import com.twinspace.dto.DashboardResponse;
import com.twinspace.service.DashboardService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/{userId}/dashboard")
public class DashboardController {
    private final DashboardService dashboard;

    public DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public DashboardResponse getDashboard(@PathVariable Long userId) {
        return dashboard.getDashboard(userId);
    }
}
