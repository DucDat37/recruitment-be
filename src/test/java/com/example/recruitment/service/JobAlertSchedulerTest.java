package com.example.recruitment.service;

import com.example.recruitment.entity.JobAlert;
import com.example.recruitment.entity.JobAlertFilters;
import com.example.recruitment.entity.enums.JobAlertFrequency;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class JobAlertSchedulerTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 10, 0);
	private static final JobAlertFilters JAVA = new JobAlertFilters("java", null, null, null, null, null, null, null, null);

	@Test
	void dailyAlertIsDueOnlyAfterADay() {
		JobAlert checkedRecently = alert(JobAlertFrequency.DAILY, NOW.minusHours(23));
		JobAlert checkedLongAgo = alert(JobAlertFrequency.DAILY, NOW.minusHours(25));

		assertThat(JobAlertScheduler.isDue(checkedRecently, NOW)).isFalse();
		assertThat(JobAlertScheduler.isDue(checkedLongAgo, NOW)).isTrue();
	}

	@Test
	void instantAlertIsDueOnEveryRun() {
		JobAlert alert = alert(JobAlertFrequency.INSTANT, NOW);

		assertThat(JobAlertScheduler.isDue(alert, NOW)).isTrue();
	}

	@Test
	void neverCheckedAlertCountsFromCreation() {
		JobAlert alert = alert(JobAlertFrequency.DAILY, NOW.minusDays(2));
		alert.setLastCheckedAt(null);

		assertThat(JobAlertScheduler.isDue(alert, NOW)).isTrue();
	}

	/** An alert created at {@code createdAt}, last checked at the same moment. */
	private static JobAlert alert(JobAlertFrequency frequency, LocalDateTime createdAt) {
		return new JobAlert(1L, "Java", JAVA, frequency, createdAt);
	}
}
