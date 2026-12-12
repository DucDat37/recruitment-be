package com.example.recruitment.dto.report;

import com.example.recruitment.entity.Report;
import com.example.recruitment.entity.enums.ReportStatus;
import com.example.recruitment.entity.enums.ReportTargetType;

import java.time.LocalDateTime;

/** A report as returned to the reporter and to administrators. */
public record ReportResponse(
		Long id,
		Long reporterId,
		ReportTargetType targetType,
		Long targetId,
		String reason,
		String details,
		ReportStatus status,
		Long reviewedBy,
		String adminNote,
		LocalDateTime createdAt,
		LocalDateTime resolvedAt
) {

	public static ReportResponse from(Report report) {
		return new ReportResponse(report.getId(), report.getReporterId(), report.getTargetType(),
				report.getTargetId(), report.getReason(), report.getDetails(), report.getStatus(),
				report.getReviewedBy(), report.getAdminNote(), report.getCreatedAt(), report.getResolvedAt());
	}
}
