package com.example.recruitment.repository;

/** Order of the public job search (UC-27). */
public enum JobSort {
	/** Newest publication first. */
	NEWEST,
	/** Highest salary first, within one currency; jobs without salary last. */
	SALARY_DESC
}
