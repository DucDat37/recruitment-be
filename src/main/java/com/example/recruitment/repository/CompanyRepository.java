package com.example.recruitment.repository;

import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.enums.CompanyStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface CompanyRepository extends JpaRepository<Company, Long> {

	boolean existsBySlug(String slug);

	boolean existsBySlugAndIdNot(String slug, Long id);

	boolean existsByTaxCode(String taxCode);

	boolean existsByTaxCodeAndIdNot(String taxCode, Long id);

	/**
	 * Admin search. {@code pattern} is a lowercase LIKE pattern already escaped with "!" (or null for no text filter);
	 * it is matched against the name and the tax code.
	 */
	@Query("""
			SELECT c FROM Company c
			WHERE (:status IS NULL OR c.status = :status)
			  AND (:pattern IS NULL OR LOWER(c.name) LIKE :pattern ESCAPE '!' OR c.taxCode LIKE :pattern ESCAPE '!')
			""")
	Page<Company> search(@Param("status") CompanyStatus status, @Param("pattern") String pattern, Pageable pageable);

	/**
	 * Changes the review status only if the company still has {@code expectedStatus}. Returns 0 when another
	 * request changed it first. Bulk update: the persistence context is cleared afterwards, so reload the company.
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
			UPDATE Company c
			   SET c.status = :newStatus,
			       c.verifiedAt = :verifiedAt,
			       c.reviewNote = :reviewNote,
			       c.updatedAt = :now
			 WHERE c.id = :id AND c.status = :expectedStatus
			""")
	int updateStatusIfCurrent(@Param("id") Long id,
							  @Param("expectedStatus") CompanyStatus expectedStatus,
							  @Param("newStatus") CompanyStatus newStatus,
							  @Param("verifiedAt") LocalDateTime verifiedAt,
							  @Param("reviewNote") String reviewNote,
							  @Param("now") LocalDateTime now);

	/**
	 * Verified companies whose lowercase name matches {@code pattern} (a LIKE pattern escaped with "!"),
	 * or whose tax code equals {@code taxCode} exactly.
	 */
	@Query("""
			SELECT c FROM Company c
			WHERE c.status = :status
			  AND (LOWER(c.name) LIKE :pattern ESCAPE '!' OR c.taxCode = :taxCode)
			""")
	List<Company> searchVerified(@Param("status") CompanyStatus status,
								 @Param("pattern") String pattern,
								 @Param("taxCode") String taxCode,
								 Pageable pageable);

	/** Companies per status, for the admin dashboard (UC-52). */
	@Query("SELECT c.status, COUNT(c) FROM Company c GROUP BY c.status")
	List<Object[]> countByStatus();
}
