package com.example.recruitment.service;

import com.example.recruitment.entity.AuditLog;
import com.example.recruitment.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/** Writes audit entries for sensitive actions (UC-10 and later). */
@Service
@RequiredArgsConstructor
public class AuditLogService {

	private final AuditLogRepository auditLogRepository;

	/** Joins the caller's transaction, so the entry is saved only if the change it describes is saved. */
	@Transactional
	public void record(Long actorId, String action, String entityType, String entityId, Map<String, Object> details) {
		auditLogRepository.save(new AuditLog(actorId, action, entityType, entityId, details));
	}
}
