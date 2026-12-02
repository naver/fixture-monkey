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

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;

/**
 * Seeds the random a generation engine keeps for each thread, such as jqwik's current random, so that what the
 * engine draws when it is called directly follows the seed of the thread.
 *
 * <p>Fixture Monkey hands the random of the {@link SeedClaim} in use to the engine for each value it generates, so
 * what it generates does not depend on the random the engine keeps. That random is what the engine draws from when it
 * is called directly, such as jqwik's {@code Arbitrary.sample()}. A seeder is called on the thread whose seed changes:
 * with the seed when a builder seed is applied or a claim is established, and with a new seed of the claim the thread
 * returns to when a claim closes. So what the engine draws after a claim closes depends only on the claim the thread
 * returns to, not on what was drawn before or inside the claim that closed.
 *
 * <p>Seeders are loaded with {@link java.util.ServiceLoader}, and every seeder found is called. List an
 * implementation in {@code META-INF/services/com.navercorp.fixturemonkey.api.random.RandomSeeder}.
 */
@API(since = "1.2.0", status = Status.EXPERIMENTAL)
public interface RandomSeeder {
	/**
	 * Seeds the random the engine keeps for the current thread.
	 *
	 * @param seed the seed to start the engine's random from
	 */
	void seed(long seed);
}
