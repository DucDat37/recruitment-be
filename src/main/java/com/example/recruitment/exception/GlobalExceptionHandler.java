package com.example.recruitment.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(ApiException.class)
	public ResponseEntity<ErrorResponse> handleApiException(ApiException ex) {
		return ResponseEntity.status(ex.getStatus())
				.body(new ErrorResponse(ex.getCode(), ex.getMessage(), null));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
		Map<String, String> fields = new LinkedHashMap<>();
		for (FieldError error : ex.getBindingResult().getFieldErrors()) {
			fields.putIfAbsent(error.getField(), error.getDefaultMessage());
		}
		return ResponseEntity.badRequest()
				.body(new ErrorResponse("VALIDATION_ERROR", "Dữ liệu không hợp lệ", fields));
	}

	/** Malformed JSON, or a value of the wrong type such as an unknown enum constant. */
	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex) {
		return ResponseEntity.badRequest()
				.body(new ErrorResponse("INVALID_REQUEST_BODY", "Dữ liệu gửi lên không hợp lệ", null));
	}

	/** A query or path parameter of the wrong type, such as an unknown enum constant or a non-numeric id. */
	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
		return ResponseEntity.badRequest()
				.body(new ErrorResponse("VALIDATION_ERROR", "Dữ liệu không hợp lệ",
						Map.of(ex.getName(), "Giá trị không hợp lệ")));
	}

	/** An uploaded file larger than spring.servlet.multipart.max-file-size (UC-15). */
	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ResponseEntity<ErrorResponse> handleUploadTooLarge(MaxUploadSizeExceededException ex) {
		return ResponseEntity.badRequest()
				.body(new ErrorResponse("FILE_TOO_LARGE", "File tải lên vượt quá dung lượng cho phép", null));
	}

	/** A multipart request without the expected file part, or one that cannot be parsed (UC-15). */
	@ExceptionHandler({MissingServletRequestPartException.class, MultipartException.class})
	public ResponseEntity<ErrorResponse> handleBadMultipart(Exception ex) {
		return ResponseEntity.badRequest()
				.body(new ErrorResponse("INVALID_RESUME_FILE", "Vui lòng chọn file CV để tải lên.", null));
	}

	/** Xử lý trường hợp hai request cùng tạo một email tại cùng thời điểm (vi phạm UNIQUE). */
	@ExceptionHandler(DataIntegrityViolationException.class)
	public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex) {
		return ResponseEntity.status(HttpStatus.CONFLICT)
				.body(new ErrorResponse("DATA_CONFLICT", "Dữ liệu bị trùng với bản ghi đã có", null));
	}
}
