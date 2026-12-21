package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.job.JobCategoryRef;
import com.example.recruitment.dto.job.JobSearchRequest;
import com.example.recruitment.dto.job.PublicCompanyResponse;
import com.example.recruitment.dto.job.PublicJobDetailResponse;
import com.example.recruitment.dto.job.PublicJobSkillResponse;
import com.example.recruitment.dto.job.PublicJobSummaryResponse;
import com.example.recruitment.entity.CandidateJobEvent;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.JobCategory;
import com.example.recruitment.entity.JobSkill;
import com.example.recruitment.entity.Skill;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JobEventType;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.entity.enums.UserRole;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CandidateJobEventRepository;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.JobCategoryRepository;
import com.example.recruitment.repository.JobRepository;
import com.example.recruitment.repository.JobSearchFilter;
import com.example.recruitment.repository.JobSearchRepository;
import com.example.recruitment.repository.JobSort;
import com.example.recruitment.repository.JobSkillRepository;
import com.example.recruitment.repository.SkillRepository;
import com.example.recruitment.security.AuthUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Public job search and job details (UC-27, UC-28). Only jobs anyone may see are returned: PUBLISHED, not past
 * {@code expiresAt}, of a VERIFIED company. A suspended company's jobs therefore disappear without their status
 * changing, and come back when the company is reactivated.
 *
 * <p>Keyword and location are matched against the normalized columns {@code search_text} and
 * {@code location_search} (see {@link JobText}), so accents and letter case do not matter.</p>
 */
@Service
public class PublicJobService {

	static final int MAX_PAGE_SIZE = 50;
	static final int DEFAULT_PAGE_SIZE = 20;
	static final int MAX_KEYWORD_LENGTH = 100;
	static final int MAX_KEYWORD_WORDS = 5;
	static final int MAX_SKILL_IDS = 10;
	/** A candidate's repeated views of one job within this window count as one VIEW event. */
	static final Duration VIEW_DEDUP_WINDOW = Duration.ofMinutes(30);
	private static final Set<String> CURRENCIES = Set.of("VND", "USD");

	private final JobRepository jobRepository;
	private final JobSearchRepository jobSearchRepository;
	private final JobSkillRepository jobSkillRepository;
	private final SkillRepository skillRepository;
	private final CompanyRepository companyRepository;
	private final JobCategoryRepository categoryRepository;
	private final CandidateJobEventRepository eventRepository;
	private final Clock clock;

	@Autowired
	public PublicJobService(JobRepository jobRepository, JobSearchRepository jobSearchRepository,
							JobSkillRepository jobSkillRepository, SkillRepository skillRepository,
							CompanyRepository companyRepository, JobCategoryRepository categoryRepository,
							CandidateJobEventRepository eventRepository) {
		this(jobRepository, jobSearchRepository, jobSkillRepository, skillRepository, companyRepository,
				categoryRepository, eventRepository, Clock.system(RecruiterJobService.ZONE));
	}

	/** For tests: a fixed clock. */
	PublicJobService(JobRepository jobRepository, JobSearchRepository jobSearchRepository,
					 JobSkillRepository jobSkillRepository, SkillRepository skillRepository,
					 CompanyRepository companyRepository, JobCategoryRepository categoryRepository,
					 CandidateJobEventRepository eventRepository, Clock clock) {
		this.jobRepository = jobRepository;
		this.jobSearchRepository = jobSearchRepository;
		this.jobSkillRepository = jobSkillRepository;
		this.skillRepository = skillRepository;
		this.companyRepository = companyRepository;
		this.categoryRepository = categoryRepository;
		this.eventRepository = eventRepository;
		this.clock = clock;
	}

	/**
	 * Searches published jobs in the order of {@code sort} (UC-27). Every word of {@code keyword} (at most
	 * {@value #MAX_KEYWORD_WORDS} are used) must appear in the title, requirements or description; a job matches
	 * {@code skillIds} when it asks for at least one of them; {@code salaryMin} keeps jobs whose highest salary (or
	 * only salary) reaches it in {@code salaryCurrency} (VND by default); {@code categoryId} includes its children.
	 */
	@Transactional(readOnly = true)
	public PageResponse<PublicJobSummaryResponse> search(JobSearchRequest request, JobSort sort) {
		JobSearchFilter filter = toFilter(request);
		int size = request.size() <= 0 ? DEFAULT_PAGE_SIZE : Math.min(request.size(), MAX_PAGE_SIZE);
		PageRequest pageable = PageRequest.of(Math.max(request.page(), 0), size);
		Page<Job> result = sort == JobSort.SALARY_DESC
				? jobSearchRepository.searchPublicBySalary(filter, now(), pageable)
				: jobSearchRepository.searchPublic(filter, now(), pageable);
		return PageResponse.of(toSummaries(result.getContent()), result);
	}

	/**
	 * The public cards of {@code jobs}, in the same order, with skills, company and category (UC-27). Recommendations
	 * (UC-31) show the same cards.
	 */
	List<PublicJobSummaryResponse> toSummaries(List<Job> jobs) {
		Map<Long, List<JobSkill>> skillsByJob = jobs.isEmpty() ? Map.of()
				: jobSkillRepository.findByJobIdIn(jobs.stream().map(Job::getId).toList()).stream()
				.collect(Collectors.groupingBy(JobSkill::getJobId));
		Map<Long, Skill> skills = findAll(skillsByJob.values().stream().flatMap(List::stream)
				.map(JobSkill::getSkillId).collect(Collectors.toSet()), skillRepository::findAllById, Skill::getId);
		Map<Long, Company> companies = findAll(jobs.stream().map(Job::getCompanyId).collect(Collectors.toSet()),
				companyRepository::findAllById, Company::getId);
		Map<Long, JobCategory> categories = findAll(jobs.stream().map(Job::getCategoryId)
				.filter(id -> id != null).collect(Collectors.toSet()), categoryRepository::findAllById, JobCategory::getId);

		return jobs.stream()
				.map(job -> new PublicJobSummaryResponse(job.getId(), job.getSlug(), job.getTitle(),
						job.getEmploymentType(), job.getWorkplaceType(), job.getExperienceLevel(),
						job.getMinExperienceMonths(), job.getSalaryMin(), job.getSalaryMax(), job.getSalaryCurrency(),
						job.getLocation(), job.getPublishedAt(), job.getExpiresAt(),
						categoryRef(job.getCategoryId() == null ? null : categories.get(job.getCategoryId())),
						skillResponses(skillsByJob.getOrDefault(job.getId(), List.of()), skills),
						companySummary(companies.get(job.getCompanyId()))))
				.toList();
	}

	/**
	 * A published job (UC-28). When the caller is a signed-in candidate, a VIEW event is recorded, at most once per
	 * {@link #VIEW_DEDUP_WINDOW} for the same job.
	 *
	 * @param viewer the signed-in user, or null for an anonymous visitor
	 */
	@Transactional
	public PublicJobDetailResponse getDetail(Long jobId, AuthUser viewer) {
		LocalDateTime now = now();
		Job job = jobRepository.findVisible(jobId, JobStatus.PUBLISHED, now, CompanyStatus.VERIFIED)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "JOB_NOT_FOUND",
						"Không tìm thấy tin tuyển dụng hoặc tin đã ngừng đăng."));
		if (viewer != null && viewer.role() == UserRole.CANDIDATE) {
			recordView(viewer.id(), jobId, now);
		}

		List<JobSkill> jobSkills = jobSkillRepository.findByJobId(jobId);
		Map<Long, Skill> skills = findAll(jobSkills.stream().map(JobSkill::getSkillId).toList(),
				skillRepository::findAllById, Skill::getId);
		Company company = companyRepository.findById(job.getCompanyId())
				.orElseThrow(() -> new IllegalStateException("Company " + job.getCompanyId() + " does not exist"));
		JobCategory category = job.getCategoryId() == null ? null
				: categoryRepository.findById(job.getCategoryId()).orElse(null);
		return new PublicJobDetailResponse(job.getId(), job.getSlug(), job.getTitle(), job.getDescription(),
				job.getRequirements(), job.getBenefits(), job.getEmploymentType(), job.getWorkplaceType(),
				job.getExperienceLevel(), job.getMinExperienceMonths(), job.getSalaryMin(), job.getSalaryMax(),
				job.getSalaryCurrency(), job.getLocation(), job.getOpenings(), job.getPublishedAt(),
				job.getExpiresAt(), categoryRef(category), skillResponses(jobSkills, skills),
				new PublicCompanyResponse(company.getId(), company.getName(), company.getSlug(), company.getLogoUrl(),
						company.getIndustry(), company.getSizeRange(), company.getAddress(), company.getWebsite(),
						company.getDescription()));
	}

	private void recordView(Long candidateId, Long jobId, LocalDateTime now) {
		if (!eventRepository.existsByCandidateIdAndJobIdAndEventTypeAndOccurredAtAfter(candidateId, jobId,
				JobEventType.VIEW, now.minus(VIEW_DEDUP_WINDOW))) {
			eventRepository.save(new CandidateJobEvent(candidateId, jobId, JobEventType.VIEW, now));
		}
	}

	/** Checks the search parameters and turns them into normalized LIKE patterns and id lists. */
	JobSearchFilter toFilter(JobSearchRequest request) {
		List<String> keywordPatterns = List.of();
		if (request.keyword() != null) {
			if (request.keyword().length() > MAX_KEYWORD_LENGTH) {
				throw invalid("Từ khóa tối đa " + MAX_KEYWORD_LENGTH + " ký tự");
			}
			String normalized = JobText.normalizeOrNull(request.keyword());
			if (normalized != null) {
				keywordPatterns = Arrays.stream(normalized.split(" ")).distinct().limit(MAX_KEYWORD_WORDS)
						.map(JobText::containsPattern).toList();
			}
		}
		String location = request.location() == null ? null : JobText.normalizeOrNull(request.location());

		List<Long> skillIds = request.skillIds() == null ? List.of()
				: new ArrayList<>(new LinkedHashSet<>(request.skillIds().stream().filter(id -> id != null).toList()));
		if (skillIds.size() > MAX_SKILL_IDS) {
			throw invalid("Chỉ được lọc theo tối đa " + MAX_SKILL_IDS + " kỹ năng");
		}

		String currency = request.salaryCurrency() == null || request.salaryCurrency().isBlank() ? "VND"
				: request.salaryCurrency().trim().toUpperCase(Locale.ROOT);
		if (!CURRENCIES.contains(currency)) {
			throw invalid("Đơn vị tiền tệ chỉ được là VND hoặc USD");
		}
		if (request.salaryMin() != null && request.salaryMin().signum() < 0) {
			throw invalid("Mức lương tối thiểu không được âm");
		}

		List<Long> categoryIds = List.of();
		if (request.categoryId() != null) {
			categoryIds = new ArrayList<>();
			categoryIds.add(request.categoryId());
			categoryIds.addAll(categoryRepository.findChildIds(request.categoryId()));
		}
		return new JobSearchFilter(keywordPatterns, location == null ? null : JobText.containsPattern(location),
				request.employmentType(), request.workplaceType(), request.experienceLevel(), request.salaryMin(),
				currency, categoryIds, skillIds);
	}

	private static List<PublicJobSkillResponse> skillResponses(List<JobSkill> jobSkills, Map<Long, Skill> skills) {
		return jobSkills.stream()
				.filter(jobSkill -> skills.containsKey(jobSkill.getSkillId()))
				.sorted(Comparator.comparing(JobSkill::isRequired).reversed()
						.thenComparing(JobSkill::getWeight, Comparator.reverseOrder())
						.thenComparing(jobSkill -> skills.get(jobSkill.getSkillId()).getName(),
								String.CASE_INSENSITIVE_ORDER))
				.map(jobSkill -> new PublicJobSkillResponse(jobSkill.getSkillId(),
						skills.get(jobSkill.getSkillId()).getName(), jobSkill.isRequired()))
				.toList();
	}

	private static PublicCompanyResponse companySummary(Company company) {
		return company == null ? null
				: new PublicCompanyResponse(company.getId(), company.getName(), company.getSlug(), company.getLogoUrl(), null, null,
				null, null, null);
	}

	private static JobCategoryRef categoryRef(JobCategory category) {
		return category == null ? null : new JobCategoryRef(category.getId(), category.getName(), category.getSlug());
	}

	private static <T> Map<Long, T> findAll(Collection<Long> ids, Function<Collection<Long>, List<T>> loader,
											Function<T, Long> idOf) {
		if (ids.isEmpty()) {
			return Map.of();
		}
		return loader.apply(ids).stream().collect(Collectors.toMap(idOf, Function.identity()));
	}

	private static ApiException invalid(String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}
}
