package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.config.AppProperties;
import com.example.recruitment.dto.resume.ResumeFileResponse;
import com.example.recruitment.dto.resume.ResumeResponse;
import com.example.recruitment.dto.resume.ResumeUploadResponse;
import com.example.recruitment.entity.AiProcessingJob;
import com.example.recruitment.entity.Resume;
import com.example.recruitment.entity.enums.AiTaskType;
import com.example.recruitment.entity.enums.SystemSettingKey;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.AiProcessingJobRepository;
import com.example.recruitment.repository.ResumeRepository;
import com.example.recruitment.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.UUID;

/**
 * A candidate's resumes (UC-15 to UC-18): upload, list, signed file link, default resume and soft delete.
 *
 * <p>Every change locks the candidate's {@code users} row first, so one candidate's uploads, default changes
 * and deletes run one after another. That keeps the "at most N active resumes" rule and lets the default
 * resume be switched without hitting the UNIQUE key on {@code default_candidate_id}.</p>
 *
 * <p>Each upload also queues a {@code PARSE_RESUME} job for the AI worker (UC-19, see
 * {@code docs/ai-service-contract.md}).</p>
 */
@Service
public class ResumeService {

	static final int MAX_PAGE_SIZE = 50;
	private static final String STORAGE_FOLDER = "resumes";
	private static final int MAX_FILENAME_LENGTH = 255;

	private final ResumeRepository resumeRepository;
	private final UserRepository userRepository;
	private final AiProcessingJobRepository jobRepository;
	private final CloudinaryStorageService storageService;
	private final TransactionTemplate transactionTemplate;
	private final AppProperties.Resume settings;
	private final SystemSettingService systemSettingService;
	private final Clock clock;

	@Autowired
	public ResumeService(ResumeRepository resumeRepository, UserRepository userRepository,
						 AiProcessingJobRepository jobRepository, CloudinaryStorageService storageService,
						 TransactionTemplate transactionTemplate, AppProperties properties,
						 SystemSettingService systemSettingService) {
		this(resumeRepository, userRepository, jobRepository, storageService, transactionTemplate, properties.resume(), systemSettingService,
				Clock.systemDefaultZone());
	}

	/** For tests: fixed settings and clock. */
	ResumeService(ResumeRepository resumeRepository, UserRepository userRepository,
				  AiProcessingJobRepository jobRepository, CloudinaryStorageService storageService, TransactionTemplate transactionTemplate,
				  AppProperties.Resume settings, SystemSettingService systemSettingService, Clock clock) {
		this.resumeRepository = resumeRepository;
		this.userRepository = userRepository;
		this.jobRepository = jobRepository;
		this.storageService = storageService;
		this.transactionTemplate = transactionTemplate;
		this.settings = settings;
		this.systemSettingService = systemSettingService;
		this.clock = clock;
	}

	/**
	 * Uploads a resume (UC-15). The file goes to Cloudinary first, outside any transaction, and the row is
	 * saved afterwards, together with its {@code PARSE_RESUME} job; if saving fails the uploaded file is deleted again.
	 */
	public ResumeUploadResponse upload(Long candidateId, MultipartFile file) {
		byte[] content = readContent(file);
		ResumeFileType type = ResumeFileType.detect(content)
				.orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RESUME_FILE",
						"CV phải là file PDF hoặc Word (.docx)."));
		// Early check so that a candidate at the limit does not upload a file only to have it deleted.
		ensureBelowLimit(candidateId);

		String sha256 = sha256(content);
		String storageKey = STORAGE_FOLDER + "/" + candidateId + "/" + UUID.randomUUID() + "." + type.extension();
		String filename = cleanFilename(file.getOriginalFilename(), type);
		storageService.upload(content, storageKey);
		try {
			return transactionTemplate.execute(status ->
					saveUploaded(candidateId, filename, storageKey, type, content.length, sha256));
		} catch (RuntimeException ex) {
			storageService.deleteQuietly(storageKey);
			throw ex;
		}
	}

	/** The candidate's active resumes, default first, then newest first (UC-16). */
	@Transactional(readOnly = true)
	public PageResponse<ResumeResponse> listMine(Long candidateId, int page, int size) {
		Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
				Sort.by(Sort.Direction.DESC, "defaultResume", "createdAt", "id"));
		Page<Resume> result = resumeRepository.findByCandidateIdAndDeletedAtIsNull(candidateId, pageable);
		return PageResponse.of(result.getContent().stream().map(ResumeService::toResponse).toList(), result);
	}

	/** A signed link to one of the candidate's active resumes, valid for {@code app.resume.download-url-ttl}. */
	@Transactional(readOnly = true)
	public ResumeFileResponse getFileLink(Long candidateId, Long resumeId) {
		Resume resume = findActive(candidateId, resumeId);
		Instant expiresAt = clock.instant().plus(settings.downloadUrlTtl());
		return new ResumeFileResponse(storageService.createDownloadUrl(resume.getStorageKey(), expiresAt), expiresAt);
	}

	/** Makes one of the candidate's active resumes the default one (UC-17). */
	@Transactional
	public ResumeResponse setDefault(Long candidateId, Long resumeId) {
		lockCandidate(candidateId);
		Resume resume = findActive(candidateId, resumeId);
		if (resume.isDefaultResume()) {
			return toResponse(resume);
		}
		resumeRepository.findByCandidateIdAndDefaultResumeTrueAndDeletedAtIsNull(candidateId)
				.ifPresent(current -> {
					current.setDefaultResume(false);
					// Flush now: the UNIQUE key on default_candidate_id allows one default row at a time.
					resumeRepository.saveAndFlush(current);
				});
		resume.setDefaultResume(true);
		return toResponse(resumeRepository.saveAndFlush(resume));
	}

	/**
	 * Soft deletes one of the candidate's resumes (UC-18). The file stays in Cloudinary. When the default
	 * resume is deleted, the newest remaining resume becomes the default.
	 */
	@Transactional
	public void delete(Long candidateId, Long resumeId) {
		lockCandidate(candidateId);
		Resume resume = findActive(candidateId, resumeId);
		boolean wasDefault = resume.isDefaultResume();
		resume.setDeletedAt(LocalDateTime.now(clock));
		resume.setDefaultResume(false);
		resumeRepository.saveAndFlush(resume);
		if (wasDefault) {
			resumeRepository.findFirstByCandidateIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(candidateId)
					.ifPresent(next -> {
						next.setDefaultResume(true);
						resumeRepository.saveAndFlush(next);
					});
		}
	}

	private ResumeUploadResponse saveUploaded(Long candidateId, String filename, String storageKey,
											  ResumeFileType type, long sizeBytes, String sha256) {
		lockCandidate(candidateId);
		ensureBelowLimit(candidateId);
		Long duplicateOf = resumeRepository
				.findFirstByCandidateIdAndSha256AndDeletedAtIsNullOrderByCreatedAtDescIdDesc(candidateId, sha256)
				.map(Resume::getId)
				.orElse(null);
		Resume resume = new Resume(candidateId, filename, storageKey, type.contentType(), sizeBytes, sha256);
		resume.setDefaultResume(
				resumeRepository.findByCandidateIdAndDefaultResumeTrueAndDeletedAtIsNull(candidateId).isEmpty());
		Resume saved = resumeRepository.saveAndFlush(resume);
		// UC-19: same transaction, so the worker never sees a job without its resume. Duplicates are parsed too.
		jobRepository.save(AiProcessingJob.queued(saved.getId(), AiTaskType.PARSE_RESUME));
		return new ResumeUploadResponse(toResponse(saved), duplicateOf);
	}

	private byte[] readContent(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RESUME_FILE", "Vui lòng chọn file CV để tải lên.");
		}
		if (file.getSize() > maxFileSizeMb() * 1024L * 1024L) {
			throw fileTooLarge();
		}
		try {
			byte[] content = file.getBytes();
			if (content.length > maxFileSizeMb() * 1024L * 1024L) {
				throw fileTooLarge();
			}
			return content;
		} catch (IOException ex) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RESUME_FILE", "Không đọc được file CV.");
		}
	}

	private ApiException fileTooLarge() {
		return new ApiException(HttpStatus.BAD_REQUEST, "FILE_TOO_LARGE",
				"File CV vượt quá dung lượng cho phép (tối đa " + maxFileSizeMb() + " MB).");
	}

	private int maxFileSizeMb() {
		return systemSettingService.intValue(SystemSettingKey.MAX_RESUME_FILE_SIZE_MB);
	}

	private void ensureBelowLimit(Long candidateId) {
		int max = systemSettingService.intValue(SystemSettingKey.MAX_ACTIVE_RESUMES);
		if (resumeRepository.countByCandidateIdAndDeletedAtIsNull(candidateId) >= max) {
			throw new ApiException(HttpStatus.CONFLICT, "RESUME_LIMIT_REACHED",
					"Bạn chỉ được lưu tối đa " + max + " CV. Hãy xóa bớt CV cũ trước khi tải CV mới.");
		}
	}

	private void lockCandidate(Long candidateId) {
		userRepository.findByIdForUpdate(candidateId)
				.orElseThrow(() -> new IllegalStateException("Authenticated user " + candidateId + " does not exist"));
	}

	private Resume findActive(Long candidateId, Long resumeId) {
		return resumeRepository.findByIdAndCandidateIdAndDeletedAtIsNull(resumeId, candidateId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RESUME_NOT_FOUND", "Không tìm thấy CV."));
	}

	/**
	 * Keeps only the file name (browsers may send a full path such as {@code C:\fakepath\cv.pdf}) and limits its
	 * length while keeping the extension.
	 */
	static String cleanFilename(String originalFilename, ResumeFileType type) {
		String name = originalFilename == null ? "" : originalFilename;
		name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1).strip();
		if (name.isEmpty()) {
			return "cv." + type.extension();
		}
		if (name.length() <= MAX_FILENAME_LENGTH) {
			return name;
		}
		int dot = name.lastIndexOf('.');
		String extension = dot > 0 && name.length() - dot <= 10 ? name.substring(dot) : "";
		return name.substring(0, MAX_FILENAME_LENGTH - extension.length()) + extension;
	}

	private static String sha256(byte[] content) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 is not available", ex);
		}
	}

	private static ResumeResponse toResponse(Resume resume) {
		return new ResumeResponse(resume.getId(), resume.getOriginalFilename(), resume.getContentType(),
				resume.getSizeBytes(), resume.isDefaultResume(), resume.getParseStatus(), resume.getCreatedAt());
	}
}
