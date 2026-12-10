package com.example.recruitment.dto.jobalert;

import com.example.recruitment.entity.JobAlertFilters;
import com.example.recruitment.entity.enums.JobAlertFrequency;
import jakarta.validation.constraints.Size;

/** Body of PATCH /api/candidate/job-alerts/{id} (UC-41). Only the fields that are sent change (decision P9-14). */
public record UpdateJobAlertRequest(
		@Size(max = 120, message = "Tên alert tối đa 120 ký tự")
		String name,

		JobAlertFilters filters,

		JobAlertFrequency frequency,

		Boolean enabled
) {
}
