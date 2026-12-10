package com.example.recruitment.service;

import com.example.recruitment.dto.job.JobSearchRequest;
import com.example.recruitment.dto.jobalert.CreateJobAlertRequest;
import com.example.recruitment.dto.jobalert.JobAlertResponse;
import com.example.recruitment.dto.jobalert.UpdateJobAlertRequest;
import com.example.recruitment.entity.JobAlert;
import com.example.recruitment.entity.JobAlertFilters;
import com.example.recruitment.entity.enums.JobAlertFrequency;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.JobAlertRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/** Job alerts of a candidate (UC-41): create, list, change and delete. */
@Service
public class JobAlertService {

	static final int MAX_ALERTS_PER_CANDIDATE = 10;
	static final int MAX_NAME_LENGTH = 120;

	private final JobAlertRepository alertRepository;
	private final PublicJobService publicJobService;
	private final Clock clock;

	@Autowired
	public JobAlertService(JobAlertRepository alertRepository, PublicJobService publicJobService) {
		this(alertRepository, publicJobService, Clock.system(RecruiterJobService.ZONE));
	}

	/** For tests: a fixed clock. */
	JobAlertService(JobAlertRepository alertRepository, PublicJobService publicJobService, Clock clock) {
		this.alertRepository = alertRepository;
		this.publicJobService = publicJobService;
		this.clock = clock;
	}

	/** The UC-27 search that a set of alert filters stands for, so the same checks and matching apply to both. */
	static JobSearchRequest searchRequest(JobAlertFilters filters) {
		return new JobSearchRequest(filters.keyword(), filters.skillIds(), filters.location(),
				filters.employmentType(), filters.workplaceType(), filters.experienceLevel(), filters.salaryMin(),
				filters.salaryCurrency(), filters.categoryId(), 0, 1);
	}

	@Transactional
	public JobAlertResponse create(Long candidateId, CreateJobAlertRequest request) {
		if (alertRepository.countByCandidateId(candidateId) >= MAX_ALERTS_PER_CANDIDATE) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "JOB_ALERT_LIMIT_REACHED",
					"Mỗi ứng viên tối đa " + MAX_ALERTS_PER_CANDIDATE + " job alert.");
		}
		String name = checkName(request.name());
		checkFilters(request.filters());
		JobAlertFrequency frequency = request.frequency() == null ? JobAlertFrequency.DAILY : request.frequency();
		return JobAlertResponse.from(alertRepository.save(
				new JobAlert(candidateId, name, request.filters(), frequency, now())));
	}

	@Transactional(readOnly = true)
	public List<JobAlertResponse> list(Long candidateId) {
		return alertRepository.findByCandidateIdOrderByCreatedAtDescIdDesc(candidateId).stream()
				.map(JobAlertResponse::from)
				.toList();
	}

	/** Changes only the fields that are in the body. Changing the filters or switching the alert on restarts the clock (P9-14). */
	@Transactional
	public JobAlertResponse update(Long candidateId, Long alertId, UpdateJobAlertRequest request) {
		JobAlert alert = findOwned(candidateId, alertId);
		LocalDateTime now = now();
		if (request.name() != null) {
			alert.setName(checkName(request.name()));
		}
		if (request.filters() != null) {
			checkFilters(request.filters());
			alert.setFilters(request.filters());
			alert.setLastCheckedAt(now);
		}
		if (request.frequency() != null) {
			alert.setFrequency(request.frequency());
		}
		if (request.enabled() != null) {
			if (request.enabled() && !alert.isEnabled()) {
				alert.setLastCheckedAt(now);
			}
			alert.setEnabled(request.enabled());
		}
		alert.setUpdatedAt(now);
		return JobAlertResponse.from(alert);
	}

	@Transactional
	public void delete(Long candidateId, Long alertId) {
		alertRepository.delete(findOwned(candidateId, alertId));
	}

	/** An alert of another candidate is reported as not found. */
	private JobAlert findOwned(Long candidateId, Long alertId) {
		return alertRepository.findByIdAndCandidateId(alertId, candidateId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "JOB_ALERT_NOT_FOUND",
						"Không tìm thấy job alert."));
	}

	private String checkName(String name) {
		if (name == null || name.isBlank() || name.trim().length() > MAX_NAME_LENGTH) {
			throw invalid("Tên alert từ 1 đến " + MAX_NAME_LENGTH + " ký tự");
		}
		return name.trim();
	}

	/** At least one filter must narrow the search, and the filters must pass the same checks as UC-27 (P9-11). */
	private void checkFilters(JobAlertFilters filters) {
		if (filters == null || !filters.hasCondition()) {
			throw invalid("Bộ lọc phải có ít nhất một điều kiện");
		}
		publicJobService.toFilter(searchRequest(filters));
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}

	private static ApiException invalid(String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
	}
}
