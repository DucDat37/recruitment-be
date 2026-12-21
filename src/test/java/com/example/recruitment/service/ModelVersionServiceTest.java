package com.example.recruitment.service;

import com.example.recruitment.dto.model.ModelVersionResponse;
import com.example.recruitment.dto.model.UpdateModelVersionStatusRequest;
import com.example.recruitment.entity.ModelVersion;
import com.example.recruitment.entity.enums.ModelVersionStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.ModelVersionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static com.example.recruitment.entity.enums.ModelVersionStatus.ACTIVE;
import static com.example.recruitment.entity.enums.ModelVersionStatus.DRAFT;
import static com.example.recruitment.entity.enums.ModelVersionStatus.RETIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ModelVersionServiceTest {

	private static final Long ADMIN_ID = 1L;

	@Mock
	private ModelVersionRepository modelVersionRepository;

	@Mock
	private AuditLogService auditLogService;

	@InjectMocks
	private ModelVersionService modelVersionService;

	private static ModelVersion model(Long id, ModelVersionStatus status) {
		ModelVersion model = new ModelVersion(id, "qwen3:8b", "prompt-v" + id);
		model.changeStatus(status);
		return model;
	}

	@Test
	void activatingWhileAnotherVersionOfTheTaskIsActiveGives409() {
		ModelVersion draft = model(2L, DRAFT);
		when(modelVersionRepository.findById(2L)).thenReturn(Optional.of(draft));
		when(modelVersionRepository.findByTaskForUpdate(any())).thenReturn(List.of(model(1L, ACTIVE), draft));

		assertThatThrownBy(() -> modelVersionService.changeStatus(ADMIN_ID, 2L,
				new UpdateModelVersionStatusRequest(ACTIVE)))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
					assertThat(ex.getCode()).isEqualTo("MODEL_ALREADY_ACTIVE");
				});
	}

	@Test
	void activatingAVersionThatIsAlreadyActiveGives409() {
		when(modelVersionRepository.findById(1L)).thenReturn(Optional.of(model(1L, ACTIVE)));

		assertThatThrownBy(() -> modelVersionService.changeStatus(ADMIN_ID, 1L,
				new UpdateModelVersionStatusRequest(ACTIVE)))
				.isInstanceOfSatisfying(ApiException.class,
						ex -> assertThat(ex.getCode()).isEqualTo("MODEL_ALREADY_ACTIVE"));
	}

	@Test
	void activatingWithNoOtherActiveVersionSucceedsAndWritesAnAuditEntry() {
		ModelVersion draft = model(2L, DRAFT);
		when(modelVersionRepository.findById(2L)).thenReturn(Optional.of(draft));
		when(modelVersionRepository.findByTaskForUpdate(any())).thenReturn(List.of(model(1L, RETIRED), draft));

		ModelVersionResponse response = modelVersionService.changeStatus(ADMIN_ID, 2L,
				new UpdateModelVersionStatusRequest(ACTIVE));

		assertThat(response.status()).isEqualTo(ACTIVE);
		verify(auditLogService).record(eq(ADMIN_ID), eq("MODEL_VERSION_ACTIVATED"), eq("MODEL_VERSION"),
				eq("2"), anyMap());
	}

	@Test
	void retiringAnAlreadyRetiredVersionGives409() {
		when(modelVersionRepository.findById(1L)).thenReturn(Optional.of(model(1L, RETIRED)));

		assertThatThrownBy(() -> modelVersionService.changeStatus(ADMIN_ID, 1L,
				new UpdateModelVersionStatusRequest(RETIRED)))
				.isInstanceOfSatisfying(ApiException.class,
						ex -> assertThat(ex.getCode()).isEqualTo("INVALID_MODEL_STATUS_TRANSITION"));
	}

	@Test
	void settingDraftStatusIsRejected() {
		assertThatThrownBy(() -> modelVersionService.changeStatus(ADMIN_ID, 1L,
				new UpdateModelVersionStatusRequest(DRAFT)))
				.isInstanceOfSatisfying(ApiException.class,
						ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
	}

	@Test
	void searchReturnsThePageOfVersions() {
		when(modelVersionRepository.search(eq(null), eq(ACTIVE), any()))
				.thenReturn(new PageImpl<>(List.of(model(1L, ACTIVE))));

		assertThat(modelVersionService.search(null, ACTIVE, 0, 20).items())
				.extracting(ModelVersionResponse::id)
				.containsExactly(1L);
	}
}
