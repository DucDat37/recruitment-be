package com.example.recruitment.dto.dashboard;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Market statistics shown without login (plan P11-9). Only counts and public job cards; no candidate data.
 * {@code jobTrend} has one entry per day for the last 30 days, with 0 for days without postings.
 */
public record PublicStatsResponse(
		long newJobsLast24Hours,
		long openJobs,
		long hiringCompanies,
		List<DailyJobCount> jobTrend,
		List<IndustryJobCount> jobsByIndustry,
		List<LatestJob> latestJobs
) {

	public record DailyJobCount(LocalDate date, long count) {
	}

	public record IndustryJobCount(Long categoryId, String name, long count) {
	}

	public record LatestJob(Long id, String title, String companyName, String location, LocalDateTime publishedAt) {
	}
}
