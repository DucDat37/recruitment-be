package com.example.recruitment.common;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class TtlCacheTest {

	/** A clock that only moves when the test says so. */
	private static final class ManualClock extends Clock {

		private Instant now;

		ManualClock(Instant now) {
			this.now = now;
		}

		void advance(Duration duration) {
			now = now.plus(duration);
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return now;
		}
	}

	@Test
	void reusesTheValueWithinTheTtlAndReloadsOnceItExpires() {
		ManualClock clock = new ManualClock(Instant.parse("2026-12-11T00:00:00Z"));
		TtlCache<String, String> cache = new TtlCache<>(Duration.ofMinutes(5), clock);
		AtomicInteger loads = new AtomicInteger();

		assertThat(cache.get("key", () -> "v" + loads.incrementAndGet())).isEqualTo("v1");
		clock.advance(Duration.ofMinutes(4));
		assertThat(cache.get("key", () -> "v" + loads.incrementAndGet())).isEqualTo("v1");
		clock.advance(Duration.ofMinutes(1));
		assertThat(cache.get("key", () -> "v" + loads.incrementAndGet())).isEqualTo("v2");
		assertThat(loads.get()).isEqualTo(2);
	}

	@Test
	void keysAreCachedSeparately() {
		TtlCache<Long, String> cache = new TtlCache<>(Duration.ofMinutes(5),
				new ManualClock(Instant.parse("2026-12-11T00:00:00Z")));

		assertThat(cache.get(1L, () -> "first")).isEqualTo("first");
		assertThat(cache.get(2L, () -> "second")).isEqualTo("second");
		assertThat(cache.get(1L, () -> "unused")).isEqualTo("first");
	}
}
