package com.example.recruitment.repository;

import com.example.recruitment.entity.Report;
import com.example.recruitment.entity.enums.ReportStatus;
import com.example.recruitment.entity.enums.ReportTargetType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportRepository extends JpaRepository<Report, Long> {

	boolean existsByReporterIdAndTargetTypeAndTargetId(Long reporterId, ReportTargetType targetType, Long targetId);

	/** Admin list. A null status matches every report. */
	@Query("""
			SELECT r FROM Report r
			WHERE (:status IS NULL OR r.status = :status)
			""")
	Page<Report> search(@Param("status") ReportStatus status, Pageable pageable);

	/** Reports in one status, for the admin dashboard (UC-52). */
	long countByStatus(ReportStatus status);
}
