package com.example.recruitment.dto.report;

import com.example.recruitment.entity.enums.ReportStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code PATCH /api/admin/reports/{id}} (UC-45). Only RESOLVED and DISMISSED are accepted; the service
 * checks that, because the rule is about the value, not its format.
 */
public record UpdateReportStatusRequest(
		@NotNull(message = "Trạng thái không được để trống")
		ReportStatus status,

		@Size(max = 1000, message = "Ghi chú tối đa 1000 ký tự")
		String note
) {
}
