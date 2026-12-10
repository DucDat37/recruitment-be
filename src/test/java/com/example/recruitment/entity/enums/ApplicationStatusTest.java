package com.example.recruitment.entity.enums;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationStatusTest {

	@Test
	void recruiterMovesOneStepForward() {
		assertThat(ApplicationStatus.APPLIED.recruiterCanMoveTo(ApplicationStatus.REVIEWING)).isTrue();
		assertThat(ApplicationStatus.REVIEWING.recruiterCanMoveTo(ApplicationStatus.INTERVIEWING)).isTrue();
		assertThat(ApplicationStatus.INTERVIEWING.recruiterCanMoveTo(ApplicationStatus.OFFERED)).isTrue();
		assertThat(ApplicationStatus.OFFERED.recruiterCanMoveTo(ApplicationStatus.HIRED)).isTrue();
	}

	@Test
	void recruiterCannotSkipGoBackOrWithdraw() {
		assertThat(ApplicationStatus.APPLIED.recruiterCanMoveTo(ApplicationStatus.OFFERED)).isFalse();
		assertThat(ApplicationStatus.INTERVIEWING.recruiterCanMoveTo(ApplicationStatus.REVIEWING)).isFalse();
		assertThat(ApplicationStatus.APPLIED.recruiterCanMoveTo(ApplicationStatus.APPLIED)).isFalse();
		assertThat(ApplicationStatus.APPLIED.recruiterCanMoveTo(ApplicationStatus.WITHDRAWN)).isFalse();
	}

	@Test
	void recruiterRejectsFromAnyOpenStatusOnly() {
		for (ApplicationStatus status : ApplicationStatus.values()) {
			assertThat(status.recruiterCanMoveTo(ApplicationStatus.REJECTED)).isEqualTo(status.isOpen());
		}
	}

	@Test
	void finalStatusesAreClosed() {
		assertThat(ApplicationStatus.HIRED.isOpen()).isFalse();
		assertThat(ApplicationStatus.REJECTED.isOpen()).isFalse();
		assertThat(ApplicationStatus.WITHDRAWN.isOpen()).isFalse();
		assertThat(ApplicationStatus.HIRED.recruiterCanMoveTo(ApplicationStatus.REJECTED)).isFalse();
	}
}
