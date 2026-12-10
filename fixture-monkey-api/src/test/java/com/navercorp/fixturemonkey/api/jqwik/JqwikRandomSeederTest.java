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

package com.navercorp.fixturemonkey.api.jqwik;

import static org.assertj.core.api.BDDAssertions.then;

import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;

import net.jqwik.engine.SourceOfRandomness;

import com.navercorp.fixturemonkey.api.random.RandomSeeder;

class JqwikRandomSeederTest {
	private static final long SEED = 20261204L;

	@Test
	void seedReplacesJqwikRandomWithSeed() throws Exception {
		// when
		long actual = onNewThread(() -> {
			new JqwikRandomSeeder().seed(SEED);
			return SourceOfRandomness.current().nextLong();
		});

		// then
		then(actual).isEqualTo(SourceOfRandomness.newRandom(SEED).nextLong());
	}

	@Test
	void isLoadedAsRandomSeeder() {
		// when
		List<RandomSeeder> seeders = new ArrayList<>();
		ServiceLoader.load(RandomSeeder.class).forEach(seeders::add);

		// then
		then(seeders).hasAtLeastOneElementOfType(JqwikRandomSeeder.class);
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
