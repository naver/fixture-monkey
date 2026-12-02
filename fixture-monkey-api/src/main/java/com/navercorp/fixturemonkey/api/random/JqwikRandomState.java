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

import net.jqwik.engine.SourceOfRandomness;

/**
 * A state of jqwik's current random, {@link SourceOfRandomness#current()}, captured to put the random back to it later.
 *
 * <p>jqwik keeps one random for each thread and gives no way to read its state or to make a random current again:
 * {@link SourceOfRandomness#create(String)} only makes a new random from a seed. So {@link #capture()} works the
 * state out from one value the random draws, by undoing its {@code nextLong}, and {@link #restore()} makes current
 * a new random that starts from that state, by undoing the {@code mix64} jqwik applies to the seed. Capturing draws
 * that one value, so the random is a draw ahead of the captured state until it is restored.
 *
 * <p>Both follow the private {@code XORShiftRandom} in {@code SourceOfRandomness} of jqwik 1.7.3. When jqwik changes
 * its {@code nextLong} or {@code mix64}, the restored random no longer goes on from the captured state.
 */
final class JqwikRandomState {
	private static final long FIRST_MIX_MULTIPLIER = 0xbf58476d1ce4e5b9L;
	private static final long SECOND_MIX_MULTIPLIER = 0x94d049bb133111ebL;

	private final long state;

	private JqwikRandomState(long state) {
		this.state = state;
	}

	static JqwikRandomState capture() {
		return new JqwikRandomState(undoNextLong(SourceOfRandomness.current().nextLong()));
	}

	void restore() {
		SourceOfRandomness.create(String.valueOf(undoMix64(state)));
	}

	private static long undoNextLong(long drawn) {
		long state = undoXorShiftLeft(drawn, 4);
		state = undoXorShiftRight(state, 35);
		return undoXorShiftLeft(state, 21);
	}

	private static long undoMix64(long mixed) {
		long seed = undoXorShiftRight(mixed, 31);
		seed = undoMultiply(seed, SECOND_MIX_MULTIPLIER);
		seed = undoXorShiftRight(seed, 27);
		seed = undoMultiply(seed, FIRST_MIX_MULTIPLIER);
		return undoXorShiftRight(seed, 30);
	}

	private static long undoXorShiftRight(long shifted, int shift) {
		long value = shifted;
		for (int i = 0; i <= Long.SIZE / shift; i++) {
			value = shifted ^ (value >>> shift);
		}
		return value;
	}

	private static long undoXorShiftLeft(long shifted, int shift) {
		long value = shifted;
		for (int i = 0; i <= Long.SIZE / shift; i++) {
			value = shifted ^ (value << shift);
		}
		return value;
	}

	private static long undoMultiply(long multiplied, long multiplier) {
		long inverse = multiplier;
		for (int i = 0; i < 6; i++) {
			inverse *= 2 - multiplier * inverse;
		}
		return multiplied * inverse;
	}
}
