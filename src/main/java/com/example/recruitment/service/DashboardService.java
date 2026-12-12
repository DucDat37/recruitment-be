package com.example.recruitment.service;

import com.example.recruitment.common.TtlCache;
import com.example.recruitment.dto.dashboard.AdminDashboardResponse;
import com.example.recruitment.dto.dashboard.AdminDashboardResponse.ModelRef;
import com.example.recruitment.dto.dashboard.RecruiterDashboardResponse;
import com.example.recruitment.dto.dashboard.RecruiterDashboardResponse.JobApplicationCount;
import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.enums.AiJobStatus;
import com.example.recruitment.entity.enums.ApplicationStatus;
import com.example.recruitment.entity.enums.CompanyStatus;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Statistics for the admin dashboard and the recruiter dashboard (UC-52). Results are cached for five minutes
 * (plan P11-10).
 */
@Service
public class DashboardService {

	static final Duration CACHE_TTL = Duration.ofMinutes(5);
	private static final String ADMIN_KEY = "admin";

	private final UserRepository userRepository;
	private final CompanyRepository companyRepository;
	private final JobRepository jobRepository;
	private final ApplicationRepository applicationRepository;
	private final ReportRepository reportRepository;
	private final AiProcessingJobRepository aiJobRepository;
	private final ModelVersionRepository modelVersionRepository;
	private final Clock clock;
	private final TtlCache<String, AdminDashboardResponse> adminCache;
	private final TtlCache<Long, RecruiterDashboardResponse> recruiterCache;

	@Autowired
	public DashboardService(UserRepository userRepository, CompanyRepository companyRepository,
							JobRepository jobRepository, ApplicationRepository applicationRepository,
							ReportRepository reportRepository, AiProcessingJobRepository aiJobRepository,
							ModelVersionRepository modelVersionRepository) {
		this(userRepository, companyRepository, jobRepository, applicationRepository, reportRepository, aiJobRepository,
				modelVersionRepository, Clock.system(RecruiterJobService.ZONE));
	}

	/** For tests: a fixed clock. */
	DashboardService(UserRepository userRepository, CompanyRepository companyRepository, JobRepository jobRepository,
					 ApplicationRepository applicationRepository, ReportRepository reportRepository,
					 AiProcessingJobRepository aiJobRepository, ModelVersionRepository modelVersionRepository,
					 Clock clock) {
		this.userRepository = userRepository;
		this.companyRepository = companyRepository;
		this.jobRepository = jobRepository;
		this.applicationRepository = applicationRepository;
		this.reportRepository = reportRepository;
		this.aiJobRepository = aiJobRepository;
		this.modelVersionRepository = modelVersionRepository;
		this.clock = clock;
		this.adminCache = new TtlCache<>(CACHE_TTL, clock);
		this.recruiterCache = new TtlCache<>(CACHE_TTL, clock);
	}

	@Transactional(readOnly = true)
	public AdminDashboardResponse admin() {
		return adminCache.get(ADMIN_KEY, this::loadAdmin);
	}

	@Transactional(readOnly = true)
	public RecruiterDashboardResponse recruiter(Long userId) {
		return recruiterCache.get(userId, () -> loadRecruiter(userId));
	}

	private AdminDashboardResponse loadAdmin() {
		LocalDateTime now = LocalDateTime.now(clock);
		ModelRef activeMatching = modelVersionRepository.findActiveMatching()
				.map(version -> new ModelRef(version.getId(), version.getModelName(), version.getVersion()))
				.orElse(null);
		return new AdminDashboardResponse(
				countsByEnum(UserRole.class, userRepository.countByRole()),
				countsByEnum(CompanyStatus.class, companyRepository.countByStatus()),
				countsByEnum(JobStatus.class, jobRepository.countByStatus()),
				applicationRepository.countByAppliedAtAfter(now.minusHours(24)),
				applicationRepository.count(),
				reportRepository.countByStatus(ReportStatus.OPEN),
				aiJobRepository.countByStatus(AiJobStatus.FAILED),
				activeMatching);
	}

	private RecruiterDashboardResponse loadRecruiter(Long userId) {
		Map<String, Long> jobsByStatus = countsByEnum(JobStatus.class,
				jobRepository.countByStatusForCreator(userId));
		Map<String, Long> applicationsByStatus = countsByEnum(ApplicationStatus.class,
				applicationRepository.countByStatusForCreator(userId));
		long total = applicationsByStatus.values().stream().mapToLong(Long::longValue).sum();

		List<Job> jobs = jobRepository.findTop20ByCreatedByOrderByCreatedAtDesc(userId);
		Map<Long, Long> applicationCounts = new HashMap<>();
		if (!jobs.isEmpty()) {
			List<Long> jobIds = jobs.stream().map(Job::getId).toList();
			for (Object[] row : applicationRepository.countByJobIds(jobIds)) {
				applicationCounts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
			}
		}
		List<JobApplicationCount> items = jobs.stream()
				.map(job -> new JobApplicationCount(job.getId(), job.getTitle(), job.getStatus().name(),
						applicationCounts.getOrDefault(job.getId(), 0L)))
				.toList();
		return new RecruiterDashboardResponse(jobsByStatus, applicationsByStatus, total, items);
	}

	/** One entry per constant of the enum, in declaration order; a constant without rows counts 0. */
	static <E extends Enum<E>> Map<String, Long> countsByEnum(Class<E> type, List<Object[]> rows) {
		Map<String, Long> counts = new LinkedHashMap<>();
		for (E value : type.getEnumConstants()) {
			counts.put(value.name(), 0L);
		}
		for (Object[] row : rows) {
			if (row[0] != null) {
				counts.put(((Enum<?>) row[0]).name(), ((Number) row[1]).longValue());
			}
		}
		return counts;
	}
}
