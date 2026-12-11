package com.example.recruitment.dto.dashboard;

import java.util.List;
import java.util.Map;

/**
 * Statistics of one recruiter's own postings (UC-52, plan P11-13). {@code jobs} holds the 20 newest postings with the
 * number of applications each one received.
 */
public record RecruiterDashboardResponse(
		Map<String, Long> jobsByStatus,
		Map<String, Long> applicationsByStatus,
		long totalApplications,
		List<JobApplicationCount> jobs
) {

	public record JobApplicationCount(Long jobId, String title, String status, long applicationCount) {
	}
}
