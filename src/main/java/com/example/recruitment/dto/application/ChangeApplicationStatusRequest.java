package com.example.recruitment.dto.application;

import com.example.recruitment.entity.enums.ApplicationStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A recruiter moving an application to another status (UC-37). The note is optional, even for a rejection. */
public record ChangeApplicationStatusRequest(
		@NotNull(message = "Vui lòng chọn trạng thái mới")
		ApplicationStatus status,

		@Size(max = 2000, message = "Ghi chú tối đa 2000 ký tự")
		String note
) {
}
