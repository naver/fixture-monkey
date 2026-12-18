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

import java.util.Random;

import org.jspecify.annotations.Nullable;

import com.navercorp.objectfarm.api.expression.PathExpression;
import com.navercorp.objectfarm.api.expression.Segment;

/**
 * An immutable seed scope for deterministic random generation: what is drawn from a scope depends only on the scope.
 *
 * <p>{@link #nested(long)} and {@link #at(PathExpression)} nest scopes by a key or by the segments of a node's path,
 * so what is drawn from a node's scope depends only on where the node sits, not on how many values were drawn before
 * it. {@link #activate()} makes a scope's random the current one until the activation is closed.</p>
 *
 * <p>This class is thread-safe and can be safely passed to cached objects.</p>
 *
 * <pre>{@code
 * SeedScope sampleScope = new SeedScope(12345L, 0L);
 * SeedScope nodeScope = sampleScope.at(PathExpression.of("$.orders[0].name"));
 * try (SeedScope.Activation ignored = nodeScope.activate()) {
 *     String name = generateName(SeedScope.currentRandom());
 * }
 * }</pre>
 */
public final class SeedScope {
	/**
	 * The scope decisions are drawn from when no sample scope is given, such as for a tree built outside a sample.
	 */
	public static final SeedScope DEFAULT = new SeedScope(0L, 0L);

	private static final long GOLDEN_RATIO_PRIME = 0x9E3779B97F4A7C15L;
	private static final ThreadLocal<@Nullable Random> CURRENT_RANDOM = new ThreadLocal<>();

	private final long baseSeed;
	private final long sequence;

	/**
	 * Creates a seed scope.
	 *
	 * @param baseSeed the base seed value
	 * @param sequence the sequence number of this scope
	 */
	public SeedScope(long baseSeed, long sequence) {
		this.baseSeed = baseSeed;
		this.sequence = sequence;
	}

	/**
	 * Computes a deterministic seed for the given type hash.
	 *
	 * <p>The resulting seed is unique for each combination of
	 * (baseSeed, sequence, typeHash), ensuring different random
	 * sequences for different types and different sample() calls.</p>
	 *
	 * <p>Uses a large prime multiplier (golden ratio derived) to spread
	 * sequential values across the seed space, avoiding clustering.</p>
	 *
	 * @param typeHash the hash code of the type
	 * @return a deterministic seed value
	 */
	public long seedFor(int typeHash) {
		long spreadSequence = sequence * GOLDEN_RATIO_PRIME;
		return baseSeed ^ spreadSequence ^ typeHash;
	}

	/**
	 * Creates a new Random instance seeded for the given type hash.
	 *
	 * @param typeHash the hash code of the type
	 * @return a new Random instance with deterministic seed
	 */
	public Random randomFor(int typeHash) {
		return new Random(seedFor(typeHash));
	}

	/**
	 * Returns the scope nested in this one under {@code key}. A child depends on its parent and its key, and on the
	 * order scopes are nested in, so {@code a.nested(x).nested(y)} differs from {@code a.nested(y).nested(x)}.
	 *
	 * @param key what tells the child apart from its siblings
	 * @return the child scope
	 */
	public SeedScope nested(long key) {
		return new SeedScope(mix(mix(baseSeed ^ sequence * GOLDEN_RATIO_PRIME) + key), 0);
	}

	/**
	 * Returns the scope of the node reached through {@code segment} from the node this scope belongs to.
	 *
	 * @param segment the segment leading to the child node
	 * @return the child node's scope
	 */
	public SeedScope nested(Segment segment) {
		return nested(segment.toExpression().hashCode());
	}

	/**
	 * Returns the scope of the node at {@code path} when this is the scope of the root, nesting one scope per
	 * segment.
	 *
	 * @param path the path of the node
	 * @return the node's scope
	 */
	public SeedScope at(PathExpression path) {
		SeedScope scope = this;
		for (int index = 0; index < path.depth(); index++) {
			scope = scope.nested(path.getSegment(index));
		}
		return scope;
	}

	/**
	 * Makes the random of this scope the current random on this thread until the returned activation is closed, so
	 * values drawn meanwhile come from this scope. The random is created once for the activation, and closing the
	 * activation restores the random that was current before. Use try-with-resources to guarantee the restore.
	 *
	 * @return the activation to close when the values of this scope are drawn
	 */
	public Activation activate() {
		Random outer = CURRENT_RANDOM.get();
		Random random = new Random(seedFor(0));
		CURRENT_RANDOM.set(random);
		return new Activation(random, outer);
	}

	/**
	 * Returns the random of the scope running on this thread.
	 *
	 * @return the current random, or null when no scope is running
	 */
	@Nullable
	public static Random currentRandom() {
		return CURRENT_RANDOM.get();
	}

	private static long mix(long value) {
		long mixed = value;
		mixed = (mixed ^ (mixed >>> 30)) * 0xbf58476d1ce4e5b9L;
		mixed = (mixed ^ (mixed >>> 27)) * 0x94d049bb133111ebL;
		return mixed ^ (mixed >>> 31);
	}

	/**
	 * Returns the base seed of this scope.
	 *
	 * @return the base seed
	 */
	public long getBaseSeed() {
		return baseSeed;
	}

	/**
	 * Returns the sequence number of this scope.
	 *
	 * @return the sequence number
	 */
	public long getSequence() {
		return sequence;
	}

	@Override
	public boolean equals(@Nullable Object obj) {
		if (this == obj) {
			return true;
		}
		if (obj == null || getClass() != obj.getClass()) {
			return false;
		}
		SeedScope that = (SeedScope) obj;
		return baseSeed == that.baseSeed && sequence == that.sequence;
	}

	@Override
	public int hashCode() {
		int result = Long.hashCode(baseSeed);
		result = 31 * result + Long.hashCode(sequence);
		return result;
	}

	@Override
	public String toString() {
		return "SeedScope{baseSeed=" + baseSeed + ", sequence=" + sequence + "}";
	}

	/**
	 * A seed scope made current on a thread by {@link #activate()}. Closing it restores the random that was current
	 * before, when its random is still the current one. Safe to close multiple times.
	 */
	public static final class Activation implements AutoCloseable {
		private final Random random;
		private final @Nullable Random outer;
		private boolean closed;

		private Activation(Random random, @Nullable Random outer) {
			this.random = random;
			this.outer = outer;
		}

		@Override
		public void close() {
			if (closed) {
				return;
			}
			closed = true;
			if (CURRENT_RANDOM.get() != random) {
				return;
			}
			if (outer != null) {
				CURRENT_RANDOM.set(outer);
			} else {
				CURRENT_RANDOM.remove();
			}
		}
	}
}
