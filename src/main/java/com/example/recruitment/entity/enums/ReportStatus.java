package com.example.recruitment.entity.enums;

/**
 * Handling state of a report. OPEN is the starting state; the admin API moves a report to RESOLVED or DISMISSED.
 * REVIEWING exists in the schema but is not set by any endpoint yet.
 */
public enum ReportStatus {
	OPEN,
	REVIEWING,
	RESOLVED,
	DISMISSED
}
