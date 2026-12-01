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

import static org.assertj.core.api.BDDAssertions.then;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;

import net.jqwik.engine.SourceOfRandomness;

class RandomsTest {
	private static final long SEED = 20261202L;
	private static final long OTHER_SEED = 20261203L;

	@Test
	void seedIdChangesWhenSameSeedIsSetAgain() throws Exception {
		// when
		List<Long> ids = onNewThread(() -> {
			Randoms.newGlobalSeed(SEED);
			long first = Randoms.currentSeedId();
			Randoms.newGlobalSeed(SEED);
			return Arrays.asList(first, Randoms.currentSeedId());
		});

		// then
		then(ids.get(1)).isNotEqualTo(ids.get(0));
	}

	@Test
	void seedIdsDifferAcrossThreadsSettingSameSeed() throws Exception {
		// given
		Callable<Long> seedIdAfterSettingSeed = () -> {
			Randoms.newGlobalSeed(SEED);
			return Randoms.currentSeedId();
		};

		// when
		long first = onNewThread(seedIdAfterSettingSeed);
		long second = onNewThread(seedIdAfterSettingSeed);

		// then
		then(second).isNotEqualTo(first);
	}

	@Test
	void seedIdDoesNotChangeWhileDrawing() throws Exception {
		// when
		List<Long> ids = onNewThread(() -> {
			Randoms.newGlobalSeed(SEED);
			long before = Randoms.currentSeedId();
			Randoms.nextInt(100);
			Randoms.nextInt(100);
			return Arrays.asList(before, Randoms.currentSeedId());
		});

		// then
		then(ids.get(1)).isEqualTo(ids.get(0));
	}

	@Test
	void seedIdDoesNotChangeWhenJqwikReplacesItsRandom() throws Exception {
		// when
		List<Long> ids = onNewThread(() -> {
			Randoms.applyBuilderSeed(SEED);
			long before = Randoms.currentSeedId();
			SourceOfRandomness.create(String.valueOf(OTHER_SEED));
			return Arrays.asList(before, Randoms.currentSeedId());
		});

		// then
		then(ids.get(1)).isEqualTo(ids.get(0));
	}

	@Test
	void setSeedChangesSeedAndSeedIdBeforeSeedIsApplied() throws Exception {
		// when
		List<Long> actual = onNewThread(() -> {
			long idBefore = Randoms.currentSeedId();
			Randoms.setSeed(SEED);
			return Arrays.asList(idBefore, Randoms.currentSeedId(), Randoms.currentSeed());
		});

		// then
		then(actual.get(2)).isEqualTo(SEED);
		then(actual.get(1)).isNotEqualTo(actual.get(0));
	}

	@Test
	void setSeedDoesNotChangeAppliedSeed() throws Exception {
		// when
		long actual = onNewThread(() -> {
			Randoms.newGlobalSeed(SEED);
			Randoms.setSeed(OTHER_SEED);
			return Randoms.currentSeed();
		});

		// then
		then(actual).isEqualTo(SEED);
	}

	@Test
	void readingSeedDoesNotReplaceJqwikRandom() throws Exception {
		// when
		List<Random> randoms = onNewThread(() -> {
			Random before = SourceOfRandomness.current();
			Randoms.currentSeed();
			Randoms.currentSeedId();
			return Arrays.asList(before, SourceOfRandomness.current());
		});

		// then
		then(randoms.get(1)).isSameAs(randoms.get(0));
	}

	@Test
	void appliedSeedBecomesJqwikRandom() throws Exception {
		// when
		List<Random> randoms = onNewThread(() -> {
			Random applied = Randoms.newGlobalSeed(SEED);
			return Arrays.asList(applied, SourceOfRandomness.current());
		});

		// then
		then(randoms.get(1)).isSameAs(randoms.get(0));
	}

	private static <T> T onNewThread(Callable<T> task) throws Exception {
		ExecutorService executor = Executors.newSingleThreadExecutor();
		try {
			return executor.submit(task).get();
		} finally {
			executor.shutdown();
		}
	}
}
