package com.twinspace.dto;
import java.time.Instant;
public record AuditLogResponse(Long id, Long actorUserId, String action, String entityType, Long entityId, String details, Instant createdAt) {}
