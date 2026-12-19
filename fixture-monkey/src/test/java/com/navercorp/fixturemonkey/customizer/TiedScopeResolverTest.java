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


package com.navercorp.fixturemonkey.customizer;

import static org.assertj.core.api.BDDAssertions.then;

import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;

class TiedScopeResolverTest {
	@Test
	void tiedScopeIsPickedInProportionToItsWeight() {
		// given
		int[] weights = {1, 3};

		// when
		List<Integer> actual = IntStream.range(0, 4)
			.mapToObj(point -> TiedScopeResolver.indexByWeight(weights, randomOf(point)))
			.collect(Collectors.toList());

		// then
		then(actual).containsExactly(0, 1, 1, 1);
	}

	@Test
	void tiedScopesOfSameWeightArePickedByIndexDrawn() {
		// given
		int[] weights = {1, 1, 1};

		// when
		List<Integer> actual = IntStream.range(0, 3)
			.mapToObj(index -> TiedScopeResolver.indexByWeight(weights, randomOf(index)))
			.collect(Collectors.toList());

		// then
		then(actual).containsExactly(0, 1, 2);
	}

	@Test
	void tiedScopesWhoseWeightsSumBeyondIntAreStillPickedByWeight() {
		// given
		int[] weights = {Integer.MAX_VALUE, Integer.MAX_VALUE};

		// when
		List<Integer> actual = LongStream.of(Integer.MAX_VALUE - 1L, Integer.MAX_VALUE)
			.mapToObj(point -> TiedScopeResolver.indexByWeight(weights, randomOf(point)))
			.collect(Collectors.toList());

		// then
		then(actual).containsExactly(0, 1);
	}

	private static Random randomOf(long point) {
		return new Random() {
			@Override
			public int nextInt(int bound) {
				return (int)Math.floorMod(point, (long)bound);
			}

			@Override
			public long nextLong() {
				return point;
			}
		};
	}
}
