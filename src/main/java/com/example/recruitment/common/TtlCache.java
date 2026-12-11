package com.example.recruitment.common;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * A small in-memory cache in which every value lives for the same time. The dashboards and the public statistics use
 * it (plan P11-10), so their numbers can be up to the TTL old. It is not shared between application instances.
 */
public final class TtlCache<K, V> {

	private final Duration ttl;
	private final Clock clock;
	private final Map<K, Entry<V>> entries = new ConcurrentHashMap<>();

	public TtlCache(Duration ttl, Clock clock) {
		this.ttl = ttl;
		this.clock = clock;
	}

	/** The cached value of {@code key}, or the result of {@code loader} when the value is missing or expired. */
	public V get(K key, Supplier<V> loader) {
		Instant now = clock.instant();
		Entry<V> entry = entries.get(key);
		if (entry != null && now.isBefore(entry.expiresAt())) {
			return entry.value();
		}
		V value = loader.get();
		entries.put(key, new Entry<>(value, now.plus(ttl)));
		return value;
	}

	private record Entry<T>(T value, Instant expiresAt) {
	}
}
