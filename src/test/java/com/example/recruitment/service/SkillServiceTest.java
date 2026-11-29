package com.example.recruitment.service;

import com.example.recruitment.dto.skill.SkillAliasRequest;
import com.example.recruitment.dto.skill.SkillAliasResponse;
import com.example.recruitment.dto.skill.SkillRequest;
import com.example.recruitment.dto.skill.SkillResponse;
import com.example.recruitment.entity.Skill;
import com.example.recruitment.entity.SkillAlias;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.SkillAliasRepository;
import com.example.recruitment.repository.SkillRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SkillServiceTest {

	@Mock
	private SkillRepository skillRepository;

	@Mock
	private SkillAliasRepository aliasRepository;

	@InjectMocks
	private SkillService skillService;

	private static Skill skill(Long id, String name, String normalizedName, String category) {
		Skill skill = new Skill(name, normalizedName, category);
		skill.setId(id);
		return skill;
	}

	private static String errorCode(Throwable ex) {
		return ((ApiException) ex).getCode();
	}

	private int searchPageSize(Integer limit) {
		skillService.search("java", limit);
		ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
		verify(skillRepository).search(anyString(), anyString(), captor.capture());
		return captor.getValue().getPageSize();
	}

	@Test
	void createNormalizesNameAndTrimsCategory() {
		when(skillRepository.save(any(Skill.class))).thenAnswer(invocation -> {
			Skill saved = invocation.getArgument(0);
			saved.setId(7L);
			return saved;
		});

		SkillResponse response = skillService.create(new SkillRequest("  C++ ", " Ngôn ngữ lập trình "));

		assertThat(response.id()).isEqualTo(7L);
		assertThat(response.name()).isEqualTo("C++");
		assertThat(response.category()).isEqualTo("Ngôn ngữ lập trình");
		assertThat(response.aliases()).isEmpty();
	}

	@Test
	void createRejectsNameThatDiffersOnlyInCase() {
		when(skillRepository.existsByNormalizedName("java")).thenReturn(true);

		assertThatThrownBy(() -> skillService.create(new SkillRequest("Java", null)))
				.satisfies(ex -> assertThat(errorCode(ex)).isEqualTo("SKILL_ALREADY_EXISTS"));
		verify(skillRepository, never()).save(any(Skill.class));
	}

	@Test
	void createRejectsNameThatIsAlreadyAnAlias() {
		when(aliasRepository.existsByAlias("js")).thenReturn(true);

		assertThatThrownBy(() -> skillService.create(new SkillRequest("JS", null)))
				.satisfies(ex -> assertThat(errorCode(ex)).isEqualTo("SKILL_ALREADY_EXISTS"));
		verify(skillRepository, never()).save(any(Skill.class));
	}

	@Test
	void updateRejectsNameOfAnotherSkill() {
		when(skillRepository.findById(1L)).thenReturn(Optional.of(skill(1L, "Node.js", "node.js", null)));
		when(skillRepository.existsByNormalizedNameAndIdNot("python", 1L)).thenReturn(true);

		assertThatThrownBy(() -> skillService.update(1L, new SkillRequest("Python", null)))
				.satisfies(ex -> assertThat(errorCode(ex)).isEqualTo("SKILL_ALREADY_EXISTS"));
	}

	@Test
	void updateChangesNameAndKeepsAliases() {
		Skill existing = skill(1L, "Javascript", "javascript", "Ngôn ngữ lập trình");
		when(skillRepository.findById(1L)).thenReturn(Optional.of(existing));
		when(aliasRepository.findBySkillIdInOrderByIdAsc(List.of(1L)))
				.thenReturn(List.of(new SkillAlias(1L, "js")));

		SkillResponse response = skillService.update(1L, new SkillRequest("JavaScript", null));

		assertThat(existing.getNormalizedName()).isEqualTo("javascript");
		assertThat(existing.getCategory()).isNull();
		assertThat(response.name()).isEqualTo("JavaScript");
		assertThat(response.aliases()).extracting(SkillAliasResponse::alias).containsExactly("js");
	}

	@Test
	void deleteRefusesSkillUsedByJobs() {
		when(skillRepository.findById(1L)).thenReturn(Optional.of(skill(1L, "Java", "java", null)));
		when(skillRepository.countJobUsages(1L)).thenReturn(2L);

		assertThatThrownBy(() -> skillService.delete(1L))
				.satisfies(ex -> assertThat(errorCode(ex)).isEqualTo("SKILL_IN_USE"));
		verify(skillRepository, never()).delete(any(Skill.class));
	}

	@Test
	void deleteRefusesSkillUsedByResumes() {
		when(skillRepository.findById(1L)).thenReturn(Optional.of(skill(1L, "Java", "java", null)));
		when(skillRepository.countResumeUsages(1L)).thenReturn(1L);

		assertThatThrownBy(() -> skillService.delete(1L))
				.satisfies(ex -> assertThat(errorCode(ex)).isEqualTo("SKILL_IN_USE"));
		verify(skillRepository, never()).delete(any(Skill.class));
	}

	@Test
	void deleteRemovesUnusedSkill() {
		Skill existing = skill(1L, "Java", "java", null);
		when(skillRepository.findById(1L)).thenReturn(Optional.of(existing));

		skillService.delete(1L);

		verify(skillRepository).delete(existing);
	}

	@Test
	void addAliasStoresNormalizedText() {
		when(skillRepository.findById(1L)).thenReturn(Optional.of(skill(1L, "JavaScript", "javascript", null)));

		skillService.addAlias(1L, new SkillAliasRequest("  JS "));

		ArgumentCaptor<SkillAlias> captor = ArgumentCaptor.forClass(SkillAlias.class);
		verify(aliasRepository).save(captor.capture());
		assertThat(captor.getValue().getAlias()).isEqualTo("js");
		assertThat(captor.getValue().getSkillId()).isEqualTo(1L);
	}

	@Test
	void addAliasRejectsTextAlreadyUsedAsAlias() {
		when(skillRepository.findById(1L)).thenReturn(Optional.of(skill(1L, "JavaScript", "javascript", null)));
		when(aliasRepository.existsByAlias("js")).thenReturn(true);

		assertThatThrownBy(() -> skillService.addAlias(1L, new SkillAliasRequest("JS")))
				.satisfies(ex -> assertThat(errorCode(ex)).isEqualTo("ALIAS_ALREADY_EXISTS"));
		verify(aliasRepository, never()).save(any(SkillAlias.class));
	}

	@Test
	void addAliasRejectsTextThatIsASkillName() {
		when(skillRepository.findById(1L)).thenReturn(Optional.of(skill(1L, "JavaScript", "javascript", null)));
		when(skillRepository.existsByNormalizedName("python")).thenReturn(true);

		assertThatThrownBy(() -> skillService.addAlias(1L, new SkillAliasRequest("Python")))
				.satisfies(ex -> assertThat(errorCode(ex)).isEqualTo("ALIAS_ALREADY_EXISTS"));
		verify(aliasRepository, never()).save(any(SkillAlias.class));
	}

	@Test
	void addAliasFailsWhenSkillDoesNotExist() {
		when(skillRepository.findById(99L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> skillService.addAlias(99L, new SkillAliasRequest("js")))
				.satisfies(ex -> assertThat(errorCode(ex)).isEqualTo("SKILL_NOT_FOUND"));
	}

	@Test
	void deleteAliasRejectsAliasOfAnotherSkill() {
		when(skillRepository.findById(1L)).thenReturn(Optional.of(skill(1L, "JavaScript", "javascript", null)));
		when(aliasRepository.findByIdAndSkillId(5L, 1L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> skillService.deleteAlias(1L, 5L))
				.satisfies(ex -> assertThat(errorCode(ex)).isEqualTo("ALIAS_NOT_FOUND"));
		verify(aliasRepository, never()).delete(any(SkillAlias.class));
	}

	@Test
	void searchEscapesWildcardsInQuery() {
		skillService.search("100%", null);

		verify(skillRepository).search(eq("%100!%%"), eq("100!%%"), any(Pageable.class));
	}

	@Test
	void searchUsesDefaultLimitWhenNotGiven() {
		assertThat(searchPageSize(null)).isEqualTo(20);
	}

	@Test
	void searchCapsLimitAtFifty() {
		assertThat(searchPageSize(500)).isEqualTo(50);
	}

	@Test
	void searchRaisesNonPositiveLimitToOne() {
		assertThat(searchPageSize(0)).isEqualTo(1);
	}
}
