package com.example.recruitment.service;

import com.example.recruitment.dto.evaluation.EvaluationResponse;
import com.example.recruitment.entity.EvaluationResult;
import com.example.recruitment.entity.ModelVersion;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.EvaluationResultRepository;
import com.example.recruitment.repository.ModelVersionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EvaluationServiceTest {

	private static final LocalDateTime COMPUTED = LocalDateTime.of(2026, 12, 11, 2, 0);

	@Mock
	private ModelVersionRepository modelVersionRepository;

	@Mock
	private EvaluationResultRepository evaluationResultRepository;

	@InjectMocks
	private EvaluationService evaluationService;

	private static EvaluationResult result(Long versionId, int k) {
		return new EvaluationResult(1L, versionId, k, new BigDecimal("0.40000"), new BigDecimal("0.50000"),
				new BigDecimal("0.60000"), 3, 1, COMPUTED);
	}

	@Test
	void withoutAVersionItReadsTheActiveMatchingVersionAndDefaultsToK10() {
		when(modelVersionRepository.findActiveMatching()).thenReturn(Optional.of(new ModelVersion(7L, "skill-semantic", "1")));
		when(evaluationResultRepository.findByModelVersionIdAndK(7L, 10)).thenReturn(Optional.of(result(7L, 10)));

		EvaluationResponse response = evaluationService.get(null, null);

		assertThat(response.modelVersionId()).isEqualTo(7L);
		assertThat(response.modelName()).isEqualTo("skill-semantic");
		assertThat(response.k()).isEqualTo(10);
		assertThat(response.precisionAtK()).isEqualByComparingTo("0.4");
		assertThat(response.sampleSize()).isEqualTo(3);
		assertThat(response.excludedCandidates()).isEqualTo(1);
		assertThat(response.computedAt()).isEqualTo(COMPUTED);
	}

	@Test
	void aGivenVersionAndKAreUsed() {
		when(modelVersionRepository.findById(7L)).thenReturn(Optional.of(new ModelVersion(7L, "skill-semantic", "1")));
		when(evaluationResultRepository.findByModelVersionIdAndK(7L, 20)).thenReturn(Optional.of(result(7L, 20)));

		EvaluationResponse response = evaluationService.get(7L, 20);

		assertThat(response.k()).isEqualTo(20);
	}

	@Test
	void kOutsideTheAllowedValuesGives400() {
		assertThatThrownBy(() -> evaluationService.get(7L, 7))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
					assertThat(ex.getCode()).isEqualTo("INVALID_K");
				});
	}

	@Test
	void anUnknownVersionGives404() {
		when(modelVersionRepository.findById(99L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> evaluationService.get(99L, 10))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(ex.getCode()).isEqualTo("MODEL_VERSION_NOT_FOUND");
				});
	}

	@Test
	void aVersionWithoutNumbersYetGives404NotReady() {
		when(modelVersionRepository.findById(7L)).thenReturn(Optional.of(new ModelVersion(7L, "skill-semantic", "1")));
		when(evaluationResultRepository.findByModelVersionIdAndK(7L, 5)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> evaluationService.get(7L, 5))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(ex.getCode()).isEqualTo("EVALUATION_NOT_READY");
				});
	}
}
