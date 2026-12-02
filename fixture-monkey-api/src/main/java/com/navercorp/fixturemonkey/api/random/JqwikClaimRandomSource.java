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

import org.jspecify.annotations.Nullable;

import net.jqwik.engine.SourceOfRandomness;

final class JqwikClaimRandomSource implements ClaimRandomSource {
	private @Nullable JqwikRandomState stateAtSuspension;

	private JqwikClaimRandomSource() {
	}

	static JqwikClaimRandomSource seeded(long seed) {
		SourceOfRandomness.create(String.valueOf(seed));
		return new JqwikClaimRandomSource();
	}

	static JqwikClaimRandomSource unapplied() {
		return new JqwikClaimRandomSource();
	}

	@Override
	public Random random() {
		return SourceOfRandomness.current();
	}

	@Override
	public void suspend() {
		stateAtSuspension = JqwikRandomState.capture();
	}

	@Override
	public void resume() {
		JqwikRandomState state = stateAtSuspension;
		if (state == null) {
			return;
		}
		state.restore();
		stateAtSuspension = null;
	}
}
