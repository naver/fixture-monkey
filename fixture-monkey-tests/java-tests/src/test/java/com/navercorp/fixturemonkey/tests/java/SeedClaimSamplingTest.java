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

package com.navercorp.fixturemonkey.tests.java;

import static org.assertj.core.api.BDDAssertions.then;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;

import lombok.Data;

import com.navercorp.fixturemonkey.FixtureMonkey;
import com.navercorp.fixturemonkey.api.random.SeedClaim;

class SeedClaimSamplingTest {
	private static final long SEED = 20261202L;
	private static final long CLAIM_SEED = 20261203L;
	private static final long OTHER_CLAIM_SEED = 20261204L;
	private static final long OTHER_SEED = 20261205L;

	@Test
	void samplesContinueWhereTheyLeftOffWhenClaimCloses() throws Exception {
		// given
		List<Basket> withoutClaim = onNewThread(() -> {
			FixtureMonkey fixtureMonkey = newFixtureMonkey();
			return Arrays.asList(fixtureMonkey.giveMeOne(Basket.class), fixtureMonkey.giveMeOne(Basket.class));
		});

		// when
		List<Basket> aroundClaim = onNewThread(() -> {
			FixtureMonkey fixtureMonkey = newFixtureMonkey();
			Basket first = fixtureMonkey.giveMeOne(Basket.class);
			try (SeedClaim ignored = SeedClaim.establish(CLAIM_SEED)) {
				fixtureMonkey.giveMeOne(Basket.class);
			}
			return Arrays.asList(first, fixtureMonkey.giveMeOne(Basket.class));
		});

		// then
		then(aroundClaim).isEqualTo(withoutClaim);
	}

	@Test
	void samplesContinueThroughNestedClaims() throws Exception {
		// given
		List<Basket> withoutClaims = onNewThread(() -> {
			FixtureMonkey fixtureMonkey = newFixtureMonkey();
			return Arrays.asList(fixtureMonkey.giveMeOne(Basket.class), fixtureMonkey.giveMeOne(Basket.class));
		});

		// when
		List<Basket> aroundClaims = onNewThread(() -> {
			FixtureMonkey fixtureMonkey = newFixtureMonkey();
			Basket first = fixtureMonkey.giveMeOne(Basket.class);
			try (SeedClaim ignored = SeedClaim.establish(CLAIM_SEED)) {
				fixtureMonkey.giveMeOne(Basket.class);
				try (SeedClaim inner = SeedClaim.establish(OTHER_CLAIM_SEED)) {
					fixtureMonkey.giveMeOne(Basket.class);
				}
				fixtureMonkey.giveMeOne(Basket.class);
			}
			return Arrays.asList(first, fixtureMonkey.giveMeOne(Basket.class));
		});

		// then
		then(aroundClaims).isEqualTo(withoutClaims);
	}

	@Test
	void samplesUnderClaimStartFromClaimSeed() throws Exception {
		// given
		Basket claimAlone = onNewThread(() -> {
			try (SeedClaim ignored = SeedClaim.establish(CLAIM_SEED)) {
				return newFixtureMonkey().giveMeOne(Basket.class);
			}
		});

		// when
		Basket claimAfterOtherSamples = onNewThread(() -> {
			FixtureMonkey fixtureMonkey = newFixtureMonkey();
			fixtureMonkey.giveMeOne(Basket.class);
			try (SeedClaim ignored = SeedClaim.establish(CLAIM_SEED)) {
				return fixtureMonkey.giveMeOne(Basket.class);
			}
		});

		// then
		then(claimAfterOtherSamples).isEqualTo(claimAlone);
	}

	@Test
	void fixtureMonkeysBuiltOnSameThreadSampleFromTheirOwnSeeds() throws Exception {
		// given
		List<Basket> eachAlone = Arrays.asList(
			onNewThread(() -> newFixtureMonkey(SEED).giveMeOne(Basket.class)),
			onNewThread(() -> newFixtureMonkey(OTHER_SEED).giveMeOne(Basket.class))
		);

		// when
		List<Basket> builtOnSameThread = onNewThread(() -> {
			FixtureMonkey fixtureMonkey = newFixtureMonkey(SEED);
			FixtureMonkey otherFixtureMonkey = newFixtureMonkey(OTHER_SEED);
			return Arrays.asList(
				fixtureMonkey.giveMeOne(Basket.class),
				otherFixtureMonkey.giveMeOne(Basket.class)
			);
		});

		// then
		then(builtOnSameThread).isEqualTo(eachAlone);
	}

	@Test
	void samplesDoNotChangeWhenOtherFixtureMonkeyIsBuilt() throws Exception {
		// given
		List<Basket> alone = onNewThread(() -> {
			FixtureMonkey fixtureMonkey = newFixtureMonkey(SEED);
			return Arrays.asList(fixtureMonkey.giveMeOne(Basket.class), fixtureMonkey.giveMeOne(Basket.class));
		});

		// when
		List<Basket> aroundOtherBuild = onNewThread(() -> {
			FixtureMonkey fixtureMonkey = newFixtureMonkey(SEED);
			Basket first = fixtureMonkey.giveMeOne(Basket.class);
			newFixtureMonkey(OTHER_SEED);
			return Arrays.asList(first, fixtureMonkey.giveMeOne(Basket.class));
		});

		// then
		then(aroundOtherBuild).isEqualTo(alone);
	}

	@Test
	void samplesOnThreadOtherThanBuildThreadStartFromSeed() throws Exception {
		// given
		Basket onBuildThread = onNewThread(() -> newFixtureMonkey(SEED).giveMeOne(Basket.class));
		FixtureMonkey fixtureMonkey = onNewThread(() -> newFixtureMonkey(SEED));

		// when
		Basket onOtherThread = onNewThread(() -> fixtureMonkey.giveMeOne(Basket.class));

		// then
		then(onOtherThread).isEqualTo(onBuildThread);
	}

	@Test
	void fixtureMonkeysWithDifferentSeedsSampleDifferentlyUnderClaim() throws Exception {
		// when
		List<Basket> underClaim = onNewThread(() -> {
			FixtureMonkey fixtureMonkey = newFixtureMonkey(SEED);
			FixtureMonkey otherFixtureMonkey = newFixtureMonkey(OTHER_SEED);
			try (SeedClaim ignored = SeedClaim.establish(CLAIM_SEED)) {
				return Arrays.asList(
					fixtureMonkey.giveMeOne(Basket.class),
					otherFixtureMonkey.giveMeOne(Basket.class)
				);
			}
		});

		// then
		then(underClaim.get(0)).isNotEqualTo(underClaim.get(1));
	}

	@Test
	void fixedSizesDoNotChangeWhenOtherFixtureMonkeyIsBuilt() throws Exception {
		// given
		List<Integer> alone = onNewThread(() -> fixedSizesOf(newFixtureMonkey(SEED)));

		// when
		List<Integer> afterOtherBuild = onNewThread(() -> {
			FixtureMonkey fixtureMonkey = newFixtureMonkey(SEED);
			newFixtureMonkey(OTHER_SEED);
			return fixedSizesOf(fixtureMonkey);
		});

		// then
		then(afterOtherBuild).isEqualTo(alone);
	}

	private static FixtureMonkey newFixtureMonkey() {
		return FixtureMonkey.builder().seed(SEED).defaultNotNull(true).build();
	}

	private static FixtureMonkey newFixtureMonkey(long seed) {
		return FixtureMonkey.builder().seed(seed).defaultNotNull(true).build();
	}

	private static List<Integer> fixedSizesOf(FixtureMonkey fixtureMonkey) {
		Basket basket = fixtureMonkey.giveMeBuilder(Basket.class).fixed().sample();
		return Arrays.asList(basket.getItems().size(), basket.getStock().size());
	}

	private static <T> T onNewThread(Callable<T> task) throws Exception {
		ExecutorService executor = Executors.newSingleThreadExecutor();
		try {
			return executor.submit(task).get();
		} finally {
			executor.shutdown();
		}
	}

	@Data
	public static class Basket {
		private String owner;
		private int count;
		private List<String> items;
		private Map<String, Integer> stock;
	}
}
