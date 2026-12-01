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

package com.navercorp.objectfarm.api.node;

import static org.assertj.core.api.BDDAssertions.then;

import org.junit.jupiter.api.Test;

import com.navercorp.objectfarm.api.expression.PathExpression;

class SeedScopeTest {
	private static final SeedScope SAMPLE = new SeedScope(20260925L, 3L);

	@Test
	void scopeOfPathEqualsNestingSegmentBySegment() {
		// given
		PathExpression path = PathExpression.of("$.items[1].labels");
		SeedScope expected = SAMPLE;
		for (int index = 0; index < path.depth(); index++) {
			expected = expected.nested(path.getSegment(index));
		}

		// when
		SeedScope actual = SAMPLE.at(path);

		// then
		then(actual).isEqualTo(expected);
	}

	@Test
	void scopeOfRootIsSampleScope() {
		// when
		SeedScope actual = SAMPLE.at(PathExpression.root());

		// then
		then(actual).isEqualTo(SAMPLE);
	}

	@Test
	void nestingOrderChangesScope() {
		// given
		SeedScope ab = SAMPLE.at(PathExpression.of("$.a.b"));

		// when
		SeedScope ba = SAMPLE.at(PathExpression.of("$.b.a"));

		// then
		then(ba).isNotEqualTo(ab);
	}

	@Test
	void siblingScopesDiffer() {
		// given
		SeedScope first = SAMPLE.at(PathExpression.of("$.items[0]"));

		// when
		SeedScope second = SAMPLE.at(PathExpression.of("$.items[1]"));

		// then
		then(second).isNotEqualTo(first);
	}

	@Test
	void differentSamplesGiveDifferentScopes() {
		// given
		PathExpression path = PathExpression.of("$.items");

		// when
		SeedScope other = new SeedScope(20260925L, 4L).at(path);

		// then
		then(other).isNotEqualTo(SAMPLE.at(path));
	}
}
