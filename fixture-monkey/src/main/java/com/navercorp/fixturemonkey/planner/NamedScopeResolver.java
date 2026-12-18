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

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import com.navercorp.fixturemonkey.api.matcher.NamedMatcher;
import com.navercorp.fixturemonkey.customizer.Scope;
import com.navercorp.fixturemonkey.customizer.ScopeSelector;
import com.navercorp.fixturemonkey.seed.SeedPurpose;
import com.navercorp.objectfarm.api.node.SeedScope;

final class NamedScopeResolver {
	private final Map<List<Scope>, List<List<Scope>>> alternativesByDefinedScopes =
		Collections.synchronizedMap(new IdentityHashMap<>());

	List<Scope> resolve(
		List<Scope> definedScopes,
		List<String> selectedNames,
		Map<String, Integer> weightsByName,
		SeedScope sampleScope
	) {
		List<List<Scope>> alternativesBySelector =
			alternativesByDefinedScopes.computeIfAbsent(definedScopes, NamedScopeResolver::alternativesOf);

		Set<Scope> chosen = Collections.newSetFromMap(new IdentityHashMap<>());
		for (List<Scope> alternatives : alternativesBySelector) {
			if (!anySelected(alternatives, selectedNames)) {
				chosen.add(choose(alternatives, weightsByName, sampleScope));
			}
		}

		List<Scope> resolved = new ArrayList<>(definedScopes.size());
		for (Scope scope : definedScopes) {
			String name = scope.getName();
			if (name == null || chosen.contains(scope) || selectedNames.contains(name)) {
				resolved.add(scope);
			}
		}
		return resolved;
	}

	private static List<List<Scope>> alternativesOf(List<Scope> definedScopes) {
		Map<ScopeSelector, List<Scope>> alternativesBySelector = new LinkedHashMap<>();
		for (Scope scope : definedScopes) {
			if (scope.getName() != null) {
				alternativesBySelector.computeIfAbsent(scope.getSelector(), it -> new ArrayList<>()).add(scope);
			}
		}
		return new ArrayList<>(alternativesBySelector.values());
	}

	private static boolean anySelected(List<Scope> alternatives, List<String> selectedNames) {
		for (Scope alternative : alternatives) {
			String name = alternative.getName();
			if (name != null && selectedNames.contains(name)) {
				return true;
			}
		}
		return false;
	}

	private static Scope choose(List<Scope> alternatives, Map<String, Integer> weightsByName, SeedScope sampleScope) {
		int lowestPriority = Integer.MAX_VALUE;
		for (Scope alternative : alternatives) {
			lowestPriority = Math.min(lowestPriority, alternative.getPriority());
		}
		List<Scope> candidates = new ArrayList<>(alternatives.size());
		for (Scope alternative : alternatives) {
			if (alternative.getPriority() == lowestPriority) {
				candidates.add(alternative);
			}
		}
		if (candidates.size() == 1) {
			return candidates.get(0);
		}
		int selectorHash = candidates.get(0).getSelector().toExpression().hashCode();
		Random random = SeedPurpose.NAMED_SCOPE.scopeIn(sampleScope).randomFor(selectorHash);
		return pickByWeight(candidates, weightsByName, random);
	}

	static Scope pickByWeight(List<Scope> candidates, Map<String, Integer> weightsByName, Random random) {
		long totalWeight = 0;
		for (Scope candidate : candidates) {
			totalWeight += weightOf(candidate, weightsByName);
		}
		long point = Math.floorMod(random.nextLong(), totalWeight);
		for (Scope candidate : candidates) {
			point -= weightOf(candidate, weightsByName);
			if (point < 0) {
				return candidate;
			}
		}
		return candidates.get(candidates.size() - 1);
	}

	private static int weightOf(Scope candidate, Map<String, Integer> weightsByName) {
		String name = candidate.getName();
		return name != null
			? weightsByName.getOrDefault(name, NamedMatcher.DEFAULT_WEIGHT)
			: NamedMatcher.DEFAULT_WEIGHT;
	}
}
