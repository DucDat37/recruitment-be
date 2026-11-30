package com.example.recruitment.repository;

import com.example.recruitment.entity.CompanyJoinRequest;
import com.example.recruitment.entity.enums.JoinRequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CompanyJoinRequestRepository extends JpaRepository<CompanyJoinRequest, Long> {

	boolean existsByUserIdAndStatus(Long userId, JoinRequestStatus status);

	Optional<CompanyJoinRequest> findByIdAndUserId(Long id, Long userId);

	Optional<CompanyJoinRequest> findByIdAndCompanyId(Long id, Long companyId);

	List<CompanyJoinRequest> findByUserIdOrderByCreatedAtDesc(Long userId);

	/** Requests sent to a company. A null {@code status} returns every status. */
	@Query("""
			SELECT r FROM CompanyJoinRequest r
			WHERE r.companyId = :companyId
			  AND (:status IS NULL OR r.status = :status)
			""")
	Page<CompanyJoinRequest> search(@Param("companyId") Long companyId,
									@Param("status") JoinRequestStatus status,
									Pageable pageable);

	/**
	 * Moves a request from {@code expectedStatus} to {@code newStatus} only if it still has that status.
	 * Returns 0 when another request changed it first. Bulk update: the persistence context is cleared
	 * afterwards, so reload entities before reading them.
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
			UPDATE CompanyJoinRequest r
			   SET r.status = :newStatus,
			       r.reviewedBy = :reviewerId,
			       r.reviewNote = :reviewNote,
			       r.reviewedAt = :now,
			       r.updatedAt = :now
			 WHERE r.id = :id AND r.status = :expectedStatus
			""")
	int updateStatusIfCurrent(@Param("id") Long id,
							  @Param("expectedStatus") JoinRequestStatus expectedStatus,
							  @Param("newStatus") JoinRequestStatus newStatus,
							  @Param("reviewerId") Long reviewerId,
							  @Param("reviewNote") String reviewNote,
							  @Param("now") LocalDateTime now);

	/** Changes every request of a user that has {@code expectedStatus}. Used when the user creates a company. */
	@Modifying(flushAutomatically = true)
	@Query("""
			UPDATE CompanyJoinRequest r
			   SET r.status = :newStatus,
			       r.reviewedAt = :now,
			       r.updatedAt = :now
			 WHERE r.userId = :userId AND r.status = :expectedStatus
			""")
	int updateStatusByUser(@Param("userId") Long userId,
						   @Param("expectedStatus") JoinRequestStatus expectedStatus,
						   @Param("newStatus") JoinRequestStatus newStatus,
						   @Param("now") LocalDateTime now);
}
