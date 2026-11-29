package com.example.recruitment.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SkillNormalizerTest {

	@Test
	void removesVietnameseDiacriticsAndLowercases() {
		assertThat(SkillNormalizer.normalize("Giao tiếp")).isEqualTo("giao tiep");
		assertThat(SkillNormalizer.normalize("Tư duy phản biện")).isEqualTo("tu duy phan bien");
		assertThat(SkillNormalizer.normalize("Đà Nẵng")).isEqualTo("da nang");
	}

	@Test
	void collapsesWhitespace() {
		assertThat(SkillNormalizer.normalize("  Java    Script ")).isEqualTo("java script");
	}

	@Test
	void keepsSymbolsSoThatSimilarLanguagesStayDistinct() {
		assertThat(SkillNormalizer.normalize("C++")).isEqualTo("c++");
		assertThat(SkillNormalizer.normalize("C#")).isEqualTo("c#");
		assertThat(SkillNormalizer.normalize("C")).isEqualTo("c");
	}

	@Test
	void keepsDotsInFrameworkNames() {
		assertThat(SkillNormalizer.normalize("Node.js")).isEqualTo("node.js");
		assertThat(SkillNormalizer.normalize(".NET")).isEqualTo(".net");
	}
}
