package com.example.recruitment.service;

import com.example.recruitment.dto.dashboard.AdminDashboardResponse;
import com.example.recruitment.dto.dashboard.RecruiterDashboardResponse;
import com.example.recruitment.entity.ModelVersion;
import com.example.recruitment.entity.enums.AiJobStatus;
import com.example.recruitment.entity.enums.ApplicationStatus;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.entity.enums.ReportStatus;
import com.example.recruitment.entity.enums.UserRole;
import com.example.recruitment.repository.AiProcessingJobRepository;
import com.example.recruitment.repository.ApplicationRepository;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.JobRepository;
import com.example.recruitment.repository.ModelVersionRepository;
import com.example.recruitment.repository.ReportRepository;
import com.example.recruitment.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 11, 16, 0);

	@Mock
	private UserRepository userRepository;
	@Mock
	private CompanyRepository companyRepository;
	@Mock
	private JobRepository jobRepository;
	@Mock
	private ApplicationRepository applicationRepository;
	@Mock
	private ReportRepository reportRepository;
	@Mock
	private AiProcessingJobRepository aiJobRepository;
	@Mock
	private ModelVersionRepository modelVersionRepository;

	private DashboardService service;

	@BeforeEach
	void setUp() {
		Clock clock = Clock.fixed(Instant.parse("2026-12-11T09:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));
		service = new DashboardService(userRepository, companyRepository, jobRepository, applicationRepository,
				reportRepository, aiJobRepository, modelVersionRepository, clock);
	}

	private static List<Object[]> rows(Object[]... rows) {
		return List.of(rows);
	}

	@Test
	void adminCountsListEveryEnumValueAndUseZeroWhenNothingHasIt() {
		when(userRepository.countByRole()).thenReturn(rows(new Object[]{UserRole.CANDIDATE, 4L}));
		when(companyRepository.countByStatus()).thenReturn(List.of());
		when(jobRepository.countByStatus()).thenReturn(rows(new Object[]{JobStatus.PUBLISHED, 3L}));
		when(applicationRepository.countByAppliedAtAfter(NOW.minusHours(24))).thenReturn(2L);
		when(applicationRepository.count()).thenReturn(9L);
		when(reportRepository.countByStatus(ReportStatus.OPEN)).thenReturn(1L);
		when(aiJobRepository.countByStatus(AiJobStatus.FAILED)).thenReturn(0L);
		when(modelVersionRepository.findActiveMatching()).thenReturn(Optional.empty());

		AdminDashboardResponse response = service.admin();

		assertThat(response.usersByRole()).containsEntry("CANDIDATE", 4L).containsEntry("RECRUITER", 0L);
		assertThat(response.companiesByStatus()).containsEntry("VERIFIED", 0L).containsEntry("PENDING", 0L);
		assertThat(response.jobsByStatus()).containsEntry("PUBLISHED", 3L).containsEntry("DRAFT", 0L);
		assertThat(response.applicationsLast24Hours()).isEqualTo(2L);
		assertThat(response.applicationsTotal()).isEqualTo(9L);
		assertThat(response.openReports()).isEqualTo(1L);
		assertThat(response.failedAiJobs()).isZero();
		assertThat(response.activeMatchingModel()).isNull();
	}

	@Test
	void adminShowsTheActiveMatchingModel() {
		when(modelVersionRepository.findActiveMatching())
				.thenReturn(Optional.of(new ModelVersion(7L, "skill-semantic", "1")));

		AdminDashboardResponse response = service.admin();

		assertThat(response.activeMatchingModel().id()).isEqualTo(7L);
		assertThat(response.activeMatchingModel().version()).isEqualTo("1");
	}

	@Test
	void recruiterSeesOnlyTheCountsOfTheirOwnPostings() {
		when(jobRepository.countByStatusForCreator(7L)).thenReturn(rows(new Object[]{JobStatus.PUBLISHED, 1L}));
		when(applicationRepository.countByStatusForCreator(7L))
				.thenReturn(rows(new Object[]{ApplicationStatus.APPLIED, 2L}, new Object[]{ApplicationStatus.HIRED, 1L}));
		when(jobRepository.findTop20ByCreatedByOrderByCreatedAtDesc(7L)).thenReturn(List.of());

		RecruiterDashboardResponse response = service.recruiter(7L);

		assertThat(response.jobsByStatus()).containsEntry("PUBLISHED", 1L).containsEntry("DRAFT", 0L);
		assertThat(response.applicationsByStatus()).containsEntry("APPLIED", 2L).containsEntry("WITHDRAWN", 0L);
		assertThat(response.totalApplications()).isEqualTo(3L);
		assertThat(response.jobs()).isEmpty();
	}
}
