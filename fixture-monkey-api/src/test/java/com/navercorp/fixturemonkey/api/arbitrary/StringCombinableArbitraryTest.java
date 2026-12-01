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

package com.navercorp.fixturemonkey.api.arbitrary;

import static org.assertj.core.api.BDDAssertions.then;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class StringCombinableArbitraryTest {
	@Test
	void withLengthDoesNotChangeStrings() {
		// given
		CombinableArbitrary.strings().withLength(3, 3);

		// when
		List<String> actual = IntStream.range(0, 100)
			.mapToObj(i -> CombinableArbitrary.strings().combined())
			.collect(Collectors.toList());

		// then
		then(actual).anyMatch(it -> it.length() != 3);
	}

	@Test
	void withLength() {
		// when
		List<String> actual = IntStream.range(0, 100)
			.mapToObj(i -> CombinableArbitrary.strings().withLength(2, 4).combined())
			.collect(Collectors.toList());

		// then
		then(actual).allMatch(it -> 2 <= it.length() && it.length() <= 4);
	}
}
