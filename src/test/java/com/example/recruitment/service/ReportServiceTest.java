package com.example.recruitment.service;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

	private static final Long REPORTER_ID = 5L;
	private static final Long ADMIN_ID = 1L;
	private static final Long JOB_ID = 42L;
	private static final Long REPORT_ID = 9L;

	@Mock
	private ReportRepository reportRepository;

	@Mock
	private JobRepository jobRepository;

	@Mock
	private CompanyRepository companyRepository;

	@Mock
	private UserRepository userRepository;

	@Mock
	private AuditLogService auditLogService;

	@InjectMocks
	private ReportService reportService;

	@Test
	void reportingYourselfAsUserIsRejected() {
		CreateReportRequest request = new CreateReportRequest(ReportTargetType.USER, REPORTER_ID, "Spam", null);

		assertThatThrownBy(() -> reportService.create(REPORTER_ID, request))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
					assertThat(ex.getCode()).isEqualTo("CANNOT_REPORT_SELF");
				});
	}

	@Test
	void reportingMissingTargetGives404() {
		when(jobRepository.existsById(JOB_ID)).thenReturn(false);
		CreateReportRequest request = new CreateReportRequest(ReportTargetType.JOB, JOB_ID, "Lừa đảo", null);

		assertThatThrownBy(() -> reportService.create(REPORTER_ID, request))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(ex.getCode()).isEqualTo("REPORT_TARGET_NOT_FOUND");
				});
	}

	@Test
	void reportingTheSameTargetTwiceGives409() {
		when(jobRepository.existsById(JOB_ID)).thenReturn(true);
		when(reportRepository.existsByReporterIdAndTargetTypeAndTargetId(REPORTER_ID, ReportTargetType.JOB, JOB_ID))
				.thenReturn(true);
		CreateReportRequest request = new CreateReportRequest(ReportTargetType.JOB, JOB_ID, "Lừa đảo", null);

		assertThatThrownBy(() -> reportService.create(REPORTER_ID, request))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
					assertThat(ex.getCode()).isEqualTo("REPORT_ALREADY_SUBMITTED");
				});
	}

	@Test
	void createStoresAnOpenReportWithTrimmedText() {
		when(jobRepository.existsById(JOB_ID)).thenReturn(true);
		when(reportRepository.save(any(Report.class))).thenAnswer(invocation -> invocation.getArgument(0));
		CreateReportRequest request = new CreateReportRequest(ReportTargetType.JOB, JOB_ID, "  Lừa đảo  ", "  chi tiết  ");

		ReportResponse response = reportService.create(REPORTER_ID, request);

		assertThat(response.status()).isEqualTo(ReportStatus.OPEN);
		assertThat(response.reason()).isEqualTo("Lừa đảo");
		assertThat(response.details()).isEqualTo("chi tiết");
	}

	@Test
	void handlingWithAStatusOtherThanResolvedOrDismissedIsRejected() {
		UpdateReportStatusRequest request = new UpdateReportStatusRequest(ReportStatus.OPEN, null);

		assertThatThrownBy(() -> reportService.handle(ADMIN_ID, REPORT_ID, request))
				.isInstanceOfSatisfying(ApiException.class,
						ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void handlingAnAlreadyHandledReportIsRejected() {
		Report report = new Report(REPORTER_ID, ReportTargetType.JOB, JOB_ID, "Lừa đảo", null);
		report.resolve(ReportStatus.RESOLVED, ADMIN_ID, null, LocalDateTime.now());
		when(reportRepository.findById(REPORT_ID)).thenReturn(Optional.of(report));

		assertThatThrownBy(() -> reportService.handle(ADMIN_ID, REPORT_ID,
				new UpdateReportStatusRequest(ReportStatus.DISMISSED, null)))
				.isInstanceOfSatisfying(ApiException.class,
						ex -> assertThat(ex.getCode()).isEqualTo("REPORT_ALREADY_HANDLED"));
	}

	@Test
	void dismissingAReportStoresTheNoteAndWritesAnAuditEntry() {
		Report report = new Report(REPORTER_ID, ReportTargetType.JOB, JOB_ID, "Lừa đảo", null);
		when(reportRepository.findById(REPORT_ID)).thenReturn(Optional.of(report));

		ReportResponse response = reportService.handle(ADMIN_ID, REPORT_ID,
				new UpdateReportStatusRequest(ReportStatus.DISMISSED, "  Không vi phạm  "));

		assertThat(response.status()).isEqualTo(ReportStatus.DISMISSED);
		assertThat(response.adminNote()).isEqualTo("Không vi phạm");
		assertThat(response.reviewedBy()).isEqualTo(ADMIN_ID);
		verify(auditLogService).record(eq(ADMIN_ID), eq("REPORT_DISMISSED"), eq("REPORT"),
				eq(String.valueOf(REPORT_ID)), anyMap());
	}
}
