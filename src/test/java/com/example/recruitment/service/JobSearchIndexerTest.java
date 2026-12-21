package com.example.recruitment.service;

import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.Job;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.JobRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobSearchIndexerTest {

	@Mock
	private JobRepository jobRepository;

	@Mock
	private CompanyRepository companyRepository;

	@InjectMocks
	private JobSearchIndexer indexer;

	private static Job job(Long id, String searchText) {
		Job job = new Job(9L, 5L);
		job.setId(id);
		job.setTitle("Kế toán");
		job.setDescription("Lập báo cáo");
		job.setLocation("Đà Nẵng");
		job.setSearchText(searchText);
		job.setLocationSearch("da nang");
		return job;
	}

	@Test
	void reindexRewritesOnlyRowsThatDiffer() {
		Company company = new Company("Công ty Sông Hồng", "song-hong", "0101234567");
		company.setId(9L);
		when(companyRepository.findAllById(List.of(9L))).thenReturn(List.of(company));
		when(jobRepository.findAll()).thenReturn(List.of(
				job(1L, "Kế toán Lập báo cáo"),
				job(2L, "ke toan lap bao cao cong ty song hong")));

		indexer.reindexAll();

		verify(jobRepository).updateSearchColumns(1L, "ke toan lap bao cao cong ty song hong", "da nang");
		verify(jobRepository, never()).updateSearchColumns(org.mockito.ArgumentMatchers.eq(2L), any(), any());
	}
}
