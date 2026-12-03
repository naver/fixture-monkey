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

import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class ScopeSetTest {
	private static final List<ScopeRankResolver> BY_PRIORITY = Collections.singletonList(ScopeRankResolver.PRIORITY);

	@Test
	void scopeOfLowerPriorityNumberRanksHigher() {
		// given
		Scope lower = scope(2);
		Scope higher = scope(1);

		// when
		ScopeSet actual = scopeSet(Arrays.asList(lower, higher), BY_PRIORITY);

		// then
		then(actual.rankOf(higher)).isLessThan(actual.rankOf(lower));
	}

	@Test
	void scopesOfSamePriorityRankTheSame() {
		// given
		Scope first = scope(3);
		Scope second = scope(3);

		// when
		ScopeSet actual = scopeSet(Arrays.asList(first, second), BY_PRIORITY);

		// then
		then(actual.rankOf(first)).isEqualTo(actual.rankOf(second));
		then(actual.tieKeyOf(first)).isEqualTo(actual.tieKeyOf(second));
	}

	@Test
	void laterRankResolverDecidesOnlyBetweenScopesEqualByEarlierOnes() {
		// given
		Scope first = scope(2);
		Scope second = scope(1);
		Scope third = scope(0);
		Map<Scope, Integer> earlierKeys = new IdentityHashMap<>();
		earlierKeys.put(first, 0);
		earlierKeys.put(second, 0);
		earlierKeys.put(third, 1);
		ScopeRankResolver earlier = earlierKeys::get;

		// when
		ScopeSet actual = scopeSet(
			Arrays.asList(first, second, third),
			Arrays.asList(earlier, ScopeRankResolver.PRIORITY)
		);

		// then
		then(actual.rankOf(second)).isLessThan(actual.rankOf(first));
		then(actual.rankOf(first)).isLessThan(actual.rankOf(third));
	}

	@Test
	void tieKeyDoesNotDependOnOtherScopes() {
		// given
		Scope tied = scope(5);
		Scope other = scope(1);

		// when
		ScopeSet alone = scopeSet(Collections.singletonList(tied), BY_PRIORITY);
		ScopeSet withOther = scopeSet(Arrays.asList(tied, other), BY_PRIORITY);

		// then
		then(withOther.tieKeyOf(tied)).isEqualTo(alone.tieKeyOf(tied));
	}

	@Test
	void ordersDefinedScopesByItsRankResolversLowestRankFirst() {
		// given
		Scope first = scope(1);
		Scope second = scope(2);
		Map<Scope, Integer> earlierKeys = new IdentityHashMap<>();
		earlierKeys.put(first, 1);
		earlierKeys.put(second, 0);
		ScopeRankResolver earlier = earlierKeys::get;

		// when
		ScopeSet actual = scopeSet(Arrays.asList(first, second), Arrays.asList(earlier, ScopeRankResolver.PRIORITY));

		// then
		then(actual.getDefinedScopes()).containsExactly(first, second);
	}

	private static ScopeSet scopeSet(List<Scope> definedScopes, List<ScopeRankResolver> rankResolvers) {
		return new ScopeSet(Scope.root(Collections.emptyList(), Collections.emptyMap()), definedScopes, rankResolvers);
	}

	private static Scope scope(int priority) {
		return new Scope(ScopeSelector.of(property -> true), priority, Collections.emptyList(), Collections.emptyMap());
	}
}
