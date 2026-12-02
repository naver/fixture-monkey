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
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;

import net.jqwik.engine.SourceOfRandomness;

class JqwikRandomStateTest {
	private static final long SEED = 20261204L;
	private static final long OTHER_SEED = 20261205L;
	private static final int CONTINUED_DRAWS = 1000;

	@Test
	void restoreContinuesJqwikRandomFromTheCapturedState() throws Exception {
		// given
		List<Long> withoutCapture = onNewThread(() -> {
			SourceOfRandomness.create(String.valueOf(SEED));
			drawOfEveryKind(SourceOfRandomness.current());
			return longs(SourceOfRandomness.current(), CONTINUED_DRAWS);
		});

		// when
		List<Long> afterRestore = onNewThread(() -> {
			SourceOfRandomness.create(String.valueOf(SEED));
			drawOfEveryKind(SourceOfRandomness.current());
			JqwikRandomState captured = JqwikRandomState.capture();
			SourceOfRandomness.create(String.valueOf(OTHER_SEED)).nextLong();
			captured.restore();
			return longs(SourceOfRandomness.current(), CONTINUED_DRAWS);
		});

		// then
		then(afterRestore).isEqualTo(withoutCapture);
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
