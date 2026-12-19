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

package com.navercorp.fixturemonkey.planner;

import static org.assertj.core.api.BDDAssertions.then;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.navercorp.fixturemonkey.api.matcher.AssignableTypeMatcher;
import com.navercorp.fixturemonkey.customizer.Scope;
import com.navercorp.fixturemonkey.customizer.ScopeSelector;
import com.navercorp.fixturemonkey.customizer.ScopeSet;

class NamedScopeResolverTest {
	private static final ScopeSelector ORDER = ScopeSelector.of(new AssignableTypeMatcher(Order.class));

	@Test
	void alternativesWithLowestPriorityNumberAreKeptWhenNoneIsSelected() {
		// given
		NamedScopeResolver sut = new NamedScopeResolver();

		// when
		List<Scope> actual = sut.resolve(
			Arrays.asList(named("delivered", 1), named("cancelled", 1), named("returned", 2)),
			Collections.emptyList()
		);

		// then
		then(actual).extracting(Scope::getName).containsExactly("delivered", "cancelled");
	}

	@Test
	void laterSelectedAlternativeTakesHigherSelectionOrder() {
		// given
		NamedScopeResolver sut = new NamedScopeResolver();

		List<String> selectedNames = Arrays.asList("cancelled", "delivered");

		// when
		List<Scope> actual = sut.resolve(
			Arrays.asList(named("delivered"), named("cancelled"), named("returned")),
			selectedNames
		);

		// then
		ScopeSet scopeSet = scopeSetOf(actual, selectedNames);
		then(actual).extracting(Scope::getName).containsExactly("delivered", "cancelled");
		then(actual).extracting(scopeSet::getSelectionOrder).containsExactly(2, 1);
	}

	@Test
	void selectedAlternativeKeepsItsPriority() {
		// given
		Scope registered = new Scope(ORDER, -100, Collections.emptyList(), Collections.emptyMap());
		NamedScopeResolver sut = new NamedScopeResolver();

		List<String> selectedNames = Collections.singletonList("delivered");

		// when
		List<Scope> actual = sut.resolve(
			Arrays.asList(registered, named("delivered")),
			selectedNames
		);

		// then
		ScopeSet scopeSet = scopeSetOf(actual, selectedNames);
		then(actual.get(1).getPriority()).isEqualTo(Integer.MAX_VALUE);
		then(scopeSet.getSelectionOrder(actual.get(1))).isEqualTo(1);
		then(scopeSet.getSelectionOrder(actual.get(0))).isZero();
	}

	@Test
	void onlySelectedAlternativeIsMarkedSelected() {
		// given
		NamedScopeResolver sut = new NamedScopeResolver();
		List<Scope> scopes = Arrays.asList(named("delivered"), named("cancelled"));

		List<String> selectedNames = Collections.singletonList("cancelled");

		// when
		List<Scope> selected = sut.resolve(scopes, selectedNames);
		List<Scope> chosen = sut.resolve(scopes, Collections.emptyList());

		// then
		then(scopeSetOf(selected, selectedNames).getSelectionOrder(selected.get(0))).isPositive();
		then(scopeSetOf(chosen, Collections.emptyList()).getSelectionOrder(chosen.get(0))).isZero();
	}

	@Test
	void scopeWithoutNameIsKept() {
		// given
		Scope unnamed = new Scope(ORDER, Integer.MAX_VALUE, Collections.emptyList(), Collections.emptyMap());
		NamedScopeResolver sut = new NamedScopeResolver();

		// when
		List<Scope> actual = sut.resolve(
			Arrays.asList(unnamed, named("delivered"), named("cancelled")),
			Collections.singletonList("cancelled")
		);

		// then
		then(actual).extracting(Scope::getName).containsExactly(null, "cancelled");
	}

	private static Scope named(String name) {
		return named(name, Integer.MAX_VALUE);
	}

	private static Scope named(String name, int priority) {
		return new Scope(ORDER, priority, Collections.emptyList(), Collections.emptyMap(), name);
	}

	private static ScopeSet scopeSetOf(List<Scope> definedScopes, List<String> selectedNames) {
		return new ScopeSet(
			Scope.root(Collections.emptyList(), Collections.emptyMap()),
			definedScopes,
			selectedNames,
			Collections.emptyMap()
		);
	}

	static class Order {
	}
}
