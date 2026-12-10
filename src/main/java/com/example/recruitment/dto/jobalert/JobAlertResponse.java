package com.example.recruitment.dto.jobalert;

import com.example.recruitment.entity.JobAlert;
import com.example.recruitment.entity.JobAlertFilters;
import com.example.recruitment.entity.enums.JobAlertFrequency;

import java.time.LocalDateTime;

/** One job alert of the candidate (UC-41). */
public record JobAlertResponse(
		Long id,
		String name,
		JobAlertFilters filters,
		JobAlertFrequency frequency,
		boolean enabled,
		LocalDateTime lastCheckedAt,
		LocalDateTime createdAt,
		LocalDateTime updatedAt
) {

	public static JobAlertResponse from(JobAlert alert) {
		return new JobAlertResponse(alert.getId(), alert.getName(), alert.getFilters(), alert.getFrequency(),
				alert.isEnabled(), alert.getLastCheckedAt(), alert.getCreatedAt(), alert.getUpdatedAt());
	}
}
