package com.example.recruitment.service;

import com.example.recruitment.dto.resume.ResumeAnalysisResponse;
import com.example.recruitment.dto.resume.ResumeSkillResponse;
import com.example.recruitment.dto.resume.UpdateResumeSkillsRequest;
import com.example.recruitment.dto.resume.UpdateResumeSkillsRequest.SkillItem;
import com.example.recruitment.entity.AiProcessingJob;
import com.example.recruitment.entity.ModelVersion;
import com.example.recruitment.entity.Resume;
import com.example.recruitment.entity.ResumeExtraction;
import com.example.recruitment.entity.ResumeSkill;
import com.example.recruitment.entity.Skill;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.AiJobStatus;
import com.example.recruitment.entity.enums.AiTaskType;
import com.example.recruitment.entity.enums.ResumeParseStatus;
import com.example.recruitment.entity.enums.UserRole;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.AiProcessingJobRepository;
import com.example.recruitment.repository.ResumeExtractionRepository;
import com.example.recruitment.repository.ResumeRepository;
import com.example.recruitment.repository.ResumeSkillRepository;
import com.example.recruitment.repository.SkillRepository;
import com.example.recruitment.repository.UserRepository;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResumeAnalysisServiceTest {

	private static final Long CANDIDATE_ID = 21L;
	private static final Long RESUME_ID = 13L;
	private static final LocalDateTime ANALYZED_AT = LocalDateTime.of(2026, 12, 7, 16, 59, 40);

	@Mock
	private ResumeRepository resumeRepository;

	@Mock
	private UserRepository userRepository;

	@Mock
	private ResumeExtractionRepository extractionRepository;

	@Mock
	private ResumeSkillRepository resumeSkillRepository;

	@Mock
	private SkillRepository skillRepository;

	@Mock
	private AiProcessingJobRepository jobRepository;

	@Captor
	private ArgumentCaptor<Iterable<ResumeSkill>> savedSkills;

	@InjectMocks
	private ResumeAnalysisService service;

	private void givenResume(ResumeParseStatus status) {
		Resume resume = new Resume(CANDIDATE_ID, "cv.pdf", "resumes/21/key.pdf", "application/pdf", 100, "sha");
		resume.setId(RESUME_ID);
		resume.setParseStatus(status);
		when(resumeRepository.findByIdAndCandidateIdAndDeletedAtIsNull(RESUME_ID, CANDIDATE_ID))
				.thenReturn(Optional.of(resume));
	}

	private void givenExtraction() {
		ResumeExtraction extraction = new ResumeExtraction(RESUME_ID, new ModelVersion(7L, "qwen3:8b", "prompt-v1"),
				Map.of("schemaVersion", 1), new BigDecimal("0.9000"), ANALYZED_AT);
		when(extractionRepository.findFirstByResumeIdOrderByCreatedAtDescIdDesc(RESUME_ID))
				.thenReturn(Optional.of(extraction));
	}

	private void givenCandidateLocked() {
		User user = new User("candidate1@example.com", "hash", UserRole.CANDIDATE);
		user.setId(CANDIDATE_ID);
		when(userRepository.findByIdForUpdate(CANDIDATE_ID)).thenReturn(Optional.of(user));
	}

	private void givenResumeSkills(ResumeSkill... rows) {
		when(resumeSkillRepository.findByResumeId(RESUME_ID)).thenReturn(List.of(rows));
	}

	private void givenSkills(Skill... skills) {
		when(skillRepository.findAllById(anyCollection())).thenReturn(List.of(skills));
	}

	private void givenQueuedEmbedding(boolean exists) {
		when(jobRepository.existsByResumeIdAndTaskTypeAndStatus(RESUME_ID, AiTaskType.EMBED_RESUME,
				AiJobStatus.QUEUED)).thenReturn(exists);
	}

	private static Skill skill(long id, String name, String category) {
		Skill skill = new Skill(name, name.toLowerCase(), category);
		skill.setId(id);
		return skill;
	}

	private static ResumeSkill resumeSkill(long skillId, String confidence) {
		return new ResumeSkill(RESUME_ID, skillId, confidence == null ? null : new BigDecimal(confidence));
	}

	private static UpdateResumeSkillsRequest request(Long... skillIds) {
		return new UpdateResumeSkillsRequest(Arrays.stream(skillIds).map(SkillItem::new).toList());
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
	void analysisReturnsTheNewestExtractionAndSortedSkills() {
		givenResume(ResumeParseStatus.DONE);
		givenResumeSkills(resumeSkill(1, "0.8000"), resumeSkill(2, null), resumeSkill(3, "0.9500"),
				resumeSkill(4, "0.8000"));
		givenSkills(skill(1, "MySQL", "Cơ sở dữ liệu"), skill(2, "Figma", null), skill(3, "Java", "Ngôn ngữ lập trình"),
				skill(4, "Docker", "DevOps"));
		givenExtraction();

		ResumeAnalysisResponse response = service.getAnalysis(CANDIDATE_ID, RESUME_ID);

		assertThat(response.resumeId()).isEqualTo(RESUME_ID);
		assertThat(response.parseStatus()).isEqualTo(ResumeParseStatus.DONE);
		assertThat(response.confidence()).isEqualTo(0.9);
		assertThat(response.analyzedAt()).isEqualTo(ANALYZED_AT);
		assertThat(response.model()).isEqualTo(new ResumeAnalysisResponse.AnalysisModel("qwen3:8b", "prompt-v1"));
		assertThat(response.extractedData()).containsEntry("schemaVersion", 1);
		// Highest confidence first, equal confidence by name, skills without confidence last.
		assertThat(response.skills()).extracting(ResumeSkillResponse::name)
				.containsExactly("Java", "Docker", "MySQL", "Figma");
		assertThat(response.skills().get(0))
				.isEqualTo(new ResumeSkillResponse(3L, "Java", "Ngôn ngữ lập trình", 0.95));
		assertThat(response.skills().get(3).confidence()).isNull();
	}

	@ParameterizedTest
	@EnumSource(value = ResumeParseStatus.class, names = {"PENDING", "PROCESSING"})
	void analysisOfResumeStillBeingAnalyzedIsConflict(ResumeParseStatus status) {
		givenResume(status);

		assertApiError(() -> service.getAnalysis(CANDIDATE_ID, RESUME_ID), HttpStatus.CONFLICT, "RESUME_NOT_ANALYZED");
		verifyNoInteractions(extractionRepository, resumeSkillRepository);
	}

	@Test
	void analysisOfFailedResumeIsConflict() {
		givenResume(ResumeParseStatus.FAILED);

		assertApiError(() -> service.getAnalysis(CANDIDATE_ID, RESUME_ID), HttpStatus.CONFLICT,
				"RESUME_ANALYSIS_FAILED");
	}

	@Test
	void analysisOfMissingOrForeignResumeIsNotFound() {
		when(resumeRepository.findByIdAndCandidateIdAndDeletedAtIsNull(RESUME_ID, CANDIDATE_ID))
				.thenReturn(Optional.empty());

		assertApiError(() -> service.getAnalysis(CANDIDATE_ID, RESUME_ID), HttpStatus.NOT_FOUND, "RESUME_NOT_FOUND");
	}

	@Test
	void updateSkillsReplacesTheListAndQueuesEmbedding() {
		givenCandidateLocked();
		givenResume(ResumeParseStatus.DONE);
		givenSkills(skill(1, "Java", "Ngôn ngữ lập trình"), skill(3, "Docker", "DevOps"));
		givenResumeSkills(resumeSkill(1, "0.9500"), resumeSkill(2, "0.6000"));
		givenQueuedEmbedding(false);
		givenExtraction();

		ResumeAnalysisResponse response = service.updateSkills(CANDIDATE_ID, RESUME_ID, request(1L, 3L, 3L));

		InOrder order = inOrder(userRepository, resumeRepository);
		order.verify(userRepository).findByIdForUpdate(CANDIDATE_ID);
		order.verify(resumeRepository).findByIdAndCandidateIdAndDeletedAtIsNull(RESUME_ID, CANDIDATE_ID);
		verify(resumeSkillRepository).removeSkills(RESUME_ID, List.of(2L));
		verify(resumeSkillRepository).saveAll(savedSkills.capture());
		assertThat(savedSkills.getValue()).singleElement().satisfies(added -> {
			assertThat(added.getSkillId()).isEqualTo(3L);
			assertThat(added.getConfidence()).isNull();
			assertThat(added.isNew()).isTrue();
		});
		ArgumentCaptor<AiProcessingJob> job = ArgumentCaptor.forClass(AiProcessingJob.class);
		verify(jobRepository).save(job.capture());
		assertThat(job.getValue().getResumeId()).isEqualTo(RESUME_ID);
		assertThat(job.getValue().getTaskType()).isEqualTo(AiTaskType.EMBED_RESUME);
		assertThat(job.getValue().getStatus()).isEqualTo(AiJobStatus.QUEUED);
		assertThat(response.skills()).extracting(ResumeSkillResponse::skillId, ResumeSkillResponse::confidence)
				.containsExactly(tuple(1L, 0.95),
						tuple(3L, null));
	}

	@Test
	void updateSkillsDoesNotQueueAnotherEmbeddingWhileOneIsWaiting() {
		givenCandidateLocked();
		givenResume(ResumeParseStatus.DONE);
		givenSkills(skill(1, "Java", null), skill(3, "Docker", null));
		givenResumeSkills(resumeSkill(1, "0.9500"));
		givenQueuedEmbedding(true);
		givenExtraction();

		service.updateSkills(CANDIDATE_ID, RESUME_ID, request(1L, 3L));

		verify(resumeSkillRepository).saveAll(any());
		verify(jobRepository, never()).save(any());
	}

	@Test
	void updateSkillsWithTheSameListChangesNothing() {
		givenCandidateLocked();
		givenResume(ResumeParseStatus.DONE);
		givenSkills(skill(1, "Java", null), skill(2, "Docker", null));
		givenResumeSkills(resumeSkill(1, "0.9500"), resumeSkill(2, "0.6000"));
		givenExtraction();

		ResumeAnalysisResponse response = service.updateSkills(CANDIDATE_ID, RESUME_ID, request(2L, 1L, 1L));

		verify(resumeSkillRepository, never()).removeSkills(any(), any());
		verify(resumeSkillRepository, never()).saveAll(any());
		verifyNoInteractions(jobRepository);
		assertThat(response.skills()).extracting(ResumeSkillResponse::skillId).containsExactly(1L, 2L);
	}

	@Test
	void updateSkillsWithEmptyListRemovesEverySkill() {
		givenCandidateLocked();
		givenResume(ResumeParseStatus.DONE);
		givenResumeSkills(resumeSkill(1, "0.9500"), resumeSkill(2, "0.6000"));
		givenQueuedEmbedding(false);
		givenExtraction();

		ResumeAnalysisResponse response = service.updateSkills(CANDIDATE_ID, RESUME_ID, request());

		verify(resumeSkillRepository).removeSkills(RESUME_ID, List.of(1L, 2L));
		verify(resumeSkillRepository, never()).saveAll(any());
		verify(jobRepository).save(any(AiProcessingJob.class));
		verifyNoInteractions(skillRepository);
		assertThat(response.skills()).isEmpty();
	}

	@Test
	void updateSkillsWithUnknownSkillIsBadRequestAndChangesNothing() {
		givenCandidateLocked();
		givenResume(ResumeParseStatus.DONE);
		givenSkills(skill(1, "Java", null));

		assertApiError(() -> service.updateSkills(CANDIDATE_ID, RESUME_ID, request(1L, 99L)),
				HttpStatus.BAD_REQUEST, "SKILL_NOT_FOUND");
		verifyNoInteractions(resumeSkillRepository, jobRepository);
	}

	@Test
	void updateSkillsOfResumeNotAnalyzedYetIsConflict() {
		givenCandidateLocked();
		givenResume(ResumeParseStatus.PROCESSING);

		assertApiError(() -> service.updateSkills(CANDIDATE_ID, RESUME_ID, request(1L)),
				HttpStatus.CONFLICT, "RESUME_NOT_ANALYZED");
		verifyNoInteractions(skillRepository, resumeSkillRepository, jobRepository);
	}
}
