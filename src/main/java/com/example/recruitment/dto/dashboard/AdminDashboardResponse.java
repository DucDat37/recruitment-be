package com.example.recruitment.dto.dashboard;

import java.util.Map;

/**
 * Statistics for the admin dashboard (UC-52). Every enum value appears in the maps, with 0 when nothing has it.
 * {@code activeMatchingModel} is null when no matching model version is ACTIVE.
 */
public record AdminDashboardResponse(
		Map<String, Long> usersByRole,
		Map<String, Long> companiesByStatus,
		Map<String, Long> jobsByStatus,
		long applicationsLast24Hours,
		long applicationsTotal,
		long openReports,
		long failedAiJobs,
		ModelRef activeMatchingModel
) {

	public record ModelRef(Long id, String modelName, String version) {
	}
}
