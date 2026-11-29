package com.example.recruitment.dto.company;

/** Validation rules shared by the company request records. */
final class CompanyValidation {

	/** Vietnamese tax code: 10 digits, or 10 digits plus a 3-digit branch suffix. Surrounding spaces are trimmed later. */
	static final String TAX_CODE_REGEX = "\\s*\\d{10}(-\\d{3})?\\s*";
	static final String TAX_CODE_MESSAGE = "Mã số thuế gồm 10 chữ số hoặc dạng 10 số-3 số, ví dụ 0101234567 hoặc 0101234567-001";

	/** Fixed headcount buckets. Blank is allowed and stored as null. */
	static final String SIZE_RANGE_REGEX = "\\s*(1-9|10-49|50-199|200-499|500\\+)?\\s*";
	static final String SIZE_RANGE_MESSAGE = "Quy mô phải là một trong các giá trị 1-9, 10-49, 50-199, 200-499, 500+";

	private CompanyValidation() {
	}
}
