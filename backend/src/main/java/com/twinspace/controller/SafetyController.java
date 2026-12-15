package com.twinspace.controller;

import com.twinspace.dto.*;
import com.twinspace.service.PersonalityAndMatchService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users/{userId}")
public class SafetyController {
    private final PersonalityAndMatchService service;

    public SafetyController(PersonalityAndMatchService service) {
        this.service = service;
    }

    @PostMapping("/blocks")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    @ResponseStatus(HttpStatus.CREATED)
    public void block(@PathVariable Long userId, @Valid @RequestBody UserBlockRequest request) {
        service.blockUser(userId, request);
    }

    @GetMapping("/blocks")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public List<UserBlockResponse> getBlocks(@PathVariable Long userId) {
        return service.getBlocks(userId);
    }

    @PostMapping("/reports")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    @ResponseStatus(HttpStatus.CREATED)
    public void report(@PathVariable Long userId, @Valid @RequestBody UserReportRequest request) {
        service.reportUser(userId, request);
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public List<AuditLogResponse> auditLogs(@PathVariable Long userId) {
        return service.getAuditLogs(userId);
    }
}
