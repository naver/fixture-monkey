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

package com.navercorp.fixturemonkey.seed;

import java.util.concurrent.atomic.AtomicLong;

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;
import org.jspecify.annotations.Nullable;

import com.navercorp.fixturemonkey.api.random.SeedClaim;
import com.navercorp.objectfarm.api.node.SeedScope;

/**
 * The source of the seed scopes of a {@code FixtureMonkey}, handing out the scopes of the builders it creates one by
 * one and the scope the unspecified container sizes of its {@code fixed()} builders draw from.
 * <p>
 * A {@code FixtureMonkey} given a seed draws from its own seed and counts its builders on each thread from {@code 0},
 * so what it generates depends neither on the thread it runs on nor on the other {@code FixtureMonkey}s built on that
 * thread. While a seed claim is active on the thread, such as the one of a {@code @Seed} annotation, it draws from the
 * claim instead, with its own seed nested in, so {@code FixtureMonkey}s given different seeds still differ under the
 * same claim. A {@code FixtureMonkey} without a seed draws from the seed claim in use on the thread.
 */
@API(since = "1.2.6", status = Status.INTERNAL)
public final class MonkeySeedScopeSource {
	private final @Nullable Long seed;
	private final Object owner = new Object();
	private final ThreadLocal<@Nullable AtomicLong> builderSequences = new ThreadLocal<>();

	private MonkeySeedScopeSource(@Nullable Long seed) {
		this.seed = seed;
	}

	/**
	 * Returns the source of the seed scopes of a {@code FixtureMonkey} given a seed.
	 *
	 * @param seed the seed the {@code FixtureMonkey} is given
	 * @return the source drawing from the seed
	 */
	public static MonkeySeedScopeSource of(long seed) {
		return new MonkeySeedScopeSource(seed);
	}

	/**
	 * Returns the source of the seed scopes of a {@code FixtureMonkey} without a seed, drawing from the seed claim in
	 * use on each thread.
	 *
	 * @return the source drawing from the seed claim of each thread
	 */
	public static MonkeySeedScopeSource ofThread() {
		return new MonkeySeedScopeSource(null);
	}

	/**
	 * Returns the scope of the next builder the {@code FixtureMonkey} creates on the current thread.
	 *
	 * @return the next builder scope
	 */
	public SeedScope nextBuilder() {
		Long ownSeed = seed;
		if (ownSeed == null) {
			return SeedClaim.current().nextScope(owner);
		}
		if (SeedClaim.isActive()) {
			return SeedClaim.current().nextScope(owner).nested(ownSeed);
		}
		AtomicLong builderSequence = builderSequences.get();
		if (builderSequence == null) {
			builderSequence = new AtomicLong();
			builderSequences.set(builderSequence);
		}
		return new SeedScope(ownSeed, builderSequence.getAndIncrement());
	}

	/**
	 * Returns the scope the sizes of the containers whose size is not specified draw from in a {@code fixed()}
	 * builder: the same for every builder and sample, so every such container of a type gets the same size.
	 *
	 * @return the scope of the unspecified container sizes of fixed builders
	 */
	public SeedScope fixedUnspecifiedSizes() {
		Long ownSeed = seed;
		if (ownSeed == null) {
			return SeedClaim.current().scopeAt(0);
		}
		if (SeedClaim.isActive()) {
			return SeedClaim.current().scopeAt(0).nested(ownSeed);
		}
		return new SeedScope(ownSeed, 0);
	}
}
