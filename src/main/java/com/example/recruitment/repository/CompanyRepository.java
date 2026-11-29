package com.example.recruitment.repository;

import com.example.recruitment.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyRepository extends JpaRepository<Company, Long> {

	boolean existsBySlug(String slug);

	boolean existsBySlugAndIdNot(String slug, Long id);

	boolean existsByTaxCode(String taxCode);

	boolean existsByTaxCodeAndIdNot(String taxCode, Long id);
}
