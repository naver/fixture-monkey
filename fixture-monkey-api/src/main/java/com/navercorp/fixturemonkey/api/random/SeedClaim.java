/*
 * Fixture Monkey
 *
 * Copyright (c) 2021-present NAVER Corp.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.navercorp.fixturemonkey.api.random;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.ServiceLoader;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;
import org.jspecify.annotations.Nullable;

import com.navercorp.objectfarm.api.node.SeedScope;

/**
 * The seed a thread draws from, and the claims of priority over it.
 *
 * <p>At the bottom is the seed of the thread itself: the one the last {@link #applyBuilderSeed(long)} applied, or
 * one taken from the clock when none was applied. A claim {@link #establish(long) established} over it takes
 * priority: while it is active, {@link #applyBuilderSeed(long)} is a no-op so that lower-priority seed
 * configuration (e.g. {@code FixtureMonkeyBuilder.seed(long)}) cannot override it.
 *
 * <p>Claims nest: {@link #close()} returns the thread to the claim it drew from before, and the thread goes on where
 * it left off with it: what is drawn from {@link #random()} and the scopes taken from {@link #nextScope(Object)}.
 * Each claim draws from a random of its own. The random a generation engine keeps for the thread, such as jqwik's,
 * is seeded by every {@link RandomSeeder}: with the seed of a claim when it is established or applied, and with a new
 * seed of the claim the thread returns to when a claim closes. Use try-with-resources or hand the claim to a JUnit
 * {@code ExtensionContext.Store} as a {@code CloseableResource} to guarantee release.
 *
 * <pre>{@code
 * try (SeedClaim ignored = SeedClaim.establish(42L)) {
 *     // FixtureMonkeyBuilder.seed(...) calls inside this block are ignored.
 * }
 * }</pre>
 */
@API(since = "1.2.0", status = Status.INTERNAL)
public final class SeedClaim implements AutoCloseable {
	private static final ThreadLocal<@Nullable SeedClaim> CURRENT = new ThreadLocal<>();
	private static final List<RandomSeeder> RANDOM_SEEDERS = loadRandomSeeders();

	private final long seed;
	private final @Nullable SeedClaim below;
	private final Random random;
	private final Random engineSeeds;
	private final Map<Object, AtomicLong> sequencesByOwner = Collections.synchronizedMap(new WeakHashMap<>());
	private boolean closed;

	private SeedClaim(long seed, @Nullable SeedClaim below) {
		this.seed = seed;
		this.below = below;
		this.random = new XorShiftRandom(seed);
		this.engineSeeds = new XorShiftRandom(~seed);
	}

	/**
	 * Establishes a new claim on the current thread, puts the given seed on top of the claim the thread draws from,
	 * and returns the claim handle.
	 *
	 * @param seed the seed value to apply
	 * @return a closeable handle that releases the claim when closed
	 */
	public static SeedClaim establish(long seed) {
		SeedClaim claim = new SeedClaim(seed, current());
		CURRENT.set(claim);
		seedEngines(seed);
		return claim;
	}

	/**
	 * @return {@code true} if any claim is active on the current thread
	 */
	public static boolean isActive() {
		SeedClaim current = CURRENT.get();
		return current != null && current.below != null;
	}

	/**
	 * Applies a builder-configured seed as the seed of the thread itself, unless a claim holds priority on the
	 * current thread (e.g. a {@code @Seed} annotation). When a claim is active, the call is a no-op so the
	 * higher-priority seed remains in effect.
	 *
	 * @param seed the seed value
	 */
	public static void applyBuilderSeed(long seed) {
		if (isActive()) {
			return;
		}
		CURRENT.set(new SeedClaim(seed, null));
		seedEngines(seed);
	}

	/**
	 * Returns the claim this thread draws from now: the topmost claim established on it, or the seed of the thread
	 * itself when no claim is established.
	 *
	 * @return the claim in use on this thread
	 */
	public static SeedClaim current() {
		SeedClaim current = CURRENT.get();
		if (current == null) {
			current = new SeedClaim(System.nanoTime(), null);
			CURRENT.set(current);
		}
		return current;
	}

	public long seed() {
		return seed;
	}

	/**
	 * Returns the next scope the given owner takes under this claim. Each owner takes its own sequence of scopes
	 * under each claim, starting from {@code 0} with this claim's seed, and the sequence stays with the claim: when
	 * the thread returns to this claim, the owner goes on where it left off with it.
	 *
	 * @param owner the one taking scopes, such as the planner of a {@code FixtureMonkey}
	 * @return the next scope of the owner under this claim
	 */
	public SeedScope nextScope(Object owner) {
		return new SeedScope(seed, sequencesByOwner.computeIfAbsent(owner, it -> new AtomicLong()).getAndIncrement());
	}

	/**
	 * Returns the scope of the given sequence number under this claim, the same for every owner.
	 *
	 * @param sequence the sequence number of the scope
	 * @return the scope of the sequence number under this claim
	 */
	public SeedScope scopeAt(long sequence) {
		return new SeedScope(seed, sequence);
	}

	/**
	 * Returns the random to draw from now while this is the claim in use: the random of the seed scope running on
	 * this thread, so what is drawn depends only on where it is drawn in the sample, or the random of this claim's
	 * seed outside any scope.
	 *
	 * @return the random to draw from
	 */
	public Random random() {
		Random scoped = SeedScope.currentRandom();
		return scoped != null ? scoped : random;
	}

	public int nextInt(int bound) {
		return random().nextInt(bound);
	}

	/**
	 * Releases this claim. When it is the topmost claim, the thread returns to the claim it drew from before,
	 * skipping the claims under it that were closed already, goes on where it left off with that claim, and seeds the
	 * random of every engine with a new seed of that claim. Releasing a claim that is not the topmost only marks it
	 * closed, so the thread skips it when the claims above it are closed. Safe to call multiple times.
	 */
	@Override
	public void close() {
		if (closed) {
			return;
		}
		closed = true;
		if (CURRENT.get() != this) {
			return;
		}
		SeedClaim resumed = below;
		while (resumed != null && resumed.closed) {
			resumed = resumed.below;
		}
		CURRENT.set(resumed);
		if (resumed != null) {
			seedEngines(resumed.engineSeeds.nextLong());
		}
	}

	private static void seedEngines(long seed) {
		for (RandomSeeder seeder : RANDOM_SEEDERS) {
			seeder.seed(seed);
		}
	}

	private static List<RandomSeeder> loadRandomSeeders() {
		List<RandomSeeder> seeders = new ArrayList<>();
		ServiceLoader.load(RandomSeeder.class).forEach(seeders::add);
		return Collections.unmodifiableList(seeders);
	}
}
