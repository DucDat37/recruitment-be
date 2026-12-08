package com.example.recruitment.service;

import com.example.recruitment.dto.resume.ResumeAnalysisResponse;
import com.example.recruitment.dto.resume.ResumeAnalysisResponse.AnalysisModel;
import com.example.recruitment.dto.resume.ResumeSkillResponse;
import com.example.recruitment.dto.resume.UpdateResumeSkillsRequest;
import com.example.recruitment.entity.AiProcessingJob;
import com.example.recruitment.entity.ModelVersion;
import com.example.recruitment.entity.Resume;
import com.example.recruitment.entity.ResumeExtraction;
import com.example.recruitment.entity.ResumeSkill;
import com.example.recruitment.entity.Skill;
import com.example.recruitment.entity.enums.AiJobStatus;
import com.example.recruitment.entity.enums.AiTaskType;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.AiProcessingJobRepository;
import com.example.recruitment.repository.ResumeExtractionRepository;
import com.example.recruitment.repository.ResumeRepository;
import com.example.recruitment.repository.ResumeSkillRepository;
import com.example.recruitment.repository.SkillRepository;
import com.example.recruitment.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The AI analysis of a candidate's resume (UC-22): view what recruitment-ai found and edit the skill list. The
 * rules shared with the Python worker are in {@code docs/ai-service-contract.md}.
 *
 * <p>The result shown is the newest extraction of the resume, the one the worker also embeds. The official skill
 * list is {@code resume_skills}, which holds the candidate's edits; {@code extractedData.skills} keeps what the
 * analysis found. When the list changes, an {@code EMBED_RESUME} job is queued so the resume vector follows.</p>
 */
@Service
@RequiredArgsConstructor
public class ResumeAnalysisService {

	/** Highest confidence first, skills the candidate added (no confidence) last, then by name. */
	private static final Comparator<ResumeSkillResponse> SKILL_ORDER = Comparator
			.comparing(ResumeSkillResponse::confidence, Comparator.nullsLast(Comparator.reverseOrder()))
			.thenComparing(ResumeSkillResponse::name, String.CASE_INSENSITIVE_ORDER)
			.thenComparing(ResumeSkillResponse::skillId);

	private final ResumeRepository resumeRepository;
	private final UserRepository userRepository;
	private final ResumeExtractionRepository extractionRepository;
	private final ResumeSkillRepository resumeSkillRepository;
	private final SkillRepository skillRepository;
	private final AiProcessingJobRepository jobRepository;

	/** The analysis of one of the candidate's active resumes. */
	@Transactional(readOnly = true)
	public ResumeAnalysisResponse getAnalysis(Long candidateId, Long resumeId) {
		Resume resume = findAnalyzed(candidateId, resumeId);
		List<ResumeSkill> resumeSkills = resumeSkillRepository.findByResumeId(resumeId);
		Map<Long, Skill> skills = findSkills(resumeSkills.stream().map(ResumeSkill::getSkillId).toList());
		return toResponse(resume, resumeSkills, skills);
	}

	/**
	 * Replaces the skill list of an analysed resume. Kept skills keep their confidence, new ones get none, the rest
	 * are deleted. If the list changed and no {@code EMBED_RESUME} job of this resume is waiting, one is queued; a
	 * job that is already running may have read the old list, so it does not count.
	 */
	@Transactional
	public ResumeAnalysisResponse updateSkills(Long candidateId, Long resumeId, UpdateResumeSkillsRequest request) {
		lockCandidate(candidateId);
		Resume resume = findAnalyzed(candidateId, resumeId);
		Set<Long> requested = new LinkedHashSet<>();
		request.skills().forEach(item -> requested.add(item.skillId()));
		Map<Long, Skill> skills = findExistingSkills(requested);

		List<ResumeSkill> current = resumeSkillRepository.findByResumeId(resumeId);
		Set<Long> currentIds = current.stream().map(ResumeSkill::getSkillId).collect(Collectors.toSet());
		List<Long> removed = current.stream().map(ResumeSkill::getSkillId).filter(id -> !requested.contains(id))
				.toList();
		List<ResumeSkill> added = requested.stream().filter(id -> !currentIds.contains(id))
				.map(id -> new ResumeSkill(resumeId, id, null))
				.toList();
		if (removed.isEmpty() && added.isEmpty()) {
			return toResponse(resume, current, skills);
		}

		if (!removed.isEmpty()) {
			resumeSkillRepository.removeSkills(resumeId, removed);
		}
		if (!added.isEmpty()) {
			resumeSkillRepository.saveAll(added);
		}
		if (!jobRepository.existsByResumeIdAndTaskTypeAndStatus(resumeId, AiTaskType.EMBED_RESUME,
				AiJobStatus.QUEUED)) {
			jobRepository.save(AiProcessingJob.queued(resumeId, AiTaskType.EMBED_RESUME));
		}
		List<ResumeSkill> updated = Stream.concat(
				current.stream().filter(skill -> requested.contains(skill.getSkillId())),
				added.stream()).toList();
		return toResponse(resume, updated, skills);
	}

	/** One of the candidate's active resumes whose analysis is done; 409 while it is waiting or after it failed. */
	private Resume findAnalyzed(Long candidateId, Long resumeId) {
		Resume resume = resumeRepository.findByIdAndCandidateIdAndDeletedAtIsNull(resumeId, candidateId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RESUME_NOT_FOUND", "Không tìm thấy CV."));
		return switch (resume.getParseStatus()) {
			case DONE -> resume;
			case FAILED -> throw new ApiException(HttpStatus.CONFLICT, "RESUME_ANALYSIS_FAILED",
					"Không phân tích được CV này. Hãy kiểm tra CV là file có chữ (không phải ảnh chụp hay bản scan) "
							+ "rồi tải lên lại.");
			case PENDING, PROCESSING -> throw new ApiException(HttpStatus.CONFLICT, "RESUME_NOT_ANALYZED",
					"CV đang được phân tích, vui lòng thử lại sau.");
		};
	}

	/** The requested skills by id; 400 if one of them does not exist. */
	private Map<Long, Skill> findExistingSkills(Set<Long> ids) {
		Map<Long, Skill> skills = findSkills(ids);
		List<Long> missing = ids.stream().filter(id -> !skills.containsKey(id)).toList();
		if (!missing.isEmpty()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "SKILL_NOT_FOUND",
					"Không tìm thấy kỹ năng có mã " + missing.stream().map(String::valueOf)
							.collect(Collectors.joining(", ")) + ".");
		}
		return skills;
	}

	private Map<Long, Skill> findSkills(Collection<Long> ids) {
		if (ids.isEmpty()) {
			return Map.of();
		}
		return skillRepository.findAllById(ids).stream()
				.collect(Collectors.toMap(Skill::getId, Function.identity()));
	}

	private void lockCandidate(Long candidateId) {
		userRepository.findByIdForUpdate(candidateId)
				.orElseThrow(() -> new IllegalStateException("Authenticated user " + candidateId + " does not exist"));
	}

	private ResumeAnalysisResponse toResponse(Resume resume, List<ResumeSkill> resumeSkills, Map<Long, Skill> skills) {
		ResumeExtraction extraction = extractionRepository.findFirstByResumeIdOrderByCreatedAtDescIdDesc(resume.getId())
				.orElseThrow(() -> new IllegalStateException(
						"Resume " + resume.getId() + " is DONE but has no extraction"));
		List<ResumeSkillResponse> skillResponses = resumeSkills.stream()
				.filter(resumeSkill -> skills.containsKey(resumeSkill.getSkillId()))
				.map(resumeSkill -> {
					Skill skill = skills.get(resumeSkill.getSkillId());
					return new ResumeSkillResponse(resumeSkill.getSkillId(), skill.getName(), skill.getCategory(),
							toDouble(resumeSkill.getConfidence()));
				})
				.sorted(SKILL_ORDER)
				.toList();
		ModelVersion model = extraction.getModelVersion();
		return new ResumeAnalysisResponse(resume.getId(), resume.getParseStatus(),
				toDouble(extraction.getConfidence()), extraction.getCreatedAt(),
				new AnalysisModel(model.getModelName(), model.getVersion()), skillResponses,
				extraction.getExtractedData());
	}

	private static Double toDouble(BigDecimal value) {
		return value == null ? null : value.doubleValue();
	}
}
