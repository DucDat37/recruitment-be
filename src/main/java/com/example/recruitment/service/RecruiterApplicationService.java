package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.config.AppProperties;
import com.example.recruitment.dto.application.ApplicantResponse;
import com.example.recruitment.dto.application.ApplicationMatchResponse;
import com.example.recruitment.dto.application.ApplicationResumeRef;
import com.example.recruitment.dto.application.ChangeApplicationStatusRequest;
import com.example.recruitment.dto.application.JobCandidateMatchResponse;
import com.example.recruitment.dto.application.RecruiterApplicationResponse;
import com.example.recruitment.dto.recommendation.RecommendationReason;
import com.example.recruitment.dto.resume.ResumeFileResponse;
import com.example.recruitment.entity.Application;
import com.example.recruitment.entity.ApplicationStatusHistory;
import com.example.recruitment.entity.CandidateProfile;
import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.MatchResult;
import com.example.recruitment.entity.ModelVersion;
import com.example.recruitment.entity.RecruiterProfile;
import com.example.recruitment.entity.Resume;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.ApplicationStatus;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.entity.enums.MatchStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.ApplicationRepository;
import com.example.recruitment.repository.ApplicationStatusHistoryRepository;
import com.example.recruitment.repository.CandidateProfileRepository;
import com.example.recruitment.repository.JobRepository;
import com.example.recruitment.repository.MatchResultRepository;
import com.example.recruitment.repository.ModelVersionRepository;
import com.example.recruitment.repository.RecruiterProfileRepository;
import com.example.recruitment.repository.ResumeRepository;
import com.example.recruitment.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Applications seen from the recruiter side (UC-29, UC-36, UC-37) and the candidates who match a job without having
 * applied (UC-36).
 *
 * <p>An application follows the access rule of its job (see {@link RecruiterJobService}): its creator and the
 * company's OWNER and ADMIN may handle it, a MEMBER only those of their own jobs. An application of another company
 * answers 404, one of the same company the caller may not handle answers 403.</p>
 *
 * <p>Scores come from {@code match_results} with the active MATCHING model and are shown only while the job is
 * visible to everyone (contract section 9B). Nothing here calls Qdrant or the AI worker.</p>
 */
@Service
public class RecruiterApplicationService {

	static final int MAX_PAGE_SIZE = 50;
	/** Default threshold of the candidates who match a job: the same as recommendations (decision P8-13). */
	static final BigDecimal DEFAULT_MIN_SCORE = RecommendationService.MIN_SCORE;

	private final ApplicationRepository applicationRepository;
	private final ApplicationStatusHistoryRepository historyRepository;
	private final JobRepository jobRepository;
	private final RecruiterProfileRepository recruiterProfileRepository;
	private final CandidateProfileRepository candidateProfileRepository;
	private final UserRepository userRepository;
	private final ResumeRepository resumeRepository;
	private final MatchResultRepository matchResultRepository;
	private final ModelVersionRepository modelVersionRepository;
	private final CloudinaryStorageService storageService;
	private final ApplicationEventPublisher eventPublisher;
	private final Duration downloadUrlTtl;
	private final Clock clock;

	@Autowired
	public RecruiterApplicationService(ApplicationRepository applicationRepository,
									   ApplicationStatusHistoryRepository historyRepository,
									   JobRepository jobRepository, RecruiterProfileRepository recruiterProfileRepository,
									   CandidateProfileRepository candidateProfileRepository,
									   UserRepository userRepository, ResumeRepository resumeRepository,
									   MatchResultRepository matchResultRepository,
									   ModelVersionRepository modelVersionRepository,
									   CloudinaryStorageService storageService, ApplicationEventPublisher eventPublisher,
									   AppProperties properties) {
		this(applicationRepository, historyRepository, jobRepository, recruiterProfileRepository,
				candidateProfileRepository, userRepository, resumeRepository, matchResultRepository,
				modelVersionRepository, storageService, eventPublisher, properties.resume().downloadUrlTtl(),
				Clock.system(RecruiterJobService.ZONE));
	}

	/** For tests: a fixed link lifetime and clock. */
	RecruiterApplicationService(ApplicationRepository applicationRepository,
								ApplicationStatusHistoryRepository historyRepository, JobRepository jobRepository,
								RecruiterProfileRepository recruiterProfileRepository,
								CandidateProfileRepository candidateProfileRepository, UserRepository userRepository,
								ResumeRepository resumeRepository, MatchResultRepository matchResultRepository,
								ModelVersionRepository modelVersionRepository, CloudinaryStorageService storageService,
								ApplicationEventPublisher eventPublisher, Duration downloadUrlTtl, Clock clock) {
		this.applicationRepository = applicationRepository;
		this.historyRepository = historyRepository;
		this.jobRepository = jobRepository;
		this.recruiterProfileRepository = recruiterProfileRepository;
		this.candidateProfileRepository = candidateProfileRepository;
		this.userRepository = userRepository;
		this.resumeRepository = resumeRepository;
		this.matchResultRepository = matchResultRepository;
		this.modelVersionRepository = modelVersionRepository;
		this.storageService = storageService;
		this.eventPublisher = eventPublisher;
		this.downloadUrlTtl = downloadUrlTtl;
		this.clock = clock;
	}

	/**
	 * Applications to one of the caller's jobs (UC-36), withdrawn ones included unless filtered by {@code status}.
	 * Ordered by score, unscored applications last, ties to the newest (decision P8-11). While the job is not
	 * visible, every application is UNAVAILABLE and the order is by date.
	 */
	@Transactional(readOnly = true)
	public PageResponse<RecruiterApplicationResponse> listForJob(Long userId, Long jobId, ApplicationStatus status,
																 int page, int size) {
		RecruiterProfile profile = requireProfile(userId);
		Job job = jobRepository.findById(jobId).orElseThrow(RecruiterJobService::jobNotFound);
		RecruiterJobService.ensureCanManage(profile, job);

		Collection<ApplicationStatus> statuses = status == null ? EnumSet.allOf(ApplicationStatus.class) : Set.of(status);
		PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
		boolean visible = isVisible(job);
		Long modelVersionId = visible ? activeModelVersionId() : null;
		List<Application> applications = modelVersionId == null
				? applicationRepository.findForJobByAppliedAt(jobId, statuses, pageable)
				: applicationRepository.findForJobByScore(jobId, statuses, modelVersionId, pageable);
		long total = applicationRepository.countByJobIdAndStatusIn(jobId, statuses);

		List<RecruiterApplicationResponse> items = toResponses(applications, visible, modelVersionId);
		return PageResponse.of(items, new PageImpl<>(applications, pageable, total));
	}

	/**
	 * Moves an application to another status (UC-37, decision P8-7): one step forward, or REJECTED from any open
	 * status. The change is written to the history with the optional note.
	 */
	@Transactional
	public RecruiterApplicationResponse changeStatus(Long userId, Long applicationId,
													 ChangeApplicationStatusRequest request) {
		RecruiterProfile profile = requireProfile(userId);
		Application application = applicationRepository.findByIdForUpdate(applicationId)
				.orElseThrow(CandidateApplicationService::applicationNotFound);
		Job job = findJob(application);
		ensureCanHandle(profile, job);

		ApplicationStatus oldStatus = application.getStatus();
		ApplicationStatus target = request.status();
		if (!oldStatus.recruiterCanMoveTo(target)) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_APPLICATION_STATUS_TRANSITION",
					"Không thể chuyển đơn từ trạng thái " + oldStatus + " sang " + target + ".");
		}
		LocalDateTime now = now();
		application.setStatus(target);
		application.setUpdatedAt(now);
		historyRepository.save(new ApplicationStatusHistory(application.getId(), userId, oldStatus, target,
				trimToNull(request.note()), now));
		eventPublisher.publishEvent(new ApplicationStatusChangedEvent(application.getId(), job.getId(),
				application.getCandidateId(), oldStatus, target, userId));

		boolean visible = isVisible(job);
		return toResponses(List.of(application), visible, visible ? activeModelVersionId() : null).getFirst();
	}

	/** The score of the submitted resume for the job, with its reason (UC-29, decision P8-10). */
	@Transactional(readOnly = true)
	public ApplicationMatchResponse getMatch(Long userId, Long applicationId) {
		RecruiterProfile profile = requireProfile(userId);
		Application application = applicationRepository.findById(applicationId)
				.orElseThrow(CandidateApplicationService::applicationNotFound);
		Job job = findJob(application);
		ensureCanHandle(profile, job);

		if (!isVisible(job)) {
			return emptyMatch(application, MatchStatus.UNAVAILABLE);
		}
		Long modelVersionId = activeModelVersionId();
		MatchResult match = modelVersionId == null || application.getResumeId() == null ? null
				: matchResultRepository.findByResumeIdAndJobIdAndModelVersionId(application.getResumeId(), job.getId(),
				modelVersionId).orElse(null);
		if (match == null) {
			return emptyMatch(application, MatchStatus.PENDING);
		}
		RecommendationReason reason = RecommendationService.reasonOf(match);
		return new ApplicationMatchResponse(application.getId(), job.getId(), application.getResumeId(),
				MatchStatus.READY, match.getScore(), reason, RecommendationService.summaryOf(reason),
				match.getComputedAt());
	}

	/** A short-lived link to the submitted resume file (decision P8-9). The link is not stored. */
	@Transactional(readOnly = true)
	public ResumeFileResponse getResumeLink(Long userId, Long applicationId) {
		RecruiterProfile profile = requireProfile(userId);
		Application application = applicationRepository.findById(applicationId)
				.orElseThrow(CandidateApplicationService::applicationNotFound);
		ensureCanHandle(profile, findJob(application));
		Instant expiresAt = clock.instant().plus(downloadUrlTtl);
		return new ResumeFileResponse(storageService.createDownloadUrl(application.getResumeSnapshotKey(), expiresAt),
				expiresAt);
	}

	/**
	 * Candidates who have not applied to the job but match it and allow recruiters to find them (UC-36, decisions
	 * P8-1, P8-12, P8-13). Empty while the job is not visible or no MATCHING model is active.
	 *
	 * @param minScore lowest best score, 0 to 1; null means {@link #DEFAULT_MIN_SCORE}
	 */
	@Transactional(readOnly = true)
	public PageResponse<JobCandidateMatchResponse> listMatches(Long userId, Long jobId, BigDecimal minScore, int page,
															   int size) {
		RecruiterProfile profile = requireProfile(userId);
		Job job = jobRepository.findById(jobId).orElseThrow(RecruiterJobService::jobNotFound);
		RecruiterJobService.ensureCanManage(profile, job);
		BigDecimal threshold = minScore == null ? DEFAULT_MIN_SCORE : minScore;
		if (threshold.signum() < 0 || threshold.compareTo(BigDecimal.ONE) > 0) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MIN_SCORE",
					"Ngưỡng điểm phải nằm trong khoảng từ 0 đến 1.");
		}

		PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
		Long modelVersionId = isVisible(job) ? activeModelVersionId() : null;
		if (modelVersionId == null) {
			return PageResponse.of(List.of(), new PageImpl<>(List.of(), pageable, 0));
		}
		long total = matchResultRepository.countDiscoverableMatches(jobId, modelVersionId, threshold).longValue();
		List<Long> matchIds = total == 0 ? List.of()
				: matchResultRepository.findDiscoverableMatchIds(jobId, modelVersionId, threshold,
						pageable.getPageSize(), pageable.getOffset()).stream().map(Number::longValue).toList();

		Map<Long, MatchResult> matches = matchIds.isEmpty() ? Map.of()
				: matchResultRepository.findAllById(matchIds).stream()
				.collect(Collectors.toMap(MatchResult::getId, Function.identity()));
		Map<Long, Long> candidateOfResume = matches.isEmpty() ? Map.of()
				: resumeRepository.findAllById(matches.values().stream().map(MatchResult::getResumeId)
						.collect(Collectors.toSet())).stream()
				.collect(Collectors.toMap(Resume::getId, Resume::getCandidateId));
		Map<Long, CandidateProfile> profiles = findCandidateProfiles(candidateOfResume.values());

		List<JobCandidateMatchResponse> items = matchIds.stream()
				.map(matches::get)
				.filter(Objects::nonNull)
				.map(match -> {
					Long candidateId = candidateOfResume.get(match.getResumeId());
					CandidateProfile candidate = profiles.get(candidateId);
					RecommendationReason reason = RecommendationService.reasonOf(match);
					return new JobCandidateMatchResponse(candidateId,
							candidate == null ? null : candidate.getFullName(),
							candidate == null ? null : candidate.getHeadline(), match.getResumeId(), match.getScore(),
							reason, RecommendationService.summaryOf(reason));
				})
				.toList();
		return PageResponse.of(items, new PageImpl<>(items, pageable, total));
	}

	private List<RecruiterApplicationResponse> toResponses(List<Application> applications, boolean visible,
														   Long modelVersionId) {
		if (applications.isEmpty()) {
			return List.of();
		}
		Set<Long> candidateIds = applications.stream().map(Application::getCandidateId).collect(Collectors.toSet());
		Map<Long, CandidateProfile> profiles = findCandidateProfiles(candidateIds);
		Map<Long, User> users = userRepository.findAllById(candidateIds).stream()
				.collect(Collectors.toMap(User::getId, Function.identity()));
		Set<Long> resumeIds = applications.stream().map(Application::getResumeId).filter(Objects::nonNull)
				.collect(Collectors.toSet());
		Map<Long, Resume> resumes = resumeIds.isEmpty() ? Map.of() : resumeRepository.findAllById(resumeIds).stream()
				.collect(Collectors.toMap(Resume::getId, Function.identity()));
		Long jobId = applications.getFirst().getJobId();
		Map<Long, MatchResult> scores = modelVersionId == null || resumeIds.isEmpty() ? Map.of()
				: matchResultRepository.findByJobIdAndModelVersionIdAndResumeIdIn(jobId, modelVersionId, resumeIds)
				.stream().collect(Collectors.toMap(MatchResult::getResumeId, Function.identity()));

		return applications.stream().map(application -> {
			CandidateProfile candidate = profiles.get(application.getCandidateId());
			User user = users.get(application.getCandidateId());
			ApplicantResponse applicant = new ApplicantResponse(application.getCandidateId(),
					user == null ? null : user.getEmail(),
					candidate == null ? null : candidate.getFullName(),
					candidate == null ? null : candidate.getHeadline(),
					candidate == null ? null : candidate.getPhone());
			Resume resume = resumes.get(application.getResumeId());
			ApplicationResumeRef resumeRef = resume == null ? null
					: new ApplicationResumeRef(resume.getId(), resume.getOriginalFilename());
			MatchResult match = scores.get(application.getResumeId());
			MatchStatus matchStatus = !visible ? MatchStatus.UNAVAILABLE
					: match == null ? MatchStatus.PENDING : MatchStatus.READY;
			return new RecruiterApplicationResponse(application.getId(), application.getJobId(),
					application.getStatus(), application.getCoverLetter(), application.getAppliedAt(),
					application.getUpdatedAt(), applicant, resumeRef, matchStatus,
					matchStatus == MatchStatus.READY ? match.getScore() : null);
		}).toList();
	}

	private static ApplicationMatchResponse emptyMatch(Application application, MatchStatus status) {
		return new ApplicationMatchResponse(application.getId(), application.getJobId(), application.getResumeId(),
				status, null, null, null, null);
	}

	/** Like {@link RecruiterJobService#ensureCanManage}, but an application of another company answers 404 as an application. */
	private static void ensureCanHandle(RecruiterProfile profile, Job job) {
		if (!job.getCompanyId().equals(profile.getCompanyId())) {
			throw CandidateApplicationService.applicationNotFound();
		}
		RecruiterJobService.ensureCanManage(profile, job);
	}

	/** Whether anyone may see the job now: PUBLISHED, not expired, company VERIFIED (contract section 8B, step 2). */
	private boolean isVisible(Job job) {
		return !jobRepository.findVisibleIds(List.of(job.getId()), JobStatus.PUBLISHED, now(), CompanyStatus.VERIFIED)
				.isEmpty();
	}

	private Long activeModelVersionId() {
		return modelVersionRepository.findActiveMatching().map(ModelVersion::getId).orElse(null);
	}

	private Job findJob(Application application) {
		return jobRepository.findById(application.getJobId())
				.orElseThrow(() -> new IllegalStateException("Job " + application.getJobId() + " does not exist"));
	}

	private Map<Long, CandidateProfile> findCandidateProfiles(Collection<Long> candidateIds) {
		return candidateIds.isEmpty() ? Map.of() : candidateProfileRepository.findAllById(Set.copyOf(candidateIds))
				.stream().collect(Collectors.toMap(CandidateProfile::getUserId, Function.identity()));
	}

	private RecruiterProfile requireProfile(Long userId) {
		return recruiterProfileRepository.findById(userId)
				.orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "RECRUITER_PROFILE_REQUIRED",
						"Bạn cần đăng ký công ty hoặc gia nhập một công ty trước khi xem đơn ứng tuyển."));
	}

	private static String trimToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}
}
