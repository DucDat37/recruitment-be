package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.model.ModelVersionResponse;
import com.example.recruitment.dto.model.RegisterModelVersionRequest;
import com.example.recruitment.dto.model.UpdateModelVersionStatusRequest;
import com.example.recruitment.entity.ModelVersion;
import com.example.recruitment.entity.enums.ModelTask;
import com.example.recruitment.entity.enums.ModelVersionStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.ModelVersionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Model version registry for administrators (UC-48). A version starts as DRAFT. Only one version per task may be
 * ACTIVE; to switch, an administrator retires the active version first.
 */
@Service
@RequiredArgsConstructor
public class ModelVersionService {

	/** Upper bound for the page size of the admin list. */
	static final int MAX_PAGE_SIZE = 100;

	private final ModelVersionRepository modelVersionRepository;
	private final AuditLogService auditLogService;

	/** Lists versions, newest first, including the ones recruitment-ai registered itself. */
	@Transactional(readOnly = true)
	public PageResponse<ModelVersionResponse> search(ModelTask task, ModelVersionStatus status, int page, int size) {
		Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
				Sort.by(Sort.Direction.DESC, "createdAt", "id"));
		Page<ModelVersion> result = modelVersionRepository.search(task, status, pageable);
		return PageResponse.of(result.getContent().stream().map(ModelVersionResponse::from).toList(), result);
	}

	@Transactional
	public ModelVersionResponse register(Long adminId, RegisterModelVersionRequest request) {
		String modelName = request.modelName().trim();
		String version = request.version().trim();
		if (modelVersionRepository.existsByModelNameAndVersion(modelName, version)) {
			throw new ApiException(HttpStatus.CONFLICT, "MODEL_VERSION_ALREADY_EXISTS",
					"Phiên bản mô hình này đã được đăng ký");
		}
		ModelVersion model = modelVersionRepository.save(new ModelVersion(modelName, version, request.task(),
				trimToNull(request.artifactUri()), request.embeddingDimensions(), request.metrics()));

		Map<String, Object> details = new LinkedHashMap<>();
		details.put("modelName", modelName);
		details.put("version", version);
		details.put("task", request.task().name());
		auditLogService.record(adminId, "MODEL_VERSION_REGISTERED", "MODEL_VERSION",
				String.valueOf(model.getId()), details);
		return ModelVersionResponse.from(model);
	}

	/**
	 * Activates or retires a version. Activation locks every version of the same task, so two administrators
	 * cannot activate two versions at once.
	 */
	@Transactional
	public ModelVersionResponse changeStatus(Long adminId, Long modelId, UpdateModelVersionStatusRequest request) {
		ModelVersionStatus target = request.status();
		if (target == ModelVersionStatus.DRAFT) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
					"Chỉ có thể chuyển sang ACTIVE hoặc RETIRED");
		}
		ModelVersion model = modelVersionRepository.findById(modelId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "MODEL_VERSION_NOT_FOUND",
						"Không tìm thấy phiên bản mô hình"));
		ModelVersionStatus from = model.getStatus();

		if (target == ModelVersionStatus.ACTIVE) {
			if (from == ModelVersionStatus.ACTIVE) {
				throw new ApiException(HttpStatus.CONFLICT, "MODEL_ALREADY_ACTIVE",
						"Phiên bản này đang hoạt động rồi");
			}
			boolean otherActive = modelVersionRepository.findByTaskForUpdate(model.getTask()).stream()
					.anyMatch(other -> other.getStatus() == ModelVersionStatus.ACTIVE
							&& !other.getId().equals(modelId));
			if (otherActive) {
				throw new ApiException(HttpStatus.CONFLICT, "MODEL_ALREADY_ACTIVE",
						"Đã có phiên bản đang hoạt động cho tác vụ này. Hãy ngừng phiên bản đó trước.");
			}
		} else if (from == ModelVersionStatus.RETIRED) {
			throw new ApiException(HttpStatus.CONFLICT, "INVALID_MODEL_STATUS_TRANSITION",
					"Phiên bản này đã ngừng dùng");
		}

		model.changeStatus(target);
		Map<String, Object> details = new LinkedHashMap<>();
		details.put("from", from.name());
		details.put("to", target.name());
		auditLogService.record(adminId,
				target == ModelVersionStatus.ACTIVE ? "MODEL_VERSION_ACTIVATED" : "MODEL_VERSION_RETIRED",
				"MODEL_VERSION", String.valueOf(modelId), details);
		return ModelVersionResponse.from(model);
	}

	private static String trimToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
