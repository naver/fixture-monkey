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

/**
 * A faster but not thread safe implementation of {@linkplain java.util.Random}.
 * It also has a period of 2^n - 1 and better statistical randomness.
 * <p>
 * See for details: https://www.javamex.com/tutorials/random_numbers/xorshift.shtml
 *
 * <p>
 * For further performance improvements within jqwik, consider to override:
 * <ul>
 *     <li>nextDouble()</li>
 *     <li>nextBytes(int)</li>
 * </ul>
 */
final class XorShiftRandom extends Random {
	private long seed;

	XorShiftRandom(long seed) {
		if (seed == 0L) {
			throw new IllegalArgumentException("0L is not an allowed seed value");
		}
		this.seed = seed;
	}

	@Override
	protected int next(int nbits) {
		long value = nextLong();
		value &= ((1L << nbits) - 1);
		return (int)value;
	}

	/**
	 * Will never generate 0L
	 */
	@Override
	public long nextLong() {
		long value = this.seed;
		value ^= (value << 21);
		value ^= (value >>> 35);
		value ^= (value << 4);
		this.seed = value;
		return value;
	}
}
