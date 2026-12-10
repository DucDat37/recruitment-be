package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.application.ApplicationHistoryResponse;
import com.example.recruitment.dto.application.ApplicationJobRef;
import com.example.recruitment.dto.application.ApplicationResumeRef;
import com.example.recruitment.dto.application.CandidateApplicationResponse;
import com.example.recruitment.dto.application.SubmitApplicationRequest;
import com.example.recruitment.entity.Application;
import com.example.recruitment.entity.ApplicationStatusHistory;
import com.example.recruitment.entity.CandidateJobEvent;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.Resume;
import com.example.recruitment.entity.enums.ApplicationStatus;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JobEventType;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.ApplicationRepository;
import com.example.recruitment.repository.ApplicationStatusHistoryRepository;
import com.example.recruitment.repository.CandidateJobEventRepository;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.JobRepository;
import com.example.recruitment.repository.ResumeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The candidate's own applications (UC-34, UC-35, UC-38).
 *
 * <p>Submitting writes the application, its first history row and an {@code APPLY} event in one transaction
 * (decision P8-2). Submitting and withdrawing publish {@link ApplicationStatusChangedEvent}, which phase 9 turns into
 * notifications after the commit (decision P8-3). An application of another candidate answers 404.</p>
 */
@Service
public class CandidateApplicationService {

	static final int MAX_PAGE_SIZE = 50;

	private final ApplicationRepository applicationRepository;
	private final ApplicationStatusHistoryRepository historyRepository;
	private final JobRepository jobRepository;
	private final CompanyRepository companyRepository;
	private final ResumeRepository resumeRepository;
	private final CandidateJobEventRepository eventRepository;
	private final ApplicationEventPublisher eventPublisher;
	private final Clock clock;

	@Autowired
	public CandidateApplicationService(ApplicationRepository applicationRepository,
									   ApplicationStatusHistoryRepository historyRepository,
									   JobRepository jobRepository, CompanyRepository companyRepository,
									   ResumeRepository resumeRepository, CandidateJobEventRepository eventRepository,
									   ApplicationEventPublisher eventPublisher) {
		this(applicationRepository, historyRepository, jobRepository, companyRepository, resumeRepository,
				eventRepository, eventPublisher, Clock.system(RecruiterJobService.ZONE));
	}

	/** For tests: a fixed clock. */
	CandidateApplicationService(ApplicationRepository applicationRepository,
								ApplicationStatusHistoryRepository historyRepository, JobRepository jobRepository,
								CompanyRepository companyRepository, ResumeRepository resumeRepository,
								CandidateJobEventRepository eventRepository, ApplicationEventPublisher eventPublisher,
								Clock clock) {
		this.applicationRepository = applicationRepository;
		this.historyRepository = historyRepository;
		this.jobRepository = jobRepository;
		this.companyRepository = companyRepository;
		this.resumeRepository = resumeRepository;
		this.eventRepository = eventRepository;
		this.eventPublisher = eventPublisher;
		this.clock = clock;
	}

	/**
	 * Applies to a job anyone may see with one of the caller's active resumes (UC-34). A candidate applies to a job
	 * once, even after withdrawing (decision P8-8). The submitted resume is kept by its storage key (decision P8-5).
	 */
	@Transactional
	public CandidateApplicationResponse submit(Long candidateId, SubmitApplicationRequest request) {
		LocalDateTime now = now();
		Job job = jobRepository.findVisible(request.jobId(), JobStatus.PUBLISHED, now, CompanyStatus.VERIFIED)
				.orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "JOB_NOT_OPEN",
						"Tin tuyển dụng không tồn tại hoặc không còn nhận hồ sơ."));
		applicationRepository.findByJobIdAndCandidateId(job.getId(), candidateId).ifPresent(existing -> {
			throw alreadyApplied(existing.getStatus());
		});
		Resume resume = resumeRepository.findByIdAndCandidateIdAndDeletedAtIsNull(request.resumeId(), candidateId)
				.orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RESUME",
						"CV không tồn tại hoặc không thuộc về bạn."));

		Application application;
		try {
			application = applicationRepository.saveAndFlush(new Application(job.getId(), candidateId, resume.getId(),
					resume.getStorageKey(), trimToNull(request.coverLetter()), now));
		} catch (DataIntegrityViolationException ex) {
			// Two submissions for the same job at once: the UNIQUE key (job_id, candidate_id) refuses the second.
			throw alreadyApplied(ApplicationStatus.APPLIED);
		}
		historyRepository.save(new ApplicationStatusHistory(application.getId(), candidateId, null,
				ApplicationStatus.APPLIED, null, now));
		eventRepository.save(new CandidateJobEvent(candidateId, job.getId(), JobEventType.APPLY, now,
				Map.of("applicationId", application.getId())));
		eventPublisher.publishEvent(new ApplicationStatusChangedEvent(application.getId(), job.getId(), candidateId,
				null, ApplicationStatus.APPLIED, candidateId));
		return toResponse(application, job, findCompanyNames(Set.of(job.getCompanyId())), resume, now);
	}

	/** The caller's applications, newest first (UC-35). */
	@Transactional(readOnly = true)
	public PageResponse<CandidateApplicationResponse> list(Long candidateId, ApplicationStatus status, int page,
														   int size) {
		Collection<ApplicationStatus> statuses = status == null ? EnumSet.allOf(ApplicationStatus.class) : Set.of(status);
		Page<Application> result = applicationRepository.findByCandidateIdAndStatusIn(candidateId, statuses,
				PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
						Sort.by(Sort.Order.desc("appliedAt"), Sort.Order.desc("id"))));
		List<Application> applications = result.getContent();
		Map<Long, Job> jobs = jobRepository.findAllById(applications.stream().map(Application::getJobId)
						.collect(Collectors.toSet())).stream()
				.collect(Collectors.toMap(Job::getId, Function.identity()));
		Map<Long, String> companyNames = findCompanyNames(jobs.values().stream().map(Job::getCompanyId)
				.collect(Collectors.toSet()));
		Map<Long, Resume> resumes = findResumes(applications);
		LocalDateTime now = now();
		List<CandidateApplicationResponse> items = applications.stream()
				.map(application -> toResponse(application, jobs.get(application.getJobId()), companyNames,
						resumes.get(application.getResumeId()), now))
				.toList();
		return PageResponse.of(items, result);
	}

	/** Withdraws one of the caller's open applications (UC-35). HIRED, REJECTED and WITHDRAWN cannot be withdrawn. */
	@Transactional
	public CandidateApplicationResponse withdraw(Long candidateId, Long applicationId) {
		Application application = applicationRepository.findByIdForUpdate(applicationId)
				.filter(found -> found.getCandidateId().equals(candidateId))
				.orElseThrow(CandidateApplicationService::applicationNotFound);
		ApplicationStatus oldStatus = application.getStatus();
		if (!oldStatus.isOpen()) {
			throw new ApiException(HttpStatus.CONFLICT, "APPLICATION_NOT_WITHDRAWABLE", switch (oldStatus) {
				case WITHDRAWN -> "Đơn ứng tuyển đã được rút trước đó.";
				case HIRED -> "Đơn ứng tuyển đã được nhận nên không thể rút.";
				default -> "Đơn ứng tuyển đã bị từ chối nên không thể rút.";
			});
		}
		LocalDateTime now = now();
		application.setStatus(ApplicationStatus.WITHDRAWN);
		application.setUpdatedAt(now);
		historyRepository.save(new ApplicationStatusHistory(application.getId(), candidateId, oldStatus,
				ApplicationStatus.WITHDRAWN, null, now));
		eventPublisher.publishEvent(new ApplicationStatusChangedEvent(application.getId(), application.getJobId(),
				candidateId, oldStatus, ApplicationStatus.WITHDRAWN, candidateId));

		Job job = jobRepository.findById(application.getJobId())
				.orElseThrow(() -> new IllegalStateException("Job " + application.getJobId() + " does not exist"));
		return toResponse(application, job, findCompanyNames(Set.of(job.getCompanyId())),
				findResumes(List.of(application)).get(application.getResumeId()), now);
	}

	/** Status changes of one of the caller's applications, oldest first (UC-38). */
	@Transactional(readOnly = true)
	public List<ApplicationHistoryResponse> history(Long candidateId, Long applicationId) {
		Application application = applicationRepository.findByIdAndCandidateId(applicationId, candidateId)
				.orElseThrow(CandidateApplicationService::applicationNotFound);
		return historyRepository.findByApplicationIdOrderByChangedAtAscIdAsc(application.getId()).stream()
				.map(entry -> new ApplicationHistoryResponse(entry.getOldStatus(), entry.getNewStatus(),
						entry.getNote(), entry.getChangedAt()))
				.toList();
	}

	private CandidateApplicationResponse toResponse(Application application, Job job, Map<Long, String> companyNames,
													Resume resume, LocalDateTime now) {
		ApplicationJobRef jobRef = new ApplicationJobRef(job.getId(), job.getSlug(), job.getTitle(),
				job.effectiveStatus(now), job.getCompanyId(), companyNames.get(job.getCompanyId()));
		ApplicationResumeRef resumeRef = resume == null ? null
				: new ApplicationResumeRef(resume.getId(), resume.getOriginalFilename());
		return new CandidateApplicationResponse(application.getId(), application.getStatus(),
				application.getCoverLetter(), application.getAppliedAt(), application.getUpdatedAt(), jobRef,
				resumeRef);
	}

	private Map<Long, String> findCompanyNames(Collection<Long> companyIds) {
		return companyRepository.findAllById(companyIds).stream()
				.collect(Collectors.toMap(Company::getId, Company::getName));
	}

	/** Resumes of the applications, soft deleted ones included: the submitted file stays available. */
	private Map<Long, Resume> findResumes(List<Application> applications) {
		Set<Long> ids = applications.stream().map(Application::getResumeId).filter(id -> id != null)
				.collect(Collectors.toSet());
		return ids.isEmpty() ? Map.of() : resumeRepository.findAllById(ids).stream()
				.collect(Collectors.toMap(Resume::getId, Function.identity()));
	}

	private static ApiException alreadyApplied(ApplicationStatus status) {
		if (status == ApplicationStatus.WITHDRAWN) {
			return new ApiException(HttpStatus.CONFLICT, "APPLICATION_WITHDRAWN",
					"Bạn đã rút đơn ứng tuyển cho tin này nên không thể nộp lại.");
		}
		return new ApiException(HttpStatus.CONFLICT, "APPLICATION_ALREADY_EXISTS",
				"Bạn đã nộp đơn cho tin tuyển dụng này.");
	}

	static ApiException applicationNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "APPLICATION_NOT_FOUND", "Không tìm thấy đơn ứng tuyển.");
	}

	private static String trimToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}
}
