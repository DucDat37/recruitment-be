package com.example.recruitment.repository;

import com.example.recruitment.entity.CandidateJobEvent;
import com.example.recruitment.entity.enums.JobEventType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

public interface CandidateJobEventRepository extends JpaRepository<CandidateJobEvent, Long> {

	boolean existsByCandidateIdAndJobIdAndEventTypeAndOccurredAtAfter(Long candidateId, Long jobId,
																	 JobEventType eventType, LocalDateTime after);
}
