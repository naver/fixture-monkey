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
 * Picks one of the defined scopes of the same rank that select the same node, so only the picked one applies
 * there. The pick is drawn from the seed scope of the node, so the same seed picks the same scope at the same node,
 * and nodes are picked for on their own.
 * <p>
 * The scopes of the same rank that select a node are tied there; the one picked <em>wins the tie</em>, and a
 * scope tied with no other always does. See {@link ScopeChain} for how this decides where a scope applies.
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
	 * Returns the resolver of the ties among the defined scopes of {@code scopeSet}: scopes of the same rank are tied
	 * wherever they select the same node, and the scopes of a tie are picked among by their tie key.
	 *
	 * @param scopeSet    the scopes of a sample
	 * @param sampleScope the seed scope of the sample
	 * @return the resolver
	 */
	public static TiedScopeResolver of(ScopeSet scopeSet, SeedScope sampleScope) {
		Map<Integer, List<Scope>> scopesByRank = new LinkedHashMap<>();
		for (Scope scope : scopeSet.getDefinedScopes()) {
			scopesByRank.computeIfAbsent(scopeSet.rankOf(scope), it -> new ArrayList<>()).add(scope);
		}
		Map<ScopeSelector, TiedGroup> groupBySelector = new IdentityHashMap<>();
		for (List<Scope> sameRank : scopesByRank.values()) {
			if (sameRank.size() < 2) {
				continue;
			}
			List<ScopeSelector> selectors = new ArrayList<>(sameRank.size());
			for (Scope scope : sameRank) {
				selectors.add(scope.getSelector());
			}
			TiedGroup group = new TiedGroup(scopeSet.tieKeyOf(sameRank.get(0)), selectors);
			for (ScopeSelector selector : selectors) {
				groupBySelector.put(selector, group);
			}
		}
		if (groupBySelector.isEmpty()) {
			return NONE;
		}
		return new TiedScopeResolver(groupBySelector, sampleScope);
	}

	/**
	 * Returns whether {@code selector} wins the tie at the node at {@code depth}: true when no scope of its rank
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
		List<ScopeSelector> selecting = new ArrayList<>(group.selectors.size());
		for (ScopeSelector tied : group.selectors) {
			if (chain.selects(tied, depth)) {
				selecting.add(tied);
			}
		}
		if (selecting.size() < 2) {
			return selecting.isEmpty() ? null : selecting.get(0);
		}
		SeedScope tiedScope = SeedPurpose.TIED_SCOPE.scopeIn(chain.seedScopeAt(sampleScope, depth));
		Random random = tiedScope.randomFor(group.tieKey);
		return selecting.get(random.nextInt(selecting.size()));
	}

	private static final class TiedGroup {
		private final int tieKey;
		private final List<ScopeSelector> selectors;

		private TiedGroup(int tieKey, List<ScopeSelector> selectors) {
			this.tieKey = tieKey;
			this.selectors = selectors;
		}
	}
}
