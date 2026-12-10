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

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;

import net.jqwik.engine.SourceOfRandomness;

import com.navercorp.fixturemonkey.api.engine.EngineUtils;
import com.navercorp.fixturemonkey.api.random.RandomSeeder;

/**
 * Seeds jqwik's current random, {@link SourceOfRandomness#current()}, which jqwik's {@code Arbitrary.sample()} draws
 * from. Does nothing without jqwik-engine.
 */
@API(since = "1.2.0", status = Status.INTERNAL)
public final class JqwikRandomSeeder implements RandomSeeder {
	@Override
	public void seed(long seed) {
		if (EngineUtils.useJqwikEngine()) {
			SourceOfRandomness.create(String.valueOf(seed));
		}
	}
}
