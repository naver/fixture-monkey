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

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;
import org.jspecify.annotations.Nullable;

import com.navercorp.fixturemonkey.seed.SeedPurpose;
import com.navercorp.objectfarm.api.node.SeedScope;

/**
 * Picks one of the defined scopes of the same priority that select the same node, none of them selected by name, so
 * only the picked one applies there. The pick is drawn from the seed scope of the node, each scope with a chance of
 * its weight over the sum of the weights of the scopes it is picked among, so the same seed picks the same scope at
 * the same node, and nodes are picked for on their own.
 * <p>
 * The scopes of the same priority not selected by name that select a node are tied there; the one picked <em>wins
 * the tie</em>, and a scope tied with no other always does. A scope the sampled builder selected by name is never
 * tied, since it outranks every scope not selected. See {@link ScopeChain} for how this decides where a scope
 * applies.
 */
@API(since = "1.2.6", status = Status.EXPERIMENTAL)
public final class TiedScopeResolver {
	private static final TiedScopeResolver NONE = new TiedScopeResolver(Collections.emptyMap(), SeedScope.DEFAULT);

	private final Map<ScopeSelector, TiedGroup> groupBySelector;
	private final SeedScope sampleScope;

	private TiedScopeResolver(Map<ScopeSelector, TiedGroup> groupBySelector, SeedScope sampleScope) {
		this.groupBySelector = groupBySelector;
		this.sampleScope = sampleScope;
	}

	/**
	 * Returns the resolver for scopes no two of which are tied, so every scope selects what its selector selects.
	 *
	 * @return the resolver without any tie
	 */
	public static TiedScopeResolver none() {
		return NONE;
	}

	/**
	 * Returns the resolver of the ties among the defined scopes of {@code scopeSet}: the scopes of the same priority
	 * not selected by name are tied wherever they select the same node.
	 *
	 * @param scopeSet    the scopes of a sample
	 * @param sampleScope the seed scope of the sample
	 * @return the resolver
	 */
	public static TiedScopeResolver of(ScopeSet scopeSet, SeedScope sampleScope) {
		Map<Integer, TiedGroup> groupByPriority = new LinkedHashMap<>();
		Map<ScopeSelector, TiedGroup> groupBySelector = new IdentityHashMap<>();
		for (Scope scope : scopeSet.getDefinedScopes()) {
			if (!scopeSet.isTied(scope)) {
				continue;
			}
			TiedGroup group = groupByPriority.computeIfAbsent(scope.getPriority(), TiedGroup::new);
			group.scopes.add(new TiedScope(scope.getSelector(), scopeSet.getWeight(scope)));
			groupBySelector.put(scope.getSelector(), group);
		}
		if (groupBySelector.isEmpty()) {
			return NONE;
		}
		return new TiedScopeResolver(groupBySelector, sampleScope);
	}

	/**
	 * Returns whether {@code selector} wins the tie at the node at {@code depth}: true when no scope of its priority
	 * is tied with it, otherwise whether it is the one picked among the tied scopes that select the node. The pick
	 * depends only on the node, so every scope of the tie gets the same answer without it being kept. Whether the
	 * scope selects the node itself is not considered; {@link ScopeChain#selectsAndWinsTie(ScopeSelector, int)} asks
	 * both.
	 *
	 * @param selector the selector of the scope
	 * @param depth    the depth of the node
	 * @param chain    the chain the node is on
	 * @return true when the scope wins the tie there
	 */
	boolean winsTie(ScopeSelector selector, int depth, ScopeChain chain) {
		TiedGroup group = groupBySelector.get(selector);
		if (group == null) {
			return true;
		}
		return pick(group, depth, chain) == selector;
	}

	private @Nullable ScopeSelector pick(TiedGroup group, int depth, ScopeChain chain) {
		List<TiedScope> selecting = new ArrayList<>(group.scopes.size());
		for (TiedScope tied : group.scopes) {
			if (chain.selects(tied.selector, depth)) {
				selecting.add(tied);
			}
		}
		if (selecting.size() < 2) {
			return selecting.isEmpty() ? null : selecting.get(0).selector;
		}
		SeedScope tiedScope = SeedPurpose.TIED_SCOPE.scopeIn(chain.seedScopeAt(sampleScope, depth));
		Random random = tiedScope.randomFor(group.priority);
		int[] weights = new int[selecting.size()];
		for (int i = 0; i < weights.length; i++) {
			weights[i] = selecting.get(i).weight;
		}
		return selecting.get(indexByWeight(weights, random)).selector;
	}

	static int indexByWeight(int[] weights, Random random) {
		long totalWeight = 0;
		for (int weight : weights) {
			totalWeight += weight;
		}
		long point = totalWeight <= Integer.MAX_VALUE
			? random.nextInt((int)totalWeight)
			: Math.floorMod(random.nextLong(), totalWeight);
		for (int i = 0; i < weights.length; i++) {
			point -= weights[i];
			if (point < 0) {
				return i;
			}
		}
		return weights.length - 1;
	}

	private static final class TiedGroup {
		private final int priority;
		private final List<TiedScope> scopes = new ArrayList<>();

		private TiedGroup(int priority) {
			this.priority = priority;
		}
	}

	private static final class TiedScope {
		private final ScopeSelector selector;
		private final int weight;

		private TiedScope(ScopeSelector selector, int weight) {
			this.selector = selector;
			this.weight = weight;
		}
	}
}
