package com.example.recruitment.dto.audit;

import com.example.recruitment.entity.AuditLog;

import java.time.LocalDateTime;
import java.util.Map;

/** One audit entry as shown to administrators (UC-46). {@code actorId} is null for system changes. */
public record AuditLogResponse(
		Long id,
		Long actorId,
		String action,
		String entityType,
		String entityId,
		Map<String, Object> details,
		LocalDateTime createdAt
) {

	public static AuditLogResponse from(AuditLog log) {
		return new AuditLogResponse(log.getId(), log.getActorId(), log.getAction(), log.getEntityType(),
				log.getEntityId(), log.getDetails(), log.getCreatedAt());
	}
}
