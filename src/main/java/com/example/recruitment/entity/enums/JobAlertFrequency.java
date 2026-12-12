package com.example.recruitment.entity.enums;

import java.time.Duration;

/**
 * How often a job alert reports new jobs (UC-41). {@link #period()} is the time that must pass since the last check
 * before the alert is due again (decision P9-12). INSTANT alerts are due on every scheduler run.
 */
public enum JobAlertFrequency {
	INSTANT(Duration.ZERO),
	DAILY(Duration.ofDays(1)),
	WEEKLY(Duration.ofDays(7));

	private final Duration period;

	JobAlertFrequency(Duration period) {
		this.period = period;
	}

	public Duration period() {
		return period;
	}
}
