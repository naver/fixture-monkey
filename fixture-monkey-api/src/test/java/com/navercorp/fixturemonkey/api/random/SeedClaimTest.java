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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

import net.jqwik.api.Arbitraries;
import net.jqwik.engine.SourceOfRandomness;

import com.navercorp.objectfarm.api.node.SeedScope;

class SeedClaimTest {
	private static final long SEED = 20261202L;
	private static final long OUTER_SEED = 20261203L;
	private static final long INNER_SEED = 20261204L;
	private static final long OTHER_SEED = 20261205L;

	@Test
	void currentStaysTheSameClaimUntilSeedIsApplied() throws Exception {
		// when
		List<SeedClaim> claims = onNewThread(() -> Arrays.asList(SeedClaim.current(), SeedClaim.current()));

		// then
		then(claims.get(1)).isSameAs(claims.get(0));
	}

	@Test
	void applyingBuilderSeedMakesItTheCurrentSeed() throws Exception {
		// when
		List<Object> actual = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			return Arrays.asList(SeedClaim.current().seed(), SeedClaim.isActive());
		});

		// then
		then(actual).containsExactly(SEED, false);
	}

	@Test
	void applyingSameBuilderSeedAgainGivesNewClaim() throws Exception {
		// when
		List<SeedClaim> claims = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			SeedClaim first = SeedClaim.current();
			SeedClaim.applyBuilderSeed(SEED);
			return Arrays.asList(first, SeedClaim.current());
		});

		// then
		then(claims.get(1)).isNotSameAs(claims.get(0));
		then(claims.get(1).seed()).isEqualTo(claims.get(0).seed());
	}

	@Test
	void builderSeedIsIgnoredWhileClaimIsActive() throws Exception {
		// when
		long actual = onNewThread(() -> {
			try (SeedClaim ignored = SeedClaim.establish(OUTER_SEED)) {
				SeedClaim.applyBuilderSeed(SEED);
				return SeedClaim.current().seed();
			}
		});

		// then
		then(actual).isEqualTo(OUTER_SEED);
	}

	@Test
	void builderSeedAppliesAgainAfterClaimsClose() throws Exception {
		// when
		long actual = onNewThread(() -> {
			SeedClaim.establish(OUTER_SEED).close();
			SeedClaim.applyBuilderSeed(SEED);
			return SeedClaim.current().seed();
		});

		// then
		then(actual).isEqualTo(SEED);
	}

	@Test
	void isActiveOnlyWhileClaimIsOpen() throws Exception {
		// when
		List<Boolean> actual = onNewThread(() -> {
			boolean before = SeedClaim.isActive();
			SeedClaim claim = SeedClaim.establish(OUTER_SEED);
			boolean during = SeedClaim.isActive();
			claim.close();
			return Arrays.asList(before, during, SeedClaim.isActive());
		});

		// then
		then(actual).containsExactly(false, true, false);
	}

	@Test
	void closingNestedClaimReturnsToOuterClaim() throws Exception {
		// when
		List<Object> actual = onNewThread(() -> {
			SeedClaim outer = SeedClaim.establish(OUTER_SEED);
			SeedClaim.establish(INNER_SEED).close();
			List<Object> result = Arrays.asList(SeedClaim.current().seed(), SeedClaim.isActive());
			outer.close();
			return result;
		});

		// then
		then(actual).containsExactly(OUTER_SEED, true);
	}

	@Test
	void closingClaimReturnsToTheSameClaimAsBefore() throws Exception {
		// when
		List<SeedClaim> claims = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			SeedClaim before = SeedClaim.current();
			SeedClaim.establish(OUTER_SEED).close();
			return Arrays.asList(before, SeedClaim.current());
		});

		// then
		then(claims.get(1)).isSameAs(claims.get(0));
	}

	@Test
	void closingLastClaimReturnsToSeedBeforeClaims() throws Exception {
		// when
		List<Object> actual = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			SeedClaim outer = SeedClaim.establish(OUTER_SEED);
			SeedClaim.establish(INNER_SEED).close();
			outer.close();
			return Arrays.asList(SeedClaim.current().seed(), SeedClaim.isActive());
		});

		// then
		then(actual).containsExactly(SEED, false);
	}

	@Test
	void closingClaimsOutOfOrderReturnsToSeedBeforeThem() throws Exception {
		// when
		List<Object> actual = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			SeedClaim outer = SeedClaim.establish(OUTER_SEED);
			SeedClaim inner = SeedClaim.establish(INNER_SEED);
			outer.close();
			inner.close();
			return Arrays.asList(SeedClaim.current().seed(), SeedClaim.isActive());
		});

		// then
		then(actual).containsExactly(SEED, false);
	}

	@Test
	void closingClaimUnderTopKeepsTopInUse() throws Exception {
		// when
		List<Object> actual = onNewThread(() -> {
			SeedClaim outer = SeedClaim.establish(OUTER_SEED);
			SeedClaim inner = SeedClaim.establish(INNER_SEED);
			outer.close();
			List<Object> result = Arrays.asList(SeedClaim.current() == inner, SeedClaim.isActive());
			inner.close();
			return result;
		});

		// then
		then(actual).containsExactly(true, true);
	}

	@Test
	void closingClaimTwiceDoesNotCloseClaimUnderIt() throws Exception {
		// when
		List<Object> actual = onNewThread(() -> {
			SeedClaim outer = SeedClaim.establish(OUTER_SEED);
			SeedClaim inner = SeedClaim.establish(INNER_SEED);
			inner.close();
			inner.close();
			List<Object> result = Arrays.asList(SeedClaim.current() == outer, SeedClaim.isActive());
			outer.close();
			return result;
		});

		// then
		then(actual).containsExactly(true, true);
	}

	@Test
	void claimOfOneThreadIsNotActiveOnAnother() throws Exception {
		// when
		boolean activeOnOtherThread = onNewThread(() -> {
			try (SeedClaim ignored = SeedClaim.establish(OUTER_SEED)) {
				return onNewThread(SeedClaim::isActive);
			}
		});

		// then
		then(activeOnOtherThread).isFalse();
	}

	@Test
	void nextScopeTakesSequenceFromZeroWithClaimSeed() throws Exception {
		// given
		Object owner = new Object();

		// when
		List<SeedScope> scopes = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			return Arrays.asList(SeedClaim.current().nextScope(owner), SeedClaim.current().nextScope(owner));
		});

		// then
		then(scopes).containsExactly(new SeedScope(SEED, 0), new SeedScope(SEED, 1));
	}

	@Test
	void ownersTakeTheirOwnSequences() throws Exception {
		// given
		Object owner = new Object();
		Object otherOwner = new Object();

		// when
		List<SeedScope> scopes = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			return Arrays.asList(SeedClaim.current().nextScope(owner), SeedClaim.current().nextScope(otherOwner));
		});

		// then
		then(scopes).containsExactly(new SeedScope(SEED, 0), new SeedScope(SEED, 0));
	}

	@Test
	void scopeAtIsTheScopeOfClaimSeed() throws Exception {
		// when
		SeedScope actual = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			return SeedClaim.current().scopeAt(3);
		});

		// then
		then(actual).isEqualTo(new SeedScope(SEED, 3));
	}

	@Test
	void scopesUnderClaimStartFromClaimSeed() throws Exception {
		// given
		Object owner = new Object();

		// when
		SeedScope actual = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			SeedClaim.current().nextScope(owner);
			try (SeedClaim claim = SeedClaim.establish(OUTER_SEED)) {
				return claim.nextScope(owner);
			}
		});

		// then
		then(actual).isEqualTo(new SeedScope(OUTER_SEED, 0));
	}

	@Test
	void scopesContinueWhereTheyLeftOffWhenClaimCloses() throws Exception {
		// given
		Object owner = new Object();

		// when
		List<SeedScope> scopes = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			SeedScope first = SeedClaim.current().nextScope(owner);
			try (SeedClaim claim = SeedClaim.establish(OUTER_SEED)) {
				claim.nextScope(owner);
			}
			return Arrays.asList(first, SeedClaim.current().nextScope(owner));
		});

		// then
		then(scopes).containsExactly(new SeedScope(SEED, 0), new SeedScope(SEED, 1));
	}

	@Test
	void scopesContinueThroughNestedClaims() throws Exception {
		// given
		Object owner = new Object();

		// when
		List<SeedScope> scopes = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			List<SeedScope> result = new ArrayList<>();
			result.add(SeedClaim.current().nextScope(owner));
			try (SeedClaim outer = SeedClaim.establish(OUTER_SEED)) {
				result.add(outer.nextScope(owner));
				try (SeedClaim inner = SeedClaim.establish(INNER_SEED)) {
					inner.nextScope(owner);
				}
				result.add(SeedClaim.current().nextScope(owner));
			}
			result.add(SeedClaim.current().nextScope(owner));
			return result;
		});

		// then
		then(scopes).containsExactly(
			new SeedScope(SEED, 0),
			new SeedScope(OUTER_SEED, 0),
			new SeedScope(OUTER_SEED, 1),
			new SeedScope(SEED, 1)
		);
	}

	@Test
	void scopesRestartWhenSeedIsAppliedAgain() throws Exception {
		// given
		Object owner = new Object();

		// when
		SeedScope actual = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			SeedClaim.current().nextScope(owner);
			SeedClaim.current().nextScope(owner);
			SeedClaim.applyBuilderSeed(SEED);
			return SeedClaim.current().nextScope(owner);
		});

		// then
		then(actual).isEqualTo(new SeedScope(SEED, 0));
	}

	@Test
	void scopesDoNotRestartWhenJqwikReplacesItsRandom() throws Exception {
		// given
		Object owner = new Object();

		// when
		SeedScope actual = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			SeedClaim.current().nextScope(owner);
			SourceOfRandomness.create(String.valueOf(OTHER_SEED));
			return SeedClaim.current().nextScope(owner);
		});

		// then
		then(actual).isEqualTo(new SeedScope(SEED, 1));
	}

	@Test
	void drawsContinueWhereTheyLeftOffWhenClaimCloses() throws Exception {
		// given
		List<Integer> withoutClaim = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			return draws(4, () -> SeedClaim.current().nextInt(Integer.MAX_VALUE));
		});

		// when
		List<Integer> aroundClaim = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			List<Integer> result = draws(2, () -> SeedClaim.current().nextInt(Integer.MAX_VALUE));
			try (SeedClaim ignored = SeedClaim.establish(INNER_SEED)) {
				draws(3, () -> SeedClaim.current().nextInt(Integer.MAX_VALUE));
			}
			result.addAll(draws(2, () -> SeedClaim.current().nextInt(Integer.MAX_VALUE)));
			return result;
		});

		// then
		then(aroundClaim).isEqualTo(withoutClaim);
	}

	@Test
	void drawsContinueThroughNestedClaims() throws Exception {
		// given
		List<Long> baseAlone = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			return draws(2, () -> SeedClaim.current().random().nextLong());
		});
		List<Long> outerAlone = onNewThread(() -> {
			try (SeedClaim ignored = SeedClaim.establish(OUTER_SEED)) {
				return draws(2, () -> SeedClaim.current().random().nextLong());
			}
		});

		// when
		List<List<Long>> nested = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			List<Long> base = draws(1, () -> SeedClaim.current().random().nextLong());
			List<Long> outer;
			try (SeedClaim ignored = SeedClaim.establish(OUTER_SEED)) {
				outer = draws(1, () -> SeedClaim.current().random().nextLong());
				try (SeedClaim inner = SeedClaim.establish(INNER_SEED)) {
					draws(3, () -> SeedClaim.current().random().nextLong());
				}
				outer.addAll(draws(1, () -> SeedClaim.current().random().nextLong()));
			}
			base.addAll(draws(1, () -> SeedClaim.current().random().nextLong()));
			return Arrays.asList(base, outer);
		});

		// then
		then(nested).containsExactly(baseAlone, outerAlone);
	}

	@Test
	void drawsUnderClaimStartFromClaimSeed() throws Exception {
		// given
		List<Long> appliedAsBuilderSeed = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(OUTER_SEED);
			return draws(3, () -> SeedClaim.current().random().nextLong());
		});

		// when
		List<Long> underClaim = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			draws(2, () -> SeedClaim.current().random().nextLong());
			try (SeedClaim ignored = SeedClaim.establish(OUTER_SEED)) {
				return draws(3, () -> SeedClaim.current().random().nextLong());
			}
		});

		// then
		then(underClaim).isEqualTo(appliedAsBuilderSeed);
	}

	@Test
	void jqwikSamplesAfterClaimClosesDependOnlyOnClaimReturnedTo() throws Exception {
		// given
		List<Integer> withNothingDrawnAround = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			SeedClaim.establish(INNER_SEED).close();
			return draws(2, () -> Arbitraries.integers().sample());
		});

		// when
		List<Integer> afterDrawsAround = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			draws(2, () -> Arbitraries.integers().sample());
			try (SeedClaim ignored = SeedClaim.establish(INNER_SEED)) {
				SourceOfRandomness.current().nextLong();
			}
			return draws(2, () -> Arbitraries.integers().sample());
		});

		// then
		then(afterDrawsAround).isEqualTo(withNothingDrawnAround);
	}

	@Test
	void jqwikRandomReplacedInsideClaimDoesNotChangeWhatComesAfter() throws Exception {
		// given
		List<Long> withNothingReplaced = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			SeedClaim.establish(INNER_SEED).close();
			return draws(2, () -> SourceOfRandomness.current().nextLong());
		});

		// when
		List<Long> afterReplacedInside = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			draws(2, () -> SourceOfRandomness.current().nextLong());
			try (SeedClaim ignored = SeedClaim.establish(INNER_SEED)) {
				SourceOfRandomness.create(String.valueOf(OTHER_SEED));
				draws(3, () -> SourceOfRandomness.current().nextLong());
			}
			return draws(2, () -> SourceOfRandomness.current().nextLong());
		});

		// then
		then(afterReplacedInside).isEqualTo(withNothingReplaced);
	}

	@Test
	void jqwikRandomReplacedBeforeClaimFollowsClaimReturnedToAfterClaimCloses() throws Exception {
		// given
		List<Long> withNothingReplaced = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			SeedClaim.establish(INNER_SEED).close();
			return draws(2, () -> SourceOfRandomness.current().nextLong());
		});

		// when
		List<Long> afterReplacedBefore = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			SourceOfRandomness.create(String.valueOf(OTHER_SEED));
			draws(2, () -> SourceOfRandomness.current().nextLong());
			try (SeedClaim ignored = SeedClaim.establish(INNER_SEED)) {
				draws(3, () -> SourceOfRandomness.current().nextLong());
			}
			return draws(2, () -> SourceOfRandomness.current().nextLong());
		});

		// then
		then(afterReplacedBefore).isEqualTo(withNothingReplaced);
	}

	@Test
	void jqwikRandomIsSeededDifferentlyEachTimeThreadReturnsToClaim() throws Exception {
		// when
		List<List<Long>> afterEachReturn = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			SeedClaim.establish(INNER_SEED).close();
			List<Long> first = draws(2, () -> SourceOfRandomness.current().nextLong());
			SeedClaim.establish(INNER_SEED).close();
			List<Long> second = draws(2, () -> SourceOfRandomness.current().nextLong());
			return Arrays.asList(first, second);
		});

		// then
		then(afterEachReturn.get(1)).isNotEqualTo(afterEachReturn.get(0));
	}

	@Test
	void readingClaimDoesNotReplaceJqwikRandom() throws Exception {
		// given
		Object owner = new Object();

		// when
		List<Random> randoms = onNewThread(() -> {
			Random before = SourceOfRandomness.current();
			SeedClaim claim = SeedClaim.current();
			claim.seed();
			claim.scopeAt(0);
			claim.nextScope(owner);
			return Arrays.asList(before, SourceOfRandomness.current());
		});

		// then
		then(randoms.get(1)).isSameAs(randoms.get(0));
	}

	@Test
	void applyingBuilderSeedSeedsJqwikRandom() throws Exception {
		// when
		long actual = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			return SourceOfRandomness.current().nextLong();
		});

		// then
		then(actual).isEqualTo(SourceOfRandomness.newRandom(SEED).nextLong());
	}

	@Test
	void establishingClaimSeedsJqwikRandom() throws Exception {
		// when
		long actual = onNewThread(() -> {
			try (SeedClaim ignored = SeedClaim.establish(OUTER_SEED)) {
				return SourceOfRandomness.current().nextLong();
			}
		});

		// then
		then(actual).isEqualTo(SourceOfRandomness.newRandom(OUTER_SEED).nextLong());
	}

	@Test
	void randomInsideSeedScopeIsScopeRandom() throws Exception {
		// when
		boolean isScopeRandom = onNewThread(() -> {
			try (SeedScope.Activation ignored = new SeedScope(SEED, 0).activate()) {
				return SeedClaim.current().random() == SeedScope.currentRandom();
			}
		});

		// then
		then(isScopeRandom).isTrue();
	}

	@Test
	void drawsOutsideSeedScopeDoNotAdvanceJqwikRandom() throws Exception {
		// given
		List<Long> withoutClaimDraws = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			return draws(2, () -> SourceOfRandomness.current().nextLong());
		});

		// when
		List<Long> afterClaimDraws = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			draws(3, () -> SeedClaim.current().random().nextLong());
			return draws(2, () -> SourceOfRandomness.current().nextLong());
		});

		// then
		then(afterClaimDraws).isEqualTo(withoutClaimDraws);
	}

	private static <T> List<T> draws(int count, Supplier<T> draw) {
		List<T> result = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			result.add(draw.get());
		}
		return result;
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
