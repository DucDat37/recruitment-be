package com.example.recruitment.dto.report;

import com.example.recruitment.entity.enums.ReportTargetType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /api/reports} (UC-44). */
public record CreateReportRequest(
		@NotNull(message = "Loại đối tượng không được để trống")
		ReportTargetType targetType,

		@NotNull(message = "Mã đối tượng không được để trống")
		@Positive(message = "Mã đối tượng không hợp lệ")
		Long targetId,

		@NotBlank(message = "Vui lòng nhập lý do báo cáo")
		@Size(max = 120, message = "Lý do tối đa 120 ký tự")
		String reason,

		@Size(max = 2000, message = "Chi tiết tối đa 2000 ký tự")
		String details
) {
}
