package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.audit.AuditLogResponse;
import com.example.recruitment.entity.AuditLog;
import com.example.recruitment.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/** Read side of the audit log for administrators (UC-46). Entries are written by {@link AuditLogService}. */
@Service
@RequiredArgsConstructor
public class AdminAuditLogService {

	/** Upper bound for the page size of the audit list. */
	static final int MAX_PAGE_SIZE = 100;

	private final AuditLogRepository auditLogRepository;

	/** Newest first. Each filter is optional; {@code entityType} is compared in upper case, as it is stored. */
	@Transactional(readOnly = true)
	public PageResponse<AuditLogResponse> search(String entityType, String entityId, Long actorId, int page, int size) {
		Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
				Sort.by(Sort.Direction.DESC, "id"));
		Page<AuditLog> result = auditLogRepository.search(normalizeType(entityType), trimToNull(entityId), actorId,
				pageable);
		return PageResponse.of(result.getContent().stream().map(AuditLogResponse::from).toList(), result);
	}

	private static String normalizeType(String entityType) {
		String text = trimToNull(entityType);
		return text == null ? null : text.toUpperCase(Locale.ROOT);
	}

	private static String trimToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
