package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.common.SlugUtils;
import com.example.recruitment.dto.job.ChangeJobStatusRequest;
import com.example.recruitment.dto.job.JobCategoryRef;
import com.example.recruitment.dto.job.JobCreatorResponse;
import com.example.recruitment.dto.job.JobRequest;
import com.example.recruitment.dto.job.JobSkillResponse;
import com.example.recruitment.dto.job.RecruiterJobResponse;
import com.example.recruitment.dto.job.RecruiterJobSummaryResponse;
import com.example.recruitment.dto.job.UpdateJobSkillsRequest;
import com.example.recruitment.dto.job.UpdateJobSkillsRequest.SkillItem;
import com.example.recruitment.entity.AiProcessingJob;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.JobCategory;
import com.example.recruitment.entity.JobSkill;
import com.example.recruitment.entity.RecruiterProfile;
import com.example.recruitment.entity.Skill;
import com.example.recruitment.entity.enums.AiJobStatus;
import com.example.recruitment.entity.enums.AiTaskType;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.entity.enums.SystemSettingKey;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.AiProcessingJobRepository;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.JobCategoryRepository;
import com.example.recruitment.repository.JobRepository;
import com.example.recruitment.repository.JobSearchRepository;
import com.example.recruitment.repository.JobSkillRepository;
import com.example.recruitment.repository.RecruiterProfileRepository;
import com.example.recruitment.repository.SkillRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Job postings for recruiters (UC-23 to UC-25): create, list, read, edit, set skills and change status.
 *
 * <p>A job belongs to the company of the recruiter who created it. Its creator and the company's OWNER and ADMIN
 * may manage it; a MEMBER only manages their own jobs. A job of another company answers 404, a job of the same
 * company the caller may not manage answers 403.</p>
 *
 * <p>Content and skills can only change while the job is DRAFT or PAUSED, so every change becomes visible through
 * a PUBLISH, and PUBLISH is the only place that queues {@code EMBED_JOB} for the AI worker
 * ({@code docs/ai-service-contract.md}, sections 3.1 and 8A). Every change locks the job row first.</p>
 */
@Service
public class RecruiterJobService {

	/** Time zone of every DATETIME column (see the contract): the job dates are compared with it. */
	static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	static final int MAX_PAGE_SIZE = 50;
	/** Column length of jobs.slug is 240: the title part leaves room for "-" and the id. */
	private static final int SLUG_TITLE_MAX_LENGTH = 200;
	private static final BigDecimal DEFAULT_WEIGHT = new BigDecimal("1.00");
	private static final Set<JobStatus> EDITABLE = Set.of(JobStatus.DRAFT, JobStatus.PAUSED);

	private final JobRepository jobRepository;
	private final JobSkillRepository jobSkillRepository;
	private final JobSearchRepository jobSearchRepository;
	private final RecruiterProfileRepository recruiterProfileRepository;
	private final CompanyRepository companyRepository;
	private final JobCategoryRepository categoryRepository;
	private final SkillRepository skillRepository;
	private final AiProcessingJobRepository aiJobRepository;
	private final Clock clock;
	private final SystemSettingService systemSettingService;
	private final ApplicationEventPublisher eventPublisher;

	@Autowired
	public RecruiterJobService(JobRepository jobRepository, JobSkillRepository jobSkillRepository,
							   JobSearchRepository jobSearchRepository,
							   RecruiterProfileRepository recruiterProfileRepository,
							   CompanyRepository companyRepository, JobCategoryRepository categoryRepository,
							   SkillRepository skillRepository, AiProcessingJobRepository aiJobRepository,
							   SystemSettingService systemSettingService,
							   ApplicationEventPublisher eventPublisher) {
		this(jobRepository, jobSkillRepository, jobSearchRepository, recruiterProfileRepository, companyRepository,
				categoryRepository, skillRepository, aiJobRepository, systemSettingService, Clock.system(ZONE), eventPublisher);
	}

	/** For tests: a fixed clock. */
	RecruiterJobService(JobRepository jobRepository, JobSkillRepository jobSkillRepository,
						JobSearchRepository jobSearchRepository, RecruiterProfileRepository recruiterProfileRepository,
						CompanyRepository companyRepository, JobCategoryRepository categoryRepository,
						SkillRepository skillRepository, AiProcessingJobRepository aiJobRepository,
						SystemSettingService systemSettingService, Clock clock,
						ApplicationEventPublisher eventPublisher) {
		this.jobRepository = jobRepository;
		this.jobSkillRepository = jobSkillRepository;
		this.jobSearchRepository = jobSearchRepository;
		this.recruiterProfileRepository = recruiterProfileRepository;
		this.companyRepository = companyRepository;
		this.categoryRepository = categoryRepository;
		this.skillRepository = skillRepository;
		this.aiJobRepository = aiJobRepository;
		this.eventPublisher = eventPublisher;
		this.systemSettingService = systemSettingService;
		this.clock = clock;
	}

	/** Creates a DRAFT job for the caller's company (UC-23). Refused while the company is SUSPENDED. */
	@Transactional
	public RecruiterJobResponse create(Long userId, JobRequest request) {
		RecruiterProfile profile = requireProfile(userId);
		Company company = findCompany(profile.getCompanyId());
		ensureNotSuspended(company);
		JobCategory category = validate(request);

		Job job = new Job(profile.getCompanyId(), userId);
		apply(job, request, company.getName());
		// The slug ends with the id, which only exists after the insert: store a unique placeholder first.
		job.setSlug(UUID.randomUUID().toString());
		job = jobRepository.save(job);
		job.setSlug(slugFor(job.getTitle(), job.getId()));
		return toResponse(job, profile, category, List.of(), Map.of());
	}

	/**
	 * The caller's jobs (UC-23). OWNER and ADMIN see every job of the company unless {@code mine} is true; a
	 * MEMBER always sees only their own.
	 *
	 * @param status the status users see (an expired PUBLISHED job is EXPIRED), or null for all
	 */
	@Transactional(readOnly = true)
	public PageResponse<RecruiterJobSummaryResponse> list(Long userId, JobStatus status, boolean mine, int page,
														   int size) {
		RecruiterProfile profile = requireProfile(userId);
		Long createdBy = mine || !profile.getMembershipRole().canManageCompany() ? userId : null;
		LocalDateTime now = now();
		Page<Job> result = jobSearchRepository.findForRecruiter(profile.getCompanyId(), createdBy, status, now,
				PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE)));

		List<Long> jobIds = result.getContent().stream().map(Job::getId).toList();
		Map<Long, Long> skillCounts = jobIds.isEmpty() ? Map.of() : jobSkillRepository.findByJobIdIn(jobIds).stream()
				.collect(Collectors.groupingBy(JobSkill::getJobId, Collectors.counting()));
		Map<Long, RecruiterProfile> creators = findProfiles(result.getContent().stream().map(Job::getCreatedBy)
				.collect(Collectors.toSet()));
		List<RecruiterJobSummaryResponse> items = result.getContent().stream()
				.map(job -> new RecruiterJobSummaryResponse(job.getId(), job.getSlug(), job.getTitle(),
						job.effectiveStatus(now), job.getEmploymentType(), job.getWorkplaceType(), job.getLocation(),
						skillCounts.getOrDefault(job.getId(), 0L).intValue(),
						creator(job.getCreatedBy(), creators.get(job.getCreatedBy())), job.getPublishedAt(),
						job.getExpiresAt(), job.getCreatedAt(), job.getUpdatedAt()))
				.toList();
		return PageResponse.of(items, result);
	}

	/** One job the caller may manage. */
	@Transactional(readOnly = true)
	public RecruiterJobResponse get(Long userId, Long jobId) {
		RecruiterProfile profile = requireProfile(userId);
		Job job = jobRepository.findById(jobId).orElseThrow(RecruiterJobService::jobNotFound);
		ensureCanManage(profile, job);
		return toResponse(job);
	}

	/** Replaces the content of a DRAFT or PAUSED job (UC-23). The slug follows a new title. */
	@Transactional
	public RecruiterJobResponse update(Long userId, Long jobId, JobRequest request) {
		Job job = lockManageable(userId, jobId);
		Company company = findCompany(job.getCompanyId());
		ensureNotSuspended(company);
		ensureEditable(job);
		validate(request);
		String oldTitle = job.getTitle();
		apply(job, request, company.getName());
		if (!job.getTitle().equals(oldTitle)) {
			job.setSlug(slugFor(job.getTitle(), job.getId()));
		}
		return toResponse(job);
	}

	/**
	 * Replaces the skills of a DRAFT or PAUSED job (UC-24). A skill id may appear once; missing {@code isRequired}
	 * means required and missing {@code weight} means 1.00.
	 */
	@Transactional
	public RecruiterJobResponse updateSkills(Long userId, Long jobId, UpdateJobSkillsRequest request) {
		Job job = lockManageable(userId, jobId);
		ensureNotSuspended(findCompany(job.getCompanyId()));
		ensureEditable(job);

		Set<Long> seen = new HashSet<>();
		List<Long> duplicates = request.skills().stream().map(SkillItem::skillId).filter(id -> !seen.add(id))
				.distinct().toList();
		if (!duplicates.isEmpty()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "DUPLICATE_SKILL",
					"Kỹ năng có mã " + joinIds(duplicates) + " bị lặp lại trong danh sách.");
		}
		Map<Long, Skill> skills = findSkills(seen);
		List<Long> missing = seen.stream().filter(id -> !skills.containsKey(id)).sorted().toList();
		if (!missing.isEmpty()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "SKILL_NOT_FOUND",
					"Không tìm thấy kỹ năng có mã " + joinIds(missing) + ".");
		}

		jobSkillRepository.deleteAllOfJob(jobId);
		List<JobSkill> jobSkills = request.skills().stream()
				.map(item -> new JobSkill(jobId, item.skillId(),
						item.isRequired() == null || item.isRequired(),
						item.weight() == null ? DEFAULT_WEIGHT : item.weight().setScale(2)))
				.toList();
		if (!jobSkills.isEmpty()) {
			jobSkillRepository.saveAll(jobSkills);
		}
		return toResponse(job, findProfiles(Set.of(job.getCreatedBy())).get(job.getCreatedBy()),
				findCategory(job.getCategoryId()), jobSkills, skills);
	}

	/**
	 * Publishes, pauses or closes a job (UC-25).
	 *
	 * <ul>
	 *   <li>PUBLISH: from DRAFT, PAUSED or EXPIRED. The company must be VERIFIED and the job must have a required
	 *   skill. Sets {@code expiresAt} (see {@link ChangeJobStatusRequest}), {@code publishedAt} the first time, and
	 *   queues {@code EMBED_JOB} unless one is already waiting.</li>
	 *   <li>PAUSE: from PUBLISHED (not expired).</li>
	 *   <li>CLOSE: from any status but CLOSED, which is final. Allowed even while the company is SUSPENDED.</li>
	 * </ul>
	 */
	@Transactional
	public RecruiterJobResponse changeStatus(Long userId, Long jobId, ChangeJobStatusRequest request) {
		Job job = lockManageable(userId, jobId);
		LocalDateTime now = now();
		JobStatus current = job.effectiveStatus(now);
		switch (request.action()) {
			case PUBLISH -> publish(job, current, request.expiresAt(), now);
			case PAUSE -> {
				ensureTransition(current == JobStatus.PUBLISHED, current, "tạm dừng");
				job.setStatus(JobStatus.PAUSED);
			}
			case CLOSE -> {
				ensureTransition(current != JobStatus.CLOSED, current, "đóng");
				job.setStatus(JobStatus.CLOSED);
			}
		}
		return toResponse(job);
	}

	private void publish(Job job, JobStatus current, LocalDateTime requestedExpiry, LocalDateTime now) {
		ensureTransition(current == JobStatus.DRAFT || current == JobStatus.PAUSED || current == JobStatus.EXPIRED,
				current, "đăng");
		Company company = findCompany(job.getCompanyId());
		ensureNotSuspended(company);
		if (company.getStatus() != CompanyStatus.VERIFIED) {
			throw new ApiException(HttpStatus.CONFLICT, "COMPANY_NOT_VERIFIED",
					"Công ty chưa được duyệt nên chưa thể đăng tin.");
		}
		if (jobSkillRepository.countByJobIdAndRequiredTrue(job.getId()) == 0) {
			throw new ApiException(HttpStatus.CONFLICT, "JOB_SKILLS_REQUIRED",
					"Tin cần ít nhất một kỹ năng bắt buộc trước khi đăng.");
		}
		job.setExpiresAt(expiryFor(job, current, requestedExpiry, now));
		boolean firstPublish = job.getPublishedAt() == null;
		if (firstPublish) {
			job.setPublishedAt(now);
		}
		job.setStatus(JobStatus.PUBLISHED);
		if (!aiJobRepository.existsByJobIdAndTaskTypeAndStatus(job.getId(), AiTaskType.EMBED_JOB,
				AiJobStatus.QUEUED)) {
			aiJobRepository.save(AiProcessingJob.queuedForJob(job.getId()));
		}
		if (firstPublish) {
			eventPublisher.publishEvent(new JobPublishedEvent(job.getId(), job.getCompanyId(), job.getTitle()));
		}
	}

	/**
	 * The requested expiry if it is within the maximum publish days (system setting). Without one: the current expiry of a
	 * paused job that has not passed yet, otherwise the default publish days (system setting) from now.
	 */
	private LocalDateTime expiryFor(Job job, JobStatus current, LocalDateTime requested, LocalDateTime now) {
		if (requested != null) {
			int maxDays = systemSettingService.intValue(SystemSettingKey.MAX_JOB_PUBLISH_DAYS);
			if (!requested.isAfter(now) || requested.isAfter(now.plusDays(maxDays))) {
				throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_EXPIRES_AT",
						"Hạn đăng tin phải sau thời điểm hiện tại và không quá " + maxDays + " ngày.");
			}
			return requested;
		}
		if (current == JobStatus.PAUSED && job.getExpiresAt() != null && job.getExpiresAt().isAfter(now)) {
			return job.getExpiresAt();
		}
		return now.plusDays(systemSettingService.intValue(SystemSettingKey.DEFAULT_JOB_PUBLISH_DAYS));
	}

	private static void ensureTransition(boolean allowed, JobStatus current, String actionName) {
		if (!allowed) {
			throw new ApiException(HttpStatus.CONFLICT, "INVALID_JOB_STATUS_TRANSITION",
					"Không thể " + actionName + " tin đang ở trạng thái " + current + ".");
		}
	}

	private static void ensureEditable(Job job) {
		if (!EDITABLE.contains(job.getStatus())) {
			throw new ApiException(HttpStatus.CONFLICT, "JOB_NOT_EDITABLE",
					"Chỉ sửa được tin ở trạng thái nháp hoặc tạm dừng. Hãy tạm dừng tin trước khi sửa.");
		}
	}

	private static void ensureNotSuspended(Company company) {
		if (company.getStatus() == CompanyStatus.SUSPENDED) {
			throw new ApiException(HttpStatus.CONFLICT, "COMPANY_SUSPENDED",
					"Công ty đang bị tạm khóa nên không thể thay đổi tin tuyển dụng.");
		}
	}

	/** Checks the salary range and the category; returns the category, or null when none is given. */
	private JobCategory validate(JobRequest request) {
		if (request.salaryMin() != null && request.salaryMax() != null
				&& request.salaryMin().compareTo(request.salaryMax()) > 0) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SALARY_RANGE",
					"Mức lương tối thiểu không được lớn hơn mức lương tối đa.");
		}
		if (request.categoryId() == null) {
			return null;
		}
		return categoryRepository.findById(request.categoryId())
				.orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "CATEGORY_NOT_FOUND",
						"Không tìm thấy danh mục nghề."));
	}

	private static void apply(Job job, JobRequest request, String companyName) {
		job.setTitle(request.title().trim());
		job.setDescription(request.description().trim());
		job.setRequirements(trimToNull(request.requirements()));
		job.setBenefits(trimToNull(request.benefits()));
		job.setEmploymentType(request.employmentType());
		job.setWorkplaceType(request.workplaceType());
		job.setExperienceLevel(request.experienceLevel());
		job.setMinExperienceMonths(request.minExperienceMonths() == null ? 0 : request.minExperienceMonths());
		job.setSalaryMin(request.salaryMin());
		job.setSalaryMax(request.salaryMax());
		String currency = trimToNull(request.salaryCurrency());
		job.setSalaryCurrency(currency == null ? Job.DEFAULT_CURRENCY : currency.toUpperCase(Locale.ROOT));
		job.setLocation(trimToNull(request.location()));
		job.setOpenings(request.openings() == null ? 1 : request.openings());
		job.setCategoryId(request.categoryId());
		job.setSearchText(JobText.searchText(job.getTitle(), job.getRequirements(), job.getDescription(),
				companyName));
		job.setLocationSearch(JobText.normalizeOrNull(job.getLocation()));
	}

	static String slugFor(String title, Long id) {
		String base = SlugUtils.toSlug(title, SLUG_TITLE_MAX_LENGTH);
		return (base.isEmpty() ? "tin-tuyen-dung" : base) + "-" + id;
	}

	/** Locks the job and checks the caller may manage it. */
	private Job lockManageable(Long userId, Long jobId) {
		RecruiterProfile profile = requireProfile(userId);
		Job job = jobRepository.findByIdForUpdate(jobId).orElseThrow(RecruiterJobService::jobNotFound);
		ensureCanManage(profile, job);
		return job;
	}

	/** Used by RecruiterApplicationService too: applications follow the access rule of their job. */
	static void ensureCanManage(RecruiterProfile profile, Job job) {
		if (!job.getCompanyId().equals(profile.getCompanyId())) {
			throw jobNotFound();
		}
		if (!job.getCreatedBy().equals(profile.getUserId()) && !profile.getMembershipRole().canManageCompany()) {
			throw new ApiException(HttpStatus.FORBIDDEN, "JOB_PERMISSION_DENIED",
					"Bạn chỉ quản lý được tin do mình tạo. Tin của người khác do chủ sở hữu hoặc quản lý của công ty phụ trách.");
		}
	}

	private RecruiterProfile requireProfile(Long userId) {
		return recruiterProfileRepository.findById(userId)
				.orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "RECRUITER_PROFILE_REQUIRED",
						"Bạn cần đăng ký công ty hoặc gia nhập một công ty trước khi đăng tin tuyển dụng."));
	}

	private Company findCompany(Long companyId) {
		return companyRepository.findById(companyId)
				.orElseThrow(() -> new IllegalStateException("Company " + companyId + " does not exist"));
	}

	private JobCategory findCategory(Long categoryId) {
		return categoryId == null ? null : categoryRepository.findById(categoryId).orElse(null);
	}

	private Map<Long, Skill> findSkills(Collection<Long> ids) {
		if (ids.isEmpty()) {
			return Map.of();
		}
		return skillRepository.findAllById(ids).stream().collect(Collectors.toMap(Skill::getId, Function.identity()));
	}

	private Map<Long, RecruiterProfile> findProfiles(Collection<Long> userIds) {
		if (userIds.isEmpty()) {
			return Map.of();
		}
		return recruiterProfileRepository.findAllById(userIds).stream()
				.collect(Collectors.toMap(RecruiterProfile::getUserId, Function.identity()));
	}

	private RecruiterJobResponse toResponse(Job job) {
		List<JobSkill> jobSkills = jobSkillRepository.findByJobId(job.getId());
		return toResponse(job, findProfiles(Set.of(job.getCreatedBy())).get(job.getCreatedBy()),
				findCategory(job.getCategoryId()), jobSkills,
				findSkills(jobSkills.stream().map(JobSkill::getSkillId).toList()));
	}

	private RecruiterJobResponse toResponse(Job job, RecruiterProfile creator, JobCategory category,
											List<JobSkill> jobSkills, Map<Long, Skill> skills) {
		List<JobSkillResponse> skillResponses = jobSkills.stream()
				.filter(jobSkill -> skills.containsKey(jobSkill.getSkillId()))
				.map(jobSkill -> {
					Skill skill = skills.get(jobSkill.getSkillId());
					return new JobSkillResponse(skill.getId(), skill.getName(), skill.getCategory(),
							jobSkill.isRequired(), jobSkill.getWeight());
				})
				.sorted(Comparator.comparing(JobSkillResponse::isRequired).reversed()
						.thenComparing(JobSkillResponse::weight, Comparator.reverseOrder())
						.thenComparing(JobSkillResponse::name, String.CASE_INSENSITIVE_ORDER))
				.toList();
		JobCategoryRef categoryRef = category == null ? null
				: new JobCategoryRef(category.getId(), category.getName(), category.getSlug());
		return new RecruiterJobResponse(job.getId(), job.getSlug(), job.getTitle(), job.effectiveStatus(now()),
				job.getDescription(), job.getRequirements(), job.getBenefits(), job.getEmploymentType(),
				job.getWorkplaceType(), job.getExperienceLevel(), job.getMinExperienceMonths(), job.getSalaryMin(),
				job.getSalaryMax(), job.getSalaryCurrency(), job.getLocation(), job.getOpenings(), categoryRef,
				skillResponses, creator(job.getCreatedBy(), creator), job.getPublishedAt(), job.getExpiresAt(),
				job.getCreatedAt(), job.getUpdatedAt());
	}

	private static JobCreatorResponse creator(Long userId, RecruiterProfile profile) {
		return new JobCreatorResponse(userId, profile == null ? null : profile.getFullName());
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}

	static ApiException jobNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "JOB_NOT_FOUND", "Không tìm thấy tin tuyển dụng.");
	}

	private static String joinIds(Collection<Long> ids) {
		return ids.stream().map(String::valueOf).collect(Collectors.joining(", "));
	}

	private static String trimToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
