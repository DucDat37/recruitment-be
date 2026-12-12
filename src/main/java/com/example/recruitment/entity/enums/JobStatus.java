package com.example.recruitment.entity.enums;

/**
 * Status of a job posting, matching {@code jobs.status}. A PUBLISHED job whose {@code expires_at} has passed counts
 * as EXPIRED everywhere, even before the expiry job writes EXPIRED to the row.
 */
public enum JobStatus {
	DRAFT,
	PUBLISHED,
	PAUSED,
	CLOSED,
	EXPIRED
}
