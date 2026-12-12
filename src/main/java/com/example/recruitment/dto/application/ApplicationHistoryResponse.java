package com.example.recruitment.dto.application;

import com.example.recruitment.entity.enums.ApplicationStatus;

import java.time.LocalDateTime;

/** One status change of an application (UC-38). The first entry has no {@code oldStatus}: it is the submission. */
public record ApplicationHistoryResponse(
		ApplicationStatus oldStatus,
		ApplicationStatus newStatus,
		String note,
		LocalDateTime changedAt
) {
}
