package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.interaction.SavedJobResponse;
import com.example.recruitment.dto.job.PublicJobSummaryResponse;
import com.example.recruitment.entity.CandidateJobEvent;
import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.SavedJob;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JobEventType;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CandidateJobEventRepository;
import com.example.recruitment.repository.JobRepository;
import com.example.recruitment.repository.SavedJobRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Jobs a candidate saved for later (UC-39), and the {@code SAVE} event written when a job is saved (UC-40).
 *
 * <p>Only a job anyone may see can be saved (decision P9-1). A saved job that stops being public stays in the list,
 * marked unavailable (decision P9-2), and can still be removed.</p>
 */
@Service
public class SavedJobService {

	static final int DEFAULT_PAGE_SIZE = 20;
	static final int MAX_PAGE_SIZE = 50;

	private final SavedJobRepository savedJobRepository;
	private final JobRepository jobRepository;
	private final CandidateJobEventRepository eventRepository;
	private final PublicJobService publicJobService;
	private final Clock clock;

	@Autowired
	public SavedJobService(SavedJobRepository savedJobRepository, JobRepository jobRepository,
						   CandidateJobEventRepository eventRepository, PublicJobService publicJobService) {
		this(savedJobRepository, jobRepository, eventRepository, publicJobService,
				Clock.system(RecruiterJobService.ZONE));
	}

	/** For tests: a fixed clock. */
	SavedJobService(SavedJobRepository savedJobRepository, JobRepository jobRepository,
					CandidateJobEventRepository eventRepository, PublicJobService publicJobService, Clock clock) {
		this.savedJobRepository = savedJobRepository;
		this.jobRepository = jobRepository;
		this.eventRepository = eventRepository;
		this.publicJobService = publicJobService;
		this.clock = clock;
	}

	/** Saves a job anyone may see (UC-39). The {@code SAVE} event is written in the same transaction (UC-40). */
	@Transactional
	public SavedJobResponse save(Long candidateId, Long jobId) {
		LocalDateTime now = now();
		Job job = jobRepository.findVisible(jobId, JobStatus.PUBLISHED, now, CompanyStatus.VERIFIED)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "JOB_NOT_FOUND",
						"Không tìm thấy tin tuyển dụng hoặc tin đã ngừng đăng."));
		if (savedJobRepository.existsByCandidateIdAndJobId(candidateId, jobId)) {
			throw alreadySaved();
		}
		try {
			savedJobRepository.saveAndFlush(new SavedJob(candidateId, jobId, now));
		} catch (DataIntegrityViolationException ex) {
			// Two saves of the same job at once: the primary key refuses the second.
			throw alreadySaved();
		}
		eventRepository.save(new CandidateJobEvent(candidateId, jobId, JobEventType.SAVE, now));
		PublicJobSummaryResponse summary = publicJobService.toSummaries(List.of(job)).get(0);
		return new SavedJobResponse(now, true, summary);
	}

	/** Removes a saved job (UC-39). A job that is not saved answers 404. Works whether or not the job is still public. */
	@Transactional
	public void unsave(Long candidateId, Long jobId) {
		if (savedJobRepository.deleteByCandidateIdAndJobId(candidateId, jobId) == 0) {
			throw new ApiException(HttpStatus.NOT_FOUND, "SAVED_JOB_NOT_FOUND", "Tin tuyển dụng này chưa được lưu.");
		}
	}

	/** The caller's saved jobs, most recently saved first (UC-39). */
	@Transactional(readOnly = true)
	public PageResponse<SavedJobResponse> list(Long candidateId, int page, int size) {
		Page<SavedJob> result = savedJobRepository.findByCandidateId(candidateId,
				PageRequest.of(Math.max(page, 0), size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE),
						Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("jobId"))));
		List<SavedJob> entries = result.getContent();
		if (entries.isEmpty()) {
			return PageResponse.of(List.of(), result);
		}
		Set<Long> jobIds = entries.stream().map(SavedJob::getJobId).collect(Collectors.toSet());
		Map<Long, Job> jobs = jobRepository.findAllById(jobIds).stream()
				.collect(Collectors.toMap(Job::getId, Function.identity()));
		Set<Long> visible = Set.copyOf(jobRepository.findVisibleIds(jobIds, JobStatus.PUBLISHED, now(),
				CompanyStatus.VERIFIED));
		Map<Long, PublicJobSummaryResponse> summaries = publicJobService.toSummaries(entries.stream()
						.map(entry -> jobs.get(entry.getJobId()))
						.filter(Objects::nonNull)
						.toList()).stream()
				.collect(Collectors.toMap(PublicJobSummaryResponse::id, Function.identity()));
		List<SavedJobResponse> items = entries.stream()
				.filter(entry -> summaries.containsKey(entry.getJobId()))
				.map(entry -> new SavedJobResponse(entry.getCreatedAt(), visible.contains(entry.getJobId()),
						summaries.get(entry.getJobId())))
				.toList();
		return PageResponse.of(items, result);
	}

	private static ApiException alreadySaved() {
		return new ApiException(HttpStatus.CONFLICT, "JOB_ALREADY_SAVED", "Bạn đã lưu tin tuyển dụng này.");
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}
}
