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

package com.navercorp.fixturemonkey.planner;

import static org.assertj.core.api.BDDAssertions.then;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;

import com.navercorp.fixturemonkey.api.random.SeedClaim;
import com.navercorp.objectfarm.api.node.SeedScope;

class AssemblyPlannerSeedClaimTest {
	private static final long SEED = 20261202L;
	private static final long CLAIM_SEED = 20261203L;
	private static final long OTHER_CLAIM_SEED = 20261204L;

	@Test
	void builderScopesContinueWhereTheyLeftOffWhenClaimCloses() throws Exception {
		// given
		List<SeedScope> withoutClaim = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			AssemblyPlanner planner = new AssemblyPlanner();
			return Arrays.asList(planner.newBuilderScope(), planner.newBuilderScope());
		});

		// when
		List<SeedScope> aroundClaim = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			AssemblyPlanner planner = new AssemblyPlanner();
			SeedScope first = planner.newBuilderScope();
			try (SeedClaim ignored = SeedClaim.establish(CLAIM_SEED)) {
				planner.newBuilderScope();
			}
			return Arrays.asList(first, planner.newBuilderScope());
		});

		// then
		then(aroundClaim).isEqualTo(withoutClaim);
	}

	@Test
	void builderScopesUnderClaimStartFromClaimSeed() throws Exception {
		// given
		SeedScope claimedAlone = onNewThread(() -> {
			try (SeedClaim ignored = SeedClaim.establish(CLAIM_SEED)) {
				return new AssemblyPlanner().newBuilderScope();
			}
		});

		// when
		SeedScope claimedAfterOtherScopes = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			AssemblyPlanner planner = new AssemblyPlanner();
			planner.newBuilderScope();
			try (SeedClaim ignored = SeedClaim.establish(CLAIM_SEED)) {
				return planner.newBuilderScope();
			}
		});

		// then
		then(claimedAfterOtherScopes).isEqualTo(claimedAlone);
	}

	@Test
	void builderScopesContinueThroughNestedClaims() throws Exception {
		// given
		List<SeedScope> withoutClaims = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			AssemblyPlanner planner = new AssemblyPlanner();
			return Arrays.asList(planner.newBuilderScope(), planner.newBuilderScope());
		});
		List<SeedScope> claimAlone = onNewThread(() -> {
			try (SeedClaim ignored = SeedClaim.establish(CLAIM_SEED)) {
				AssemblyPlanner planner = new AssemblyPlanner();
				return Arrays.asList(planner.newBuilderScope(), planner.newBuilderScope());
			}
		});

		// when
		List<List<SeedScope>> nested = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			AssemblyPlanner planner = new AssemblyPlanner();
			List<SeedScope> base = new ArrayList<>(Collections.singletonList(planner.newBuilderScope()));
			List<SeedScope> outer;
			try (SeedClaim ignored = SeedClaim.establish(CLAIM_SEED)) {
				outer = new ArrayList<>(Collections.singletonList(planner.newBuilderScope()));
				try (SeedClaim inner = SeedClaim.establish(OTHER_CLAIM_SEED)) {
					planner.newBuilderScope();
				}
				outer.add(planner.newBuilderScope());
			}
			base.add(planner.newBuilderScope());
			return Arrays.asList(base, outer);
		});

		// then
		then(nested).containsExactly(withoutClaims, claimAlone);
	}

	@Test
	void builderScopesRestartWhenSeedIsAppliedAgain() throws Exception {
		// given
		SeedScope first = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			return new AssemblyPlanner().newBuilderScope();
		});

		// when
		SeedScope afterSeedAppliedAgain = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			AssemblyPlanner planner = new AssemblyPlanner();
			planner.newBuilderScope();
			planner.newBuilderScope();
			SeedClaim.applyBuilderSeed(SEED);
			return planner.newBuilderScope();
		});

		// then
		then(afterSeedAppliedAgain).isEqualTo(first);
	}

	@Test
	void plannersTakeTheirOwnBuilderScopes() throws Exception {
		// when
		List<SeedScope> scopes = onNewThread(() -> {
			SeedClaim.applyBuilderSeed(SEED);
			AssemblyPlanner planner = new AssemblyPlanner();
			AssemblyPlanner otherPlanner = new AssemblyPlanner();
			return Arrays.asList(planner.newBuilderScope(), planner.newBuilderScope(), otherPlanner.newBuilderScope());
		});

		// then
		then(scopes).containsExactly(new SeedScope(SEED, 0), new SeedScope(SEED, 1), new SeedScope(SEED, 0));
	}

	@Test
	void builderScopesOfEachThreadContinueWhenPlannerIsSharedAcrossThreads() throws Exception {
		// given
		AssemblyPlanner planner = new AssemblyPlanner();
		ExecutorService thread = Executors.newSingleThreadExecutor();
		ExecutorService otherThread = Executors.newSingleThreadExecutor();
		List<SeedScope> scopes = new ArrayList<>();
		try {
			// when
			scopes.add(thread.submit(() -> {
				SeedClaim.applyBuilderSeed(SEED);
				return planner.newBuilderScope();
			}).get());
			otherThread.submit(() -> {
				SeedClaim.applyBuilderSeed(CLAIM_SEED);
				return planner.newBuilderScope();
			}).get();
			scopes.add(thread.submit(planner::newBuilderScope).get());
		} finally {
			thread.shutdown();
			otherThread.shutdown();
		}

		// then
		then(scopes).containsExactly(new SeedScope(SEED, 0), new SeedScope(SEED, 1));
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
