package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.config.AppProperties;
import com.example.recruitment.dto.resume.ResumeFileResponse;
import com.example.recruitment.dto.resume.ResumeResponse;
import com.example.recruitment.dto.resume.ResumeUploadResponse;
import com.example.recruitment.entity.AiProcessingJob;
import com.example.recruitment.entity.Resume;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.AiJobStatus;
import com.example.recruitment.entity.enums.AiTaskType;
import com.example.recruitment.entity.enums.UserRole;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.AiProcessingJobRepository;
import com.example.recruitment.repository.ResumeRepository;
import com.example.recruitment.repository.SystemSettingRepository;
import com.example.recruitment.repository.UserRepository;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.unit.DataSize;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResumeServiceTest {

	private static final Long CANDIDATE_ID = 21L;
	private static final Instant NOW = Instant.parse("2026-12-01T03:00:00Z");
	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	private static final byte[] PDF = "%PDF-1.7\nresume".getBytes(StandardCharsets.US_ASCII);

	@Mock
	private ResumeRepository resumeRepository;

	@Mock
	private UserRepository userRepository;

	@Mock
	private AiProcessingJobRepository jobRepository;

	@Mock
	private CloudinaryStorageService storageService;

	@Mock
	private TransactionTemplate transactionTemplate;

	private ResumeService resumeService;

	@BeforeEach
	void setUp() {
		AppProperties.Resume settings = new AppProperties.Resume(Duration.ofMinutes(5));
		// No rows in system_settings, so the defaults apply: 5 MB per file and 10 active CVs.
		SystemSettingService systemSettings = new SystemSettingService(
				org.mockito.Mockito.mock(SystemSettingRepository.class), org.mockito.Mockito.mock(AuditLogService.class));
		resumeService = new ResumeService(resumeRepository, userRepository, jobRepository, storageService,
				transactionTemplate, settings, systemSettings, Clock.fixed(NOW, ZONE));
	}

	private void givenTransactionRuns() {
		when(transactionTemplate.execute(any())).thenAnswer(invocation ->
				invocation.<TransactionCallback<?>>getArgument(0).doInTransaction(null));
	}

	private void givenCandidateLocked() {
		User user = new User("candidate1@example.com", "hash", UserRole.CANDIDATE);
		user.setId(CANDIDATE_ID);
		when(userRepository.findByIdForUpdate(CANDIDATE_ID)).thenReturn(Optional.of(user));
	}

	private void givenActiveCount(long count) {
		when(resumeRepository.countByCandidateIdAndDeletedAtIsNull(CANDIDATE_ID)).thenReturn(count);
	}

	private void givenSaveAssignsId(long id) {
		when(resumeRepository.saveAndFlush(any(Resume.class))).thenAnswer(invocation -> {
			Resume saved = invocation.getArgument(0);
			saved.setId(id);
			saved.setCreatedAt(LocalDateTime.now(Clock.fixed(NOW, ZONE)));
			return saved;
		});
	}

	private void givenSaveReturnsArgument() {
		when(resumeRepository.saveAndFlush(any(Resume.class))).thenAnswer(invocation -> invocation.getArgument(0));
	}

	private void givenNoDuplicate() {
		when(resumeRepository.findFirstByCandidateIdAndSha256AndDeletedAtIsNullOrderByCreatedAtDescIdDesc(
				eq(CANDIDATE_ID), anyString())).thenReturn(Optional.empty());
	}

	private void givenDefault(Resume resume) {
		when(resumeRepository.findByCandidateIdAndDefaultResumeTrueAndDeletedAtIsNull(CANDIDATE_ID))
				.thenReturn(Optional.ofNullable(resume));
	}

	private void givenActive(Resume resume) {
		when(resumeRepository.findByIdAndCandidateIdAndDeletedAtIsNull(resume.getId(), CANDIDATE_ID))
				.thenReturn(Optional.of(resume));
	}

	private static Resume resume(long id, boolean isDefault) {
		Resume resume = new Resume(CANDIDATE_ID, "cv-" + id + ".pdf", "resumes/21/key-" + id + ".pdf",
				ResumeFileType.PDF.contentType(), 100, "sha-" + id);
		resume.setId(id);
		resume.setDefaultResume(isDefault);
		resume.setCreatedAt(LocalDateTime.of(2026, 11, 1, 9, 0).plusDays(id));
		return resume;
	}

	private static MockMultipartFile file(String filename, byte[] content) {
		return new MockMultipartFile("file", filename, "application/octet-stream", content);
	}

	private static void assertApiError(ThrowingCallable call, HttpStatus status, String code) {
		assertThatThrownBy(call)
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> {
					assertThat(((ApiException) ex).getStatus()).isEqualTo(status);
					assertThat(((ApiException) ex).getCode()).isEqualTo(code);
				});
	}

	@Test
	void firstUploadBecomesDefault() {
		givenActiveCount(0);
		givenTransactionRuns();
		givenCandidateLocked();
		givenNoDuplicate();
		givenDefault(null);
		givenSaveAssignsId(5);

		ResumeUploadResponse response = resumeService.upload(CANDIDATE_ID, file("C:\\fakepath\\My CV.pdf", PDF));

		ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
		verify(storageService).upload(eq(PDF), key.capture());
		assertThat(key.getValue()).matches("resumes/21/[0-9a-f-]{36}\\.pdf");
		assertThat(response.duplicateOf()).isNull();
		ResumeResponse resume = response.resume();
		assertThat(resume.id()).isEqualTo(5L);
		assertThat(resume.isDefault()).isTrue();
		assertThat(resume.originalFilename()).isEqualTo("My CV.pdf");
		assertThat(resume.contentType()).isEqualTo("application/pdf");
		assertThat(resume.sizeBytes()).isEqualTo(PDF.length);
	}

	@Test
	void uploadQueuesParseJobAfterSavingTheResume() {
		givenActiveCount(0);
		givenTransactionRuns();
		givenCandidateLocked();
		givenNoDuplicate();
		givenDefault(null);
		givenSaveAssignsId(5);

		resumeService.upload(CANDIDATE_ID, file("cv.pdf", PDF));

		ArgumentCaptor<AiProcessingJob> job = ArgumentCaptor.forClass(AiProcessingJob.class);
		InOrder order = inOrder(resumeRepository, jobRepository);
		order.verify(resumeRepository).saveAndFlush(any(Resume.class));
		order.verify(jobRepository).save(job.capture());
		assertThat(job.getValue().getResumeId()).isEqualTo(5L);
		assertThat(job.getValue().getTaskType()).isEqualTo(AiTaskType.PARSE_RESUME);
		assertThat(job.getValue().getStatus()).isEqualTo(AiJobStatus.QUEUED);
		assertThat(job.getValue().getId()).matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
		assertThat(job.getValue().isNew()).isTrue();
	}

	@Test
	void duplicateUploadIsSavedAndReportsTheEarlierResume() {
		givenActiveCount(1);
		givenTransactionRuns();
		givenCandidateLocked();
		Resume existing = resume(3, true);
		when(resumeRepository.findFirstByCandidateIdAndSha256AndDeletedAtIsNullOrderByCreatedAtDescIdDesc(
				eq(CANDIDATE_ID), anyString())).thenReturn(Optional.of(existing));
		givenDefault(existing);
		givenSaveAssignsId(6);

		ResumeUploadResponse response = resumeService.upload(CANDIDATE_ID, file("cv.pdf", PDF));

		assertThat(response.duplicateOf()).isEqualTo(3L);
		assertThat(response.resume().id()).isEqualTo(6L);
		assertThat(response.resume().isDefault()).isFalse();
		verify(jobRepository).save(argThat((AiProcessingJob job) -> job.getResumeId() == 6L));
	}

	@Test
	void docxUploadUsesWordContentTypeAndExtension() throws IOException {
		byte[] docx = ResumeFileTypeTest.docx();
		givenActiveCount(0);
		givenTransactionRuns();
		givenCandidateLocked();
		givenNoDuplicate();
		givenDefault(null);
		givenSaveAssignsId(7);

		ResumeUploadResponse response = resumeService.upload(CANDIDATE_ID, file("cv.docx", docx));

		ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
		verify(storageService).upload(eq(docx), key.capture());
		assertThat(key.getValue()).endsWith(".docx");
		assertThat(response.resume().contentType()).isEqualTo(ResumeFileType.DOCX.contentType());
	}

	@Test
	void uploadRejectsUnsupportedContentEvenWithPdfName() {
		MockMultipartFile fake = file("cv.pdf", "just text".getBytes(StandardCharsets.UTF_8));

		assertApiError(() -> resumeService.upload(CANDIDATE_ID, fake), HttpStatus.BAD_REQUEST, "INVALID_RESUME_FILE");
		verifyNoInteractions(storageService, resumeRepository);
	}

	@Test
	void uploadRejectsEmptyFile() {
		assertApiError(() -> resumeService.upload(CANDIDATE_ID, file("cv.pdf", new byte[0])),
				HttpStatus.BAD_REQUEST, "INVALID_RESUME_FILE");
		verifyNoInteractions(storageService);
	}

	@Test
	void uploadRejectsFileOverSizeLimit() {
		byte[] large = new byte[(int) DataSize.ofMegabytes(5).toBytes() + 1];
		System.arraycopy(PDF, 0, large, 0, PDF.length);

		assertApiError(() -> resumeService.upload(CANDIDATE_ID, file("cv.pdf", large)),
				HttpStatus.BAD_REQUEST, "FILE_TOO_LARGE");
		verifyNoInteractions(storageService);
	}

	@Test
	void uploadAtLimitIsRejectedBeforeTheFileIsStored() {
		givenActiveCount(10);

		assertApiError(() -> resumeService.upload(CANDIDATE_ID, file("cv.pdf", PDF)),
				HttpStatus.CONFLICT, "RESUME_LIMIT_REACHED");
		verifyNoInteractions(storageService);
	}

	@Test
	void storedFileIsDeletedWhenSavingFails() {
		givenActiveCount(0);
		givenTransactionRuns();
		givenCandidateLocked();
		givenNoDuplicate();
		givenDefault(null);
		when(resumeRepository.saveAndFlush(any(Resume.class)))
				.thenThrow(new DataIntegrityViolationException("duplicate default"));

		assertThatThrownBy(() -> resumeService.upload(CANDIDATE_ID, file("cv.pdf", PDF)))
				.isInstanceOf(DataIntegrityViolationException.class);

		ArgumentCaptor<String> uploaded = ArgumentCaptor.forClass(String.class);
		verify(storageService).upload(eq(PDF), uploaded.capture());
		verify(storageService).deleteQuietly(uploaded.getValue());
		verifyNoInteractions(jobRepository);
	}

	@Test
	void cleanFilenameDropsPathAndKeepsExtensionWhenTruncating() {
		assertThat(ResumeService.cleanFilename("C:\\fakepath\\cv.pdf", ResumeFileType.PDF)).isEqualTo("cv.pdf");
		assertThat(ResumeService.cleanFilename("folder/cv.docx", ResumeFileType.DOCX)).isEqualTo("cv.docx");
		assertThat(ResumeService.cleanFilename(null, ResumeFileType.PDF)).isEqualTo("cv.pdf");
		assertThat(ResumeService.cleanFilename("  ", ResumeFileType.DOCX)).isEqualTo("cv.docx");

		String truncated = ResumeService.cleanFilename("a".repeat(300) + ".pdf", ResumeFileType.PDF);
		assertThat(truncated).hasSize(255).endsWith(".pdf");
	}

	@Test
	void listMineSortsDefaultFirstThenNewest() {
		Resume resume = resume(3, true);
		when(resumeRepository.findByCandidateIdAndDeletedAtIsNull(eq(CANDIDATE_ID), any(Pageable.class)))
				.thenAnswer(invocation -> new PageImpl<>(List.of(resume), invocation.getArgument(1), 1));

		PageResponse<ResumeResponse> page = resumeService.listMine(CANDIDATE_ID, 0, 500);

		ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
		verify(resumeRepository).findByCandidateIdAndDeletedAtIsNull(eq(CANDIDATE_ID), pageable.capture());
		assertThat(pageable.getValue().getPageSize()).isEqualTo(ResumeService.MAX_PAGE_SIZE);
		assertThat(pageable.getValue().getSort()).isEqualTo(
				Sort.by(Sort.Direction.DESC, "defaultResume", "createdAt", "id"));
		assertThat(page.items()).extracting(ResumeResponse::id).containsExactly(3L);
	}

	@Test
	void setDefaultClearsTheOldDefaultFirst() {
		givenCandidateLocked();
		Resume target = resume(7, false);
		Resume current = resume(3, true);
		givenActive(target);
		givenDefault(current);
		givenSaveReturnsArgument();

		ResumeResponse response = resumeService.setDefault(CANDIDATE_ID, 7L);

		InOrder order = inOrder(resumeRepository);
		order.verify(resumeRepository).saveAndFlush(current);
		order.verify(resumeRepository).saveAndFlush(target);
		assertThat(current.isDefaultResume()).isFalse();
		assertThat(target.isDefaultResume()).isTrue();
		assertThat(response.isDefault()).isTrue();
	}

	@Test
	void setDefaultOnTheDefaultResumeChangesNothing() {
		givenCandidateLocked();
		givenActive(resume(3, true));

		ResumeResponse response = resumeService.setDefault(CANDIDATE_ID, 3L);

		assertThat(response.isDefault()).isTrue();
		verify(resumeRepository, never()).saveAndFlush(any());
	}

	@Test
	void setDefaultOfMissingOrForeignResumeReturnsNotFound() {
		givenCandidateLocked();
		when(resumeRepository.findByIdAndCandidateIdAndDeletedAtIsNull(99L, CANDIDATE_ID)).thenReturn(Optional.empty());

		assertApiError(() -> resumeService.setDefault(CANDIDATE_ID, 99L), HttpStatus.NOT_FOUND, "RESUME_NOT_FOUND");
	}

	@Test
	void deletingTheDefaultResumePromotesTheNewestRemaining() {
		givenCandidateLocked();
		Resume deleted = resume(3, true);
		Resume newest = resume(7, false);
		givenActive(deleted);
		givenSaveReturnsArgument();
		when(resumeRepository.findFirstByCandidateIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(CANDIDATE_ID))
				.thenReturn(Optional.of(newest));

		resumeService.delete(CANDIDATE_ID, 3L);

		assertThat(deleted.getDeletedAt()).isEqualTo(LocalDateTime.ofInstant(NOW, ZONE));
		assertThat(deleted.isDefaultResume()).isFalse();
		assertThat(newest.isDefaultResume()).isTrue();
		InOrder order = inOrder(resumeRepository);
		order.verify(resumeRepository).saveAndFlush(deleted);
		order.verify(resumeRepository).saveAndFlush(newest);
		verifyNoInteractions(storageService);
	}

	@Test
	void deletingAnotherResumeKeepsTheDefault() {
		givenCandidateLocked();
		Resume deleted = resume(7, false);
		givenActive(deleted);
		givenSaveReturnsArgument();

		resumeService.delete(CANDIDATE_ID, 7L);

		assertThat(deleted.getDeletedAt()).isNotNull();
		verify(resumeRepository, never()).findFirstByCandidateIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(any());
	}

	@Test
	void fileLinkExpiresAfterTheConfiguredTtl() {
		Resume resume = resume(3, true);
		givenActive(resume);
		Instant expiresAt = NOW.plus(Duration.ofMinutes(5));
		when(storageService.createDownloadUrl(resume.getStorageKey(), expiresAt)).thenReturn("https://signed.example/cv");

		ResumeFileResponse response = resumeService.getFileLink(CANDIDATE_ID, 3L);

		assertThat(response.url()).isEqualTo("https://signed.example/cv");
		assertThat(response.expiresAt()).isEqualTo(expiresAt);
	}

	@Test
	void fileLinkOfDeletedResumeReturnsNotFound() {
		when(resumeRepository.findByIdAndCandidateIdAndDeletedAtIsNull(3L, CANDIDATE_ID)).thenReturn(Optional.empty());

		assertApiError(() -> resumeService.getFileLink(CANDIDATE_ID, 3L), HttpStatus.NOT_FOUND, "RESUME_NOT_FOUND");
		verifyNoInteractions(storageService);
	}
}
