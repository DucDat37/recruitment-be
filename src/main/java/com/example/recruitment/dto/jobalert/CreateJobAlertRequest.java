package com.example.recruitment.dto.jobalert;

import com.example.recruitment.entity.JobAlertFilters;
import com.example.recruitment.entity.enums.JobAlertFrequency;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body of POST /api/candidate/job-alerts (UC-41). A missing frequency means DAILY (decision P9-11). */
public record CreateJobAlertRequest(
		@NotBlank(message = "Tên alert không được để trống")
		@Size(max = 120, message = "Tên alert tối đa 120 ký tự")
		String name,

		@NotNull(message = "Bộ lọc không được để trống")
		JobAlertFilters filters,

		JobAlertFrequency frequency
) {
}
