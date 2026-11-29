package com.example.recruitment.common;

import org.springframework.data.domain.Page;

import java.util.List;

/** One page of results for list endpoints. */
public record PageResponse<T>(List<T> items, int page, int size, long totalElements, int totalPages) {

	/** Wraps already-mapped items with the paging details of {@code page}. */
	public static <T> PageResponse<T> of(List<T> items, Page<?> page) {
		return new PageResponse<>(items, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
	}
}
