package com.example.recruitment.service;

import com.example.recruitment.common.SkillNormalizer;
import com.example.recruitment.dto.skill.SkillAliasRequest;
import com.example.recruitment.dto.skill.SkillRequest;
import com.example.recruitment.dto.skill.SkillResponse;
import com.example.recruitment.entity.Skill;
import com.example.recruitment.entity.SkillAlias;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.SkillAliasRepository;
import com.example.recruitment.repository.SkillRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Skill dictionary management (UC-08). Skill names and aliases are stored in normalized form, and a
 * normalized text belongs to exactly one skill: it cannot be a skill name and an alias at the same time,
 * nor an alias of two skills.
 */
@Service
@RequiredArgsConstructor
public class SkillService {

	static final int DEFAULT_SEARCH_LIMIT = 20;
	static final int MAX_SEARCH_LIMIT = 50;

	private final SkillRepository skillRepository;
	private final SkillAliasRepository aliasRepository;

	/**
	 * Searches skills by name or alias. Skills whose name starts with the query come first.
	 *
	 * @param query search text; blank returns the first skills by name
	 * @param limit maximum number of results, 20 by default and at most 50
	 */
	@Transactional(readOnly = true)
	public List<SkillResponse> search(String query, Integer limit) {
		String text = escapeLike(SkillNormalizer.normalize(query == null ? "" : query));
		int size = limit == null ? DEFAULT_SEARCH_LIMIT : Math.min(Math.max(limit, 1), MAX_SEARCH_LIMIT);
		List<Skill> skills = skillRepository.search("%" + text + "%", text + "%", PageRequest.of(0, size));
		return toResponses(skills);
	}

	@Transactional
	public SkillResponse create(SkillRequest request) {
		String name = request.name().trim();
		String normalized = SkillNormalizer.normalize(name);
		ensureNameAvailable(normalized, null);
		Skill skill = skillRepository.save(new Skill(name, normalized, normalizeCategory(request.category())));
		return toResponse(skill);
	}

	/** Replaces the name and category. Aliases are kept. */
	@Transactional
	public SkillResponse update(Long id, SkillRequest request) {
		Skill skill = findSkill(id);
		String name = request.name().trim();
		String normalized = SkillNormalizer.normalize(name);
		ensureNameAvailable(normalized, id);
		skill.setName(name);
		skill.setNormalizedName(normalized);
		skill.setCategory(normalizeCategory(request.category()));
		return toResponse(skill);
	}

	/**
	 * Refuses to delete a skill that job postings or CVs still use. Otherwise the database would silently
	 * remove the skill from them through ON DELETE CASCADE. Aliases are removed by the database.
	 */
	@Transactional
	public void delete(Long id) {
		Skill skill = findSkill(id);
		if (skillRepository.countJobUsages(id) > 0 || skillRepository.countResumeUsages(id) > 0) {
			throw new ApiException(HttpStatus.CONFLICT, "SKILL_IN_USE",
					"Kỹ năng đang được dùng trong tin tuyển dụng hoặc CV nên không thể xóa");
		}
		skillRepository.delete(skill);
	}

	@Transactional
	public SkillResponse addAlias(Long skillId, SkillAliasRequest request) {
		Skill skill = findSkill(skillId);
		String alias = SkillNormalizer.normalize(request.alias());
		if (skillRepository.existsByNormalizedName(alias) || aliasRepository.existsByAlias(alias)) {
			throw new ApiException(HttpStatus.CONFLICT, "ALIAS_ALREADY_EXISTS",
					"Bí danh đã tồn tại hoặc trùng với tên một kỹ năng");
		}
		aliasRepository.save(new SkillAlias(skillId, alias));
		return toResponse(skill);
	}

	@Transactional
	public void deleteAlias(Long skillId, Long aliasId) {
		findSkill(skillId);
		SkillAlias alias = aliasRepository.findByIdAndSkillId(aliasId, skillId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ALIAS_NOT_FOUND",
						"Không tìm thấy bí danh của kỹ năng này"));
		aliasRepository.delete(alias);
	}

	/**
	 * Rejects a normalized name that is already a skill name or an alias of any skill.
	 *
	 * @param selfId id of the skill being updated, or {@code null} when creating
	 */
	private void ensureNameAvailable(String normalized, Long selfId) {
		boolean nameTaken = selfId == null
				? skillRepository.existsByNormalizedName(normalized)
				: skillRepository.existsByNormalizedNameAndIdNot(normalized, selfId);
		if (nameTaken) {
			throw new ApiException(HttpStatus.CONFLICT, "SKILL_ALREADY_EXISTS", "Kỹ năng này đã tồn tại");
		}
		if (aliasRepository.existsByAlias(normalized)) {
			throw new ApiException(HttpStatus.CONFLICT, "SKILL_ALREADY_EXISTS",
					"Tên này đang là bí danh của một kỹ năng");
		}
	}

	private static String normalizeCategory(String category) {
		if (category == null || category.isBlank()) {
			return null;
		}
		return category.trim();
	}

	/**
	 * Escapes LIKE wildcards so that user input is matched literally. "!" is the escape character.
	 */
	static String escapeLike(String value) {
		return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
	}

	private SkillResponse toResponse(Skill skill) {
		return toResponses(List.of(skill)).get(0);
	}

	/** Loads the aliases of all skills in one query, so a search does not issue one query per skill. */
	private List<SkillResponse> toResponses(List<Skill> skills) {
		if (skills.isEmpty()) {
			return List.of();
		}
		List<Long> ids = skills.stream().map(Skill::getId).toList();
		Map<Long, List<SkillAlias>> aliasesBySkill = aliasRepository.findBySkillIdInOrderByIdAsc(ids).stream()
				.collect(Collectors.groupingBy(SkillAlias::getSkillId));
		return skills.stream()
				.map(skill -> SkillResponse.from(skill, aliasesBySkill.getOrDefault(skill.getId(), List.of())))
				.toList();
	}

	private Skill findSkill(Long id) {
		return skillRepository.findById(id)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SKILL_NOT_FOUND",
						"Không tìm thấy kỹ năng"));
	}
}
