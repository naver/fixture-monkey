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

import org.jspecify.annotations.NonNull;

import net.jqwik.api.Arbitrary;

import com.navercorp.fixturemonkey.api.arbitrary.CombinableArbitrary;

abstract class JqwikCombinableArbitrary<T extends @NonNull Object> implements CombinableArbitrary<T> {
	private final Arbitrary<T> arbitrary;

	JqwikCombinableArbitrary(Arbitrary<T> arbitrary) {
		this.arbitrary = arbitrary;
	}

	@Override
	public final T combined() {
		return ArbitraryUtils.sample(arbitrary);
	}

	@Override
	public final T rawValue() {
		return combined();
	}

	@Override
	public final void clear() {
		// ignored
	}

	@Override
	public final boolean fixed() {
		return false;
	}

	final Arbitrary<T> arbitrary() {
		return arbitrary;
	}
}
