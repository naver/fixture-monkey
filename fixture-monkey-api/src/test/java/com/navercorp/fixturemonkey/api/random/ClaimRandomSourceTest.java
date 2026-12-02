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
import static org.assertj.core.api.BDDAssertions.thenThrownBy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;

import net.jqwik.engine.SourceOfRandomness;

class ClaimRandomSourceTest {
	private static final long SEED = 20261202L;
	private static final long OTHER_SEED = 20261205L;
	private static final int CONTINUED_DRAWS = 1000;

	@Test
	void seededIsJqwikClaimRandomSourceWhileJqwikIsPresent() throws Exception {
		// when
		ClaimRandomSource actual = onNewThread(() -> ClaimRandomSource.seeded(SEED));

		// then
		then(actual).isInstanceOf(JqwikClaimRandomSource.class);
	}

	@Test
	void jqwikSeededReplacesJqwikRandomWithSeed() throws Exception {
		// when
		List<Object> actual = onNewThread(() -> {
			ClaimRandomSource source = JqwikClaimRandomSource.seeded(SEED);
			return Arrays.asList(source.random() == SourceOfRandomness.current(), source.random().nextLong());
		});

		// then
		then(actual).containsExactly(true, SourceOfRandomness.newRandom(SEED).nextLong());
	}

	@Test
	void jqwikUnappliedLeavesJqwikRandomAsIs() throws Exception {
		// when
		List<Random> randoms = onNewThread(() -> {
			Random before = SourceOfRandomness.current();
			JqwikClaimRandomSource.unapplied();
			return Arrays.asList(before, SourceOfRandomness.current());
		});

		// then
		then(randoms.get(1)).isSameAs(randoms.get(0));
	}

	@Test
	void jqwikResumeContinuesRandomWhereItWasSuspended() throws Exception {
		// given
		List<Long> withoutSuspension = onNewThread(() -> {
			SourceOfRandomness.create(String.valueOf(SEED));
			drawOfEveryKind(SourceOfRandomness.current());
			return longs(SourceOfRandomness.current(), CONTINUED_DRAWS);
		});

		// when
		List<Long> afterResume = onNewThread(() -> {
			SourceOfRandomness.create(String.valueOf(SEED));
			drawOfEveryKind(SourceOfRandomness.current());
			ClaimRandomSource source = JqwikClaimRandomSource.unapplied();
			source.suspend();
			SourceOfRandomness.create(String.valueOf(OTHER_SEED)).nextLong();
			source.resume();
			return longs(SourceOfRandomness.current(), CONTINUED_DRAWS);
		});

		// then
		then(afterResume).isEqualTo(withoutSuspension);
	}

	@Test
	void jqwikResumeContinuesThroughSuspensionsOneAfterAnother() throws Exception {
		// given
		List<Long> withoutSuspension = onNewThread(() -> {
			SourceOfRandomness.create(String.valueOf(SEED));
			return longs(SourceOfRandomness.current(), 6);
		});

		// when
		List<Long> aroundSuspensions = onNewThread(() -> {
			ClaimRandomSource source = JqwikClaimRandomSource.seeded(SEED);
			List<Long> result = longs(source.random(), 2);
			source.suspend();
			SourceOfRandomness.create(String.valueOf(OTHER_SEED));
			source.resume();
			result.addAll(longs(source.random(), 2));
			source.suspend();
			SourceOfRandomness.create(String.valueOf(OTHER_SEED));
			source.resume();
			result.addAll(longs(source.random(), 2));
			return result;
		});

		// then
		then(aroundSuspensions).isEqualTo(withoutSuspension);
	}

	@Test
	void jqwikResumeWithoutSuspensionLeavesJqwikRandomAsIs() throws Exception {
		// when
		List<Random> randoms = onNewThread(() -> {
			ClaimRandomSource source = JqwikClaimRandomSource.unapplied();
			Random before = SourceOfRandomness.current();
			source.resume();
			return Arrays.asList(before, SourceOfRandomness.current());
		});

		// then
		then(randoms.get(1)).isSameAs(randoms.get(0));
	}

	@Test
	void xorShiftKeepsTheSameRandomThroughSuspension() {
		// given
		ClaimRandomSource source = new XorShiftClaimRandomSource(SEED);
		Random before = source.random();

		// when
		source.suspend();
		source.resume();

		// then
		then(source.random()).isSameAs(before);
	}

	@Test
	void xorShiftDrawsTheSameForTheSameSeed() {
		// when
		List<Long> actual = longs(new XorShiftClaimRandomSource(SEED).random(), 5);

		// then
		then(actual).isEqualTo(longs(new XorShiftClaimRandomSource(SEED).random(), 5));
	}

	@Test
	void xorShiftRejectsZeroSeed() {
		thenThrownBy(() -> new XorShiftClaimRandomSource(0L))
			.isExactlyInstanceOf(IllegalArgumentException.class);
	}

	private static void drawOfEveryKind(Random random) {
		random.nextInt();
		random.nextInt(17);
		random.nextLong();
		random.nextDouble();
		random.nextBoolean();
		random.nextFloat();
		random.nextGaussian();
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
