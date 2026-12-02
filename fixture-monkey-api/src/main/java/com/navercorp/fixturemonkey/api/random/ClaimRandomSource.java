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

import java.util.Random;

import com.navercorp.fixturemonkey.api.engine.EngineUtils;

interface ClaimRandomSource {
	Random random();

	void suspend();

	void resume();

	static ClaimRandomSource seeded(long seed) {
		return EngineUtils.useJqwikEngine() ? JqwikClaimRandomSource.seeded(seed) : new XorShiftClaimRandomSource(seed);
	}

	static ClaimRandomSource unapplied(long seed) {
		return EngineUtils.useJqwikEngine() ? JqwikClaimRandomSource.unapplied() : new XorShiftClaimRandomSource(seed);
	}
}
