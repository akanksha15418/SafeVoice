package com.yubi.safevoice.dto.dashboard;

import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(
        UUID id,
        String entityType,
        String entityId,
        String action,
        String actor,
        String detailsJson,
        Instant createdAt
) {
}
