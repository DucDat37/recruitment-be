package com.example.recruitment.service;

import com.example.recruitment.dto.evaluation.EvaluationResponse;
import com.example.recruitment.entity.EvaluationResult;
import com.example.recruitment.entity.ModelVersion;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.EvaluationResultRepository;
import com.example.recruitment.repository.ModelVersionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Reads the offline evaluation of the matching model (UC-51). Without a {@code modelVersionId} it reads the ACTIVE
 * matching version (plan P11-12).
 */
@Service
@RequiredArgsConstructor
public class EvaluationService {

	public static final int DEFAULT_K = 10;
	static final List<Integer> ALLOWED_K = List.of(5, 10, 20);

	private final ModelVersionRepository modelVersionRepository;
	private final EvaluationResultRepository evaluationResultRepository;

	@Transactional(readOnly = true)
	public EvaluationResponse get(Long modelVersionId, Integer k) {
		int usedK = k == null ? DEFAULT_K : k;
		if (!ALLOWED_K.contains(usedK)) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_K", "Giá trị k phải là 5, 10 hoặc 20.");
		}
		ModelVersion version = modelVersionId == null
				? modelVersionRepository.findActiveMatching().orElseThrow(() -> new ApiException(
				HttpStatus.NOT_FOUND, "MODEL_VERSION_NOT_FOUND",
				"Chưa có phiên bản mô hình matching đang hoạt động."))
				: modelVersionRepository.findById(modelVersionId).orElseThrow(() -> new ApiException(
				HttpStatus.NOT_FOUND, "MODEL_VERSION_NOT_FOUND", "Không tìm thấy phiên bản mô hình."));
		EvaluationResult result = evaluationResultRepository.findByModelVersionIdAndK(version.getId(), usedK)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "EVALUATION_NOT_READY",
						"Chưa có số liệu đánh giá cho phiên bản này. Số liệu được tính mỗi ngày một lần."));
		return EvaluationResponse.of(version, result);
	}
}
