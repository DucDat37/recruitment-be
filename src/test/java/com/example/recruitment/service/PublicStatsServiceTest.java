package com.example.recruitment.service;

import com.example.recruitment.dto.dashboard.PublicStatsResponse;
import com.example.recruitment.dto.dashboard.PublicStatsResponse.IndustryJobCount;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.JobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Date;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicStatsServiceTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 11, 16, 0);

	@Mock
	private JobRepository jobRepository;
	@Mock
	private CompanyRepository companyRepository;

	private PublicStatsService service;

	@BeforeEach
	void setUp() {
		Clock clock = Clock.fixed(Instant.parse("2026-12-11T09:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));
		service = new PublicStatsService(jobRepository, companyRepository, clock);
	}

	@Test
	void countsAndIndustriesComeFromTheRepository() {
		when(jobRepository.countOpenPublishedSince(NOW, NOW.minusHours(24))).thenReturn(1L);
		when(jobRepository.countOpen(NOW)).thenReturn(5L);
		when(jobRepository.countHiringCompanies(NOW)).thenReturn(2L);
		when(jobRepository.countOpenByRootCategory(NOW))
				.thenReturn(List.<Object[]>of(new Object[]{5L, "Kinh doanh - Bán hàng", 7L}));

		PublicStatsResponse response = service.stats();

		assertThat(response.newJobsLast24Hours()).isEqualTo(1L);
		assertThat(response.openJobs()).isEqualTo(5L);
		assertThat(response.hiringCompanies()).isEqualTo(2L);
		assertThat(response.jobsByIndustry()).containsExactly(new IndustryJobCount(5L, "Kinh doanh - Bán hàng", 7L));
		assertThat(response.latestJobs()).isEmpty();
	}

	@Test
	void theTrendHasOneEntryPerDayAndZeroForDaysWithoutPostings() {
		when(jobRepository.countPublishedPerDaySince(any(LocalDateTime.class)))
				.thenReturn(List.<Object[]>of(new Object[]{Date.valueOf("2026-12-10"), 2L}));

		PublicStatsResponse response = service.stats();

		assertThat(response.jobTrend()).hasSize(PublicStatsService.TREND_DAYS);
		assertThat(response.jobTrend().get(0).date()).isEqualTo(LocalDate.of(2026, 11, 12));
		assertThat(response.jobTrend().get(response.jobTrend().size() - 1).date())
				.isEqualTo(LocalDate.of(2026, 12, 11));
		assertThat(response.jobTrend().get(28).date()).isEqualTo(LocalDate.of(2026, 12, 10));
		assertThat(response.jobTrend().get(28).count()).isEqualTo(2L);
		assertThat(response.jobTrend().get(29).count()).isZero();
	}
}
