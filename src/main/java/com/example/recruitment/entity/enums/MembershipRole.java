package com.example.recruitment.entity.enums;

/** Role of a recruiter inside their company. OWNER and ADMIN may edit the company, MEMBER may not. */
public enum MembershipRole {
	OWNER,
	ADMIN,
	MEMBER;

	public boolean canManageCompany() {
		return this == OWNER || this == ADMIN;
	}
}
