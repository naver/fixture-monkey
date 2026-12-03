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
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;
import org.jspecify.annotations.Nullable;

import com.navercorp.fixturemonkey.api.instantiator.InstantiatorProcessResult;

/**
 * The scopes that apply to one sample: the root scope and the defined scopes, sorted by precedence. Each scope knows
 * only what it declared; which scope's {@code instantiate(...)} applies where is decided here, since it takes
 * comparing the scopes, and planning and assembly both ask here so they follow the same declaration.
 * <p>
 * The defined scopes are ranked by {@link ScopeRankResolver}s in order: a scope of a lower rank takes precedence, and
 * the scopes equal by every resolver share a rank, so they are tied where they select the same node (see
 * {@link TiedScopeResolver}). The root scope ranks {@link #ROOT_RANK}, above every defined scope. A rank is a position
 * among the scopes of the sample, so it moves when other scopes come or go; the tie key of a scope depends only on
 * what the resolvers resolve for it, so the scopes of a tie are picked among the same way whatever other scopes there
 * are.
 */
@API(since = "1.2.0", status = Status.EXPERIMENTAL)
public final class ScopeSet {
	/**
	 * The rank of the root scope, above every defined scope.
	 */
	public static final int ROOT_RANK = Integer.MIN_VALUE;

	/**
	 * What the sampled builder declared: its path directives in declared order and its instantiate() declarations.
	 */
	private final Scope rootScope;

	/**
	 * The defined scopes that apply, the one with the lowest precedence first: a higher rank first, and the earlier
	 * declared one first at the same rank.
	 */
	private final List<Scope> definedScopes;
	private final Map<Scope, Integer> rankByScope;
	private final Map<Scope, Integer> tieKeyByScope;
	private final Set<Integer> tiedRanks;
	private final Map<Class<?>, InstantiatorProcessResult> globalInstantiators;
	private final Map<Class<?>, DirectivePrecedence> globalInstantiatorPrecedenceByType;
	private final List<Scope> scopesDeclaringAtNodes;
	private final Map<Scope, DirectivePrecedence> precedenceByScope = new IdentityHashMap<>();
	private final Map<Scope, Map<Class<?>, Map<Class<?>, InstantiatorProcessResult>>> scopedInstantiatorsByScope =
		new IdentityHashMap<>();

	/**
	 * Returns the scopes of a sample, its defined scopes ranked by {@code rankResolvers} in order.
	 *
	 * @param rootScope     what the sampled builder declared
	 * @param definedScopes the defined scopes of the sample
	 * @param rankResolvers the resolvers the defined scopes are ranked by, the one deciding first at the head
	 */
	public ScopeSet(Scope rootScope, List<Scope> definedScopes, List<ScopeRankResolver> rankResolvers) {
		this.rootScope = rootScope;
		Map<Scope, Integer> rankByScope = new IdentityHashMap<>();
		Map<Scope, Integer> tieKeyByScope = new IdentityHashMap<>();
		rank(definedScopes, rankResolvers, rankByScope, tieKeyByScope);
		this.rankByScope = rankByScope;
		this.tieKeyByScope = tieKeyByScope;
		List<Scope> lowestPrecedenceFirst = new ArrayList<>(definedScopes);
		lowestPrecedenceFirst.sort(Comparator.comparingInt((Scope scope) -> lookUp(rankByScope, scope)).reversed());
		this.definedScopes = lowestPrecedenceFirst;
		this.tiedRanks = tiedRanks(rankByScope);

		Map<Class<?>, InstantiatorProcessResult> global = new HashMap<>();
		Map<Class<?>, DirectivePrecedence> globalPrecedenceByType = new HashMap<>();
		List<Scope> declaringAtNodes = new ArrayList<>();
		for (Scope scope : lowestPrecedenceFirst) {
			DirectivePrecedence precedence =
				DirectivePrecedence.definedScope(lookUp(rankByScope, scope), precedenceByScope.size());
			precedenceByScope.put(scope, precedence);
			boolean declaresAtNodes = false;
			for (Map.Entry<Class<?>, InstantiatorProcessResult> declared : scope.getInstantiators().entrySet()) {
				Class<?> type = declared.getKey();
				if (declaredByRoot(type)) {
					continue;
				}
				if (declaresForEveryNode(scope, type)) {
					global.put(type, declared.getValue());
					globalPrecedenceByType.put(type, precedence);
				} else {
					declaresAtNodes = true;
				}
			}
			if (declaresAtNodes) {
				declaringAtNodes.add(scope);
			}
		}
		global.putAll(rootScope.getInstantiators());
		this.globalInstantiators = Collections.unmodifiableMap(global);
		this.globalInstantiatorPrecedenceByType = globalPrecedenceByType;
		this.scopesDeclaringAtNodes = Collections.unmodifiableList(declaringAtNodes);
	}

	public Scope getRootScope() {
		return rootScope;
	}

	/**
	 * Returns the defined scopes, the one with the lowest precedence first.
	 */
	public List<Scope> getDefinedScopes() {
		return definedScopes;
	}

	/**
	 * Returns the rank of a defined scope; a lower rank takes precedence, and the scopes equal by every
	 * {@link ScopeRankResolver} share one.
	 *
	 * @param scope a defined scope of this set
	 * @return the rank
	 */
	public int rankOf(Scope scope) {
		return lookUp(rankByScope, scope);
	}

	/**
	 * Returns the key the scopes tied with {@code scope} are picked among by: the same for every scope of its rank,
	 * and depending only on what the {@link ScopeRankResolver}s resolve for it.
	 *
	 * @param scope a defined scope of this set
	 * @return the tie key
	 */
	public int tieKeyOf(Scope scope) {
		return lookUp(tieKeyByScope, scope);
	}

	/**
	 * Returns the instantiators that apply to every instance of their type: the root scope's, over the ones a defined
	 * scope declared for every node of a type it selects. A defined scope of the same rank as another is not among
	 * them, since where it applies is decided at each node by the tie.
	 */
	public Map<Class<?>, InstantiatorProcessResult> getGlobalInstantiators() {
		return globalInstantiators;
	}

	/**
	 * Returns whether a defined scope declared an instantiator that applies only inside the nodes it selects.
	 */
	public boolean hasScopedInstantiators() {
		return !scopesDeclaringAtNodes.isEmpty();
	}

	/**
	 * Returns the instantiators an instance of {@code type} builds with when a defined scope selecting a node on its
	 * chain declared one for it and outranks the others by {@link DirectivePrecedence}; of the scopes of the same
	 * rank selecting the same node, only the one picked there applies. A scope declaring one for every node of
	 * {@code type} competes from the instance's own node. The same declaration always gives the same instance.
	 *
	 * @param type  the type of the instance
	 * @param chain the nodes from the outermost ancestor down to the instance's own node
	 * @return the declaring scope's instantiators over the global ones, or null when the global instantiators apply
	 */
	public @Nullable Map<Class<?>, InstantiatorProcessResult> scopedInstantiatorsAt(Class<?> type, ScopeChain chain) {
		Scope best = null;
		DirectivePrecedence bestPrecedence = globalInstantiatorPrecedenceByType.get(type);
		int bestDepth = chain.depth();
		for (Scope scope : scopesDeclaringAtNodes) {
			if (!declaresAtNodes(scope, type)) {
				continue;
			}
			DirectivePrecedence precedence = precedenceByScope.get(scope);
			if (precedence == null) {
				throw new IllegalStateException(
					"No precedence for a defined scope declaring an instantiator: " + scope.getSelector().toExpression()
				);
			}
			int fromDepth = scope.getSelector().selectsEveryNodeOf(type) ? chain.depth() : 0;
			for (int depth = fromDepth; depth <= chain.depth(); depth++) {
				if (chain.selectsAndWinsTie(scope.getSelector(), depth)) {
					if (bestPrecedence == null || precedence.outranks(depth, bestPrecedence, bestDepth)) {
						best = scope;
						bestPrecedence = precedence;
						bestDepth = depth;
					}
					break;
				}
			}
		}
		return best != null ? scopedInstantiatorsOf(best, type) : null;
	}

	/**
	 * Returns the instantiators an instance of {@code type} builds with where it sits.
	 */
	public Map<Class<?>, InstantiatorProcessResult> instantiatorsAt(Class<?> type, ScopeChain chain) {
		Map<Class<?>, InstantiatorProcessResult> scoped = scopedInstantiatorsAt(type, chain);
		return scoped != null ? scoped : globalInstantiators;
	}

	private boolean declaredByRoot(Class<?> type) {
		return rootScope.getInstantiators().containsKey(type);
	}

	private boolean declaresAtNodes(Scope scope, Class<?> type) {
		return scope.getInstantiators().containsKey(type)
			&& !declaredByRoot(type)
			&& !declaresForEveryNode(scope, type);
	}

	private boolean declaresForEveryNode(Scope scope, Class<?> type) {
		return scope.getSelector().selectsEveryNodeOf(type) && !tiedRanks.contains(rankOf(scope));
	}

	private static Set<Integer> tiedRanks(Map<Scope, Integer> rankByScope) {
		Set<Integer> ranks = new HashSet<>();
		Set<Integer> tied = new HashSet<>();
		for (int rank : rankByScope.values()) {
			if (!ranks.add(rank)) {
				tied.add(rank);
			}
		}
		return tied;
	}

	private Map<Class<?>, InstantiatorProcessResult> scopedInstantiatorsOf(Scope scope, Class<?> type) {
		return scopedInstantiatorsByScope
			.computeIfAbsent(scope, it -> new HashMap<>())
			.computeIfAbsent(type, it -> {
				Map<Class<?>, InstantiatorProcessResult> scoped = new HashMap<>(globalInstantiators);
				InstantiatorProcessResult declared = scope.getInstantiators().get(type);
				if (declared != null) {
					scoped.put(type, declared);
				}
				return Collections.unmodifiableMap(scoped);
			});
	}

	private static void rank(
		List<Scope> definedScopes,
		List<ScopeRankResolver> rankResolvers,
		Map<Scope, Integer> rankByScope,
		Map<Scope, Integer> tieKeyByScope
	) {
		List<KeyedScope> highestFirst = new ArrayList<>(definedScopes.size());
		for (Scope scope : definedScopes) {
			int[] keys = new int[rankResolvers.size()];
			for (int i = 0; i < keys.length; i++) {
				keys[i] = rankResolvers.get(i).resolve(scope);
			}
			highestFirst.add(new KeyedScope(scope, keys));
		}
		highestFirst.sort((left, right) -> compareKeys(left.keys, right.keys));

		int rank = -1;
		int[] previousKeys = null;
		for (KeyedScope keyed : highestFirst) {
			if (previousKeys == null || compareKeys(previousKeys, keyed.keys) != 0) {
				rank++;
				previousKeys = keyed.keys;
			}
			rankByScope.put(keyed.scope, rank);
			tieKeyByScope.put(keyed.scope, tieKeyOf(keyed.keys));
		}
	}

	private static int lookUp(Map<Scope, Integer> valueByScope, Scope scope) {
		Integer value = valueByScope.get(scope);
		if (value == null) {
			throw new IllegalArgumentException(
				"Not a defined scope of this set: " + scope.getSelector().toExpression()
			);
		}
		return value;
	}

	private static int compareKeys(int[] left, int[] right) {
		for (int i = 0; i < left.length; i++) {
			if (left[i] != right[i]) {
				return Integer.compare(left[i], right[i]);
			}
		}
		return 0;
	}

	private static int tieKeyOf(int[] keys) {
		int tieKey = keys.length == 0 ? 0 : keys[0];
		for (int i = 1; i < keys.length; i++) {
			tieKey = 31 * tieKey + keys[i];
		}
		return tieKey;
	}

	private static final class KeyedScope {
		private final Scope scope;
		private final int[] keys;

		private KeyedScope(Scope scope, int[] keys) {
			this.scope = scope;
			this.keys = keys;
		}
	}
}
