package com.example.recruitment.repository;

import com.example.recruitment.entity.JobCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface JobCategoryRepository extends JpaRepository<JobCategory, Long> {

	List<JobCategory> findAllByOrderByNameAsc();

	boolean existsBySlug(String slug);

	boolean existsBySlugAndIdNot(String slug, Long id);

	boolean existsByParentId(Long parentId);

	/** Native query: written before the Job entity existed (UC-23). */
	@Query(value = "SELECT COUNT(*) FROM jobs WHERE category_id = :categoryId", nativeQuery = true)
	long countJobsByCategoryId(@Param("categoryId") Long categoryId);

	/** Ids of the children of a root category, used to search a category together with its children (UC-27). */
	@Query("SELECT c.id FROM JobCategory c WHERE c.parentId = :parentId")
	List<Long> findChildIds(@Param("parentId") Long parentId);
}
