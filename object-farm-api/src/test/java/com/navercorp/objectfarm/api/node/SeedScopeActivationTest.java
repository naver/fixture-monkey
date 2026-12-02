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

package com.navercorp.objectfarm.api.node;

import static org.assertj.core.api.BDDAssertions.then;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;

class SeedScopeActivationTest {
	private static final SeedScope SCOPE = new SeedScope(20261202L, 3L);
	private static final SeedScope OTHER_SCOPE = new SeedScope(20261203L, 0L);

	@Test
	void activatingMakesRandomOfScopeCurrent() throws Exception {
		// when
		List<Long> drawn = onNewThread(() -> {
			try (SeedScope.Activation ignored = SCOPE.activate()) {
				return longs(SeedScope.currentRandom(), 3);
			}
		});

		// then
		then(drawn).isEqualTo(longs(new Random(SCOPE.seedFor(0)), 3));
	}

	@Test
	void noRandomIsCurrentAfterActivationCloses() throws Exception {
		// when
		Random actual = onNewThread(() -> {
			SCOPE.activate().close();
			return SeedScope.currentRandom();
		});

		// then
		then(actual).isNull();
	}

	@Test
	void closingNestedActivationRestoresOuterRandom() throws Exception {
		// when
		List<Random> randoms = onNewThread(() -> {
			try (SeedScope.Activation ignored = SCOPE.activate()) {
				Random outer = SeedScope.currentRandom();
				OTHER_SCOPE.activate().close();
				return Arrays.asList(outer, SeedScope.currentRandom());
			}
		});

		// then
		then(randoms.get(1)).isSameAs(randoms.get(0));
	}

	@Test
	void outerDrawsContinueAfterNestedActivationCloses() throws Exception {
		// when
		List<Long> drawn = onNewThread(() -> {
			try (SeedScope.Activation ignored = SCOPE.activate()) {
				List<Long> result = longs(SeedScope.currentRandom(), 2);
				try (SeedScope.Activation nested = OTHER_SCOPE.activate()) {
					longs(SeedScope.currentRandom(), 3);
				}
				result.addAll(longs(SeedScope.currentRandom(), 2));
				return result;
			}
		});

		// then
		then(drawn).isEqualTo(longs(new Random(SCOPE.seedFor(0)), 4));
	}

	@Test
	void eachActivationDrawsFromTheStartOfItsScope() throws Exception {
		// when
		List<Long> firstDraws = onNewThread(() -> {
			List<Long> result = new ArrayList<>();
			for (int i = 0; i < 2; i++) {
				try (SeedScope.Activation ignored = SCOPE.activate()) {
					result.add(SeedScope.currentRandom().nextLong());
				}
			}
			return result;
		});

		// then
		then(firstDraws.get(1)).isEqualTo(firstDraws.get(0));
	}

	@Test
	void closingActivationTwiceDoesNotRestoreTwice() throws Exception {
		// when
		List<Random> randoms = onNewThread(() -> {
			try (SeedScope.Activation ignored = SCOPE.activate()) {
				Random outer = SeedScope.currentRandom();
				SeedScope.Activation nested = OTHER_SCOPE.activate();
				nested.close();
				nested.close();
				return Arrays.asList(outer, SeedScope.currentRandom());
			}
		});

		// then
		then(randoms.get(1)).isSameAs(randoms.get(0));
	}

	@Test
	void closingActivationThatIsNotCurrentLeavesCurrentRandomAsIs() throws Exception {
		// when
		List<Random> randoms = onNewThread(() -> {
			SeedScope.Activation outer = SCOPE.activate();
			try (SeedScope.Activation ignored = OTHER_SCOPE.activate()) {
				Random nested = SeedScope.currentRandom();
				outer.close();
				return Arrays.asList(nested, SeedScope.currentRandom());
			}
		});

		// then
		then(randoms.get(1)).isSameAs(randoms.get(0));
	}

	@Test
	void activationOfOneThreadIsNotCurrentOnAnother() throws Exception {
		// when
		Random onOtherThread = onNewThread(() -> {
			try (SeedScope.Activation ignored = SCOPE.activate()) {
				return onNewThread(SeedScope::currentRandom);
			}
		});

		// then
		then(onOtherThread).isNull();
	}

	private static List<Long> longs(Random random, int count) {
		List<Long> result = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			result.add(random.nextLong());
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
