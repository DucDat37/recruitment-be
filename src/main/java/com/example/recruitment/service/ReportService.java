package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.report.CreateReportRequest;
import com.example.recruitment.dto.report.ReportResponse;
import com.example.recruitment.dto.report.UpdateReportStatusRequest;
import com.example.recruitment.entity.Report;
import com.example.recruitment.entity.enums.ReportStatus;
import com.example.recruitment.entity.enums.ReportTargetType;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.JobRepository;
import com.example.recruitment.repository.ReportRepository;
import com.example.recruitment.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Reports of jobs, companies and users: submission (UC-44) and handling by administrators (UC-45).
 *
 * <p>Handling changes only the report and writes the audit log. It does not change the reported object, which
 * the admin does through the existing endpoints, and it sends no notification to the reporter.</p>
 */
@Service
@RequiredArgsConstructor
public class ReportService {

	/** Upper bound for the page size of the admin list. */
	static final int MAX_PAGE_SIZE = 100;

	private final ReportRepository reportRepository;
	private final JobRepository jobRepository;
	private final CompanyRepository companyRepository;
	private final UserRepository userRepository;
	private final AuditLogService auditLogService;

	/** Submits a report. A user may report a given object only once; the unique key in the database backs this up. */
	@Transactional
	public ReportResponse create(Long reporterId, CreateReportRequest request) {
		if (request.targetType() == ReportTargetType.USER && request.targetId().equals(reporterId)) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "CANNOT_REPORT_SELF",
					"Bạn không thể tự báo cáo chính mình");
		}
		if (!targetExists(request.targetType(), request.targetId())) {
			throw new ApiException(HttpStatus.NOT_FOUND, "REPORT_TARGET_NOT_FOUND",
					"Không tìm thấy đối tượng cần báo cáo");
		}
		if (reportRepository.existsByReporterIdAndTargetTypeAndTargetId(reporterId, request.targetType(),
				request.targetId())) {
			throw new ApiException(HttpStatus.CONFLICT, "REPORT_ALREADY_SUBMITTED",
					"Bạn đã báo cáo đối tượng này rồi");
		}
		Report report = reportRepository.save(new Report(reporterId, request.targetType(), request.targetId(),
				request.reason().trim(), trimToNull(request.details())));
		return ReportResponse.from(report);
	}

	/** Admin list, newest first. A null status lists every report. */
	@Transactional(readOnly = true)
	public PageResponse<ReportResponse> search(ReportStatus status, int page, int size) {
		Pageable pageable = PageRequest.of(Math.max(page, 0), clampSize(size),
				Sort.by(Sort.Direction.DESC, "createdAt", "id"));
		Page<Report> result = reportRepository.search(status, pageable);
		return PageResponse.of(result.getContent().stream().map(ReportResponse::from).toList(), result);
	}

	/**
	 * Marks a report RESOLVED or DISMISSED, stores the optional note and writes the audit log in the same
	 * transaction. A report that is already handled cannot be handled again.
	 */
	@Transactional
	public ReportResponse handle(Long adminId, Long reportId, UpdateReportStatusRequest request) {
		ReportStatus target = request.status();
		if (target != ReportStatus.RESOLVED && target != ReportStatus.DISMISSED) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
					"Chỉ có thể chuyển báo cáo sang RESOLVED hoặc DISMISSED");
		}
		Report report = reportRepository.findById(reportId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "REPORT_NOT_FOUND",
						"Không tìm thấy báo cáo"));
		ReportStatus from = report.getStatus();
		if (from == ReportStatus.RESOLVED || from == ReportStatus.DISMISSED) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "REPORT_ALREADY_HANDLED", "Báo cáo này đã được xử lý");
		}

		String note = trimToNull(request.note());
		report.resolve(target, adminId, note, LocalDateTime.now());
		auditLogService.record(adminId, target == ReportStatus.RESOLVED ? "REPORT_RESOLVED" : "REPORT_DISMISSED",
				"REPORT", String.valueOf(reportId), statusDetails(from, target, note));
		return ReportResponse.from(report);
	}

	private boolean targetExists(ReportTargetType type, Long targetId) {
		return switch (type) {
			case JOB -> jobRepository.existsById(targetId);
			case COMPANY -> companyRepository.existsById(targetId);
			case USER -> userRepository.existsById(targetId);
		};
	}

	private static Map<String, Object> statusDetails(ReportStatus from, ReportStatus to, String note) {
		Map<String, Object> details = new LinkedHashMap<>();
		details.put("from", from.name());
		details.put("to", to.name());
		details.put("note", note);
		return details;
	}

	private static int clampSize(int size) {
		return Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
	}

	private static String trimToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
