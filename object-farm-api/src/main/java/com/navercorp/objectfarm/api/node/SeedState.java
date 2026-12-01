/*
 * Fixture Monkey
 *
 * Copyright (c) 2021-present NAVER Corp.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.navercorp.objectfarm.api.node;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Manages seed state for deterministic random generation across multiple sample() calls.
 *
 * <p>This class maintains a base seed and an incrementing sequence counter.
 * Each call to {@link #nextScope()} returns an immutable {@link SeedScope}
 * with a unique sequence number, ensuring different random values for each
 * sample() call while maintaining reproducibility.</p>
 *
 * <p>This class is thread-safe.</p>
 *
 * <p>Example usage:</p>
 * <pre>{@code
 * SeedState state = new SeedState(12345L);
 * SeedScope first = state.nextScope();
 * SeedScope second = state.nextScope();
 *
 * SeedState sameSeed = new SeedState(12345L);
 * SeedScope sameAsFirst = sameSeed.nextScope();
 * }</pre>
 *
 * @see SeedScope
 */
public final class SeedState {
	private volatile long initialSeed;
	private final AtomicLong counter;
	private final AtomicLong containerSizeCounter;

	/**
	 * Creates a new SeedState with the specified initial seed.
	 *
	 * @param initialSeed the initial seed value
	 */
	public SeedState(long initialSeed) {
		this.initialSeed = initialSeed;
		this.counter = new AtomicLong(0);
		this.containerSizeCounter = new AtomicLong(0);
	}

	/**
	 * Resets the seed and counters for a new generation cycle.
	 *
	 * <p>Sets {@code initialSeed} to the given value and resets all sequence
	 * counters to {@code 0}. Used at the start of a top-level generation call
	 * (e.g. {@code adapt()}) so that callers (such as a JUnit {@code @Seed}
	 * extension) that change the global seed between runs see deterministic
	 * scope sequences starting from {@code 0}.</p>
	 *
	 * @param newSeed the new seed value
	 */
	public void reset(long newSeed) {
		this.initialSeed = newSeed;
		this.counter.set(0);
		this.containerSizeCounter.set(0);
	}

	/**
	 * Returns the scope of the next sequence number.
	 *
	 * <p>Each call increments the internal sequence counter, ensuring
	 * that successive scopes produce different random values.</p>
	 *
	 * @return the scope of the next sequence number
	 */
	public SeedScope nextScope() {
		return new SeedScope(initialSeed, counter.getAndIncrement());
	}

	/**
	 * Returns the scope of the next container size sequence number. It is counted apart from {@link #nextScope()},
	 * so drawing a container size does not change the scopes handed out for anything else.
	 *
	 * @return the scope of the next container size sequence number
	 */
	public SeedScope nextContainerSizeScope() {
		return new SeedScope(initialSeed, containerSizeCounter.getAndIncrement());
	}

	/**
	 * Returns the scope of a specific sequence number without incrementing the internal counter.
	 *
	 * <p>This is useful for deterministic container size resolution
	 * when {@code fixed()} is called — every resolve uses the same
	 * sequence, producing identical random values.</p>
	 *
	 * @param sequence the sequence number to use
	 * @return the scope of the given sequence number
	 */
	public SeedScope scopeAt(long sequence) {
		return new SeedScope(initialSeed, sequence);
	}

	/**
	 * Returns the initial seed value.
	 *
	 * @return the initial seed
	 */
	public long getInitialSeed() {
		return initialSeed;
	}

	/**
	 * Returns the current sequence count (for debugging/testing).
	 *
	 * @return the current sequence count
	 */
	public long getCurrentSequence() {
		return counter.get();
	}
}
