package com.example.recruitment.repository;

import com.example.recruitment.entity.AiProcessingJob;
import com.example.recruitment.entity.enums.AiJobStatus;
import com.example.recruitment.entity.enums.AiTaskType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiProcessingJobRepository extends JpaRepository<AiProcessingJob, String> {

	boolean existsByResumeIdAndTaskTypeAndStatus(Long resumeId, AiTaskType taskType, AiJobStatus status);

	boolean existsByJobIdAndTaskTypeAndStatus(Long jobId, AiTaskType taskType, AiJobStatus status);
}
