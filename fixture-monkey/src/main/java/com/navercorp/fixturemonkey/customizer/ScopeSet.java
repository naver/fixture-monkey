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
import com.navercorp.fixturemonkey.api.matcher.NamedMatcher;

/**
 * The scopes that apply to one sample: the root scope and the defined scopes, sorted by precedence. Each scope knows
 * only what it declared; which scope's {@code instantiate(...)} applies where is decided here, since it takes
 * comparing the scopes, and planning and assembly both ask here so they follow the same declaration.
 */
@API(since = "1.2.0", status = Status.EXPERIMENTAL)
public final class ScopeSet {
	/**
	 * What the sampled builder declared: its path directives in declared order and its instantiate() declarations.
	 */
	private final Scope rootScope;

	/**
	 * The defined scopes that apply, the one with the lowest precedence first: the ones not selected by name first,
	 * then the selected ones in the order they were selected; among the ones not selected, a higher priority number
	 * first, and the earlier declared one first at the same priority.
	 */
	private final List<Scope> definedScopes;
	private final Set<Integer> tiedPriorities;
	private final Map<String, Integer> selectionOrderByName;
	private final Map<String, Integer> weightsByName;
	private final Map<Class<?>, InstantiatorProcessResult> globalInstantiators;
	private final Map<Class<?>, DirectivePrecedence> globalInstantiatorPrecedenceByType;
	private final List<Scope> scopesDeclaringAtNodes;
	private final Map<Scope, DirectivePrecedence> precedenceByScope = new IdentityHashMap<>();
	private final Map<Scope, Map<Class<?>, Map<Class<?>, InstantiatorProcessResult>>> scopedInstantiatorsByScope =
		new IdentityHashMap<>();

	/**
	 * Creates the scopes that apply to one sample of a builder that selected no name.
	 *
	 * @param rootScope     what the sampled builder declared
	 * @param definedScopes the defined scopes that apply, in declared order
	 */
	public ScopeSet(Scope rootScope, List<Scope> definedScopes) {
		this(rootScope, definedScopes, Collections.emptyList(), Collections.emptyMap());
	}

	/**
	 * Creates the scopes that apply to one sample.
	 *
	 * @param rootScope     what the sampled builder declared
	 * @param definedScopes the defined scopes that apply, in declared order
	 * @param selectedNames the names the sampled builder selected, the one selected last at the end
	 * @param weightsByName the weight each name is registered with
	 */
	public ScopeSet(
		Scope rootScope,
		List<Scope> definedScopes,
		List<String> selectedNames,
		Map<String, Integer> weightsByName
	) {
		this.rootScope = rootScope;
		Map<String, Integer> selectionOrders = new HashMap<>();
		for (String selectedName : selectedNames) {
			selectionOrders.put(selectedName, selectionOrders.size() + 1);
		}
		this.selectionOrderByName = selectionOrders;
		this.weightsByName = weightsByName;
		List<Scope> lowestPrecedenceFirst = new ArrayList<>(definedScopes);
		lowestPrecedenceFirst.sort(
			Comparator.comparingInt((Scope scope) -> getSelectionOrder(scope))
				.thenComparing(Comparator.comparingInt(Scope::getPriority).reversed())
		);
		this.definedScopes = lowestPrecedenceFirst;
		this.tiedPriorities = tiedPriorities(definedScopes);

		Map<Class<?>, InstantiatorProcessResult> global = new HashMap<>();
		Map<Class<?>, DirectivePrecedence> globalPrecedenceByType = new HashMap<>();
		List<Scope> declaringAtNodes = new ArrayList<>();
		for (Scope scope : lowestPrecedenceFirst) {
			DirectivePrecedence precedence = DirectivePrecedence.definedScope(
				getSelectionOrder(scope),
				scope.getPriority(),
				precedenceByScope.size()
			);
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
	 * Returns the position of {@code scope} among the scopes the sampled builder selected by name, from 1 for the one
	 * selected first, or 0 when it is not selected.
	 *
	 * @param scope a defined scope of this set
	 * @return the selection order
	 */
	public int getSelectionOrder(Scope scope) {
		String name = scope.getName();
		return name != null ? selectionOrderByName.getOrDefault(name, 0) : 0;
	}

	boolean isTied(Scope scope) {
		return getSelectionOrder(scope) == 0 && tiedPriorities.contains(scope.getPriority());
	}

	int getWeight(Scope scope) {
		String name = scope.getName();
		if (name == null) {
			return NamedMatcher.DEFAULT_WEIGHT;
		}
		return weightsByName.getOrDefault(name, NamedMatcher.DEFAULT_WEIGHT);
	}

	/**
	 * Returns the instantiators that apply to every instance of their type: the root scope's, over the ones a defined
	 * scope declared for every node of a type it selects. A defined scope tied with other scopes of its priority is
	 * not among them, since where it applies is decided at each node by the tie.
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
	 * chain declared one for it and outranks the others by {@link DirectivePrecedence}; of the tied scopes selecting
	 * the same node, only the one picked there applies. A scope declaring one for every node of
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
		return scope.getSelector().selectsEveryNodeOf(type) && !isTied(scope);
	}

	private Set<Integer> tiedPriorities(List<Scope> definedScopes) {
		Set<Integer> priorities = new HashSet<>();
		Set<Integer> tied = new HashSet<>();
		for (Scope scope : definedScopes) {
			if (getSelectionOrder(scope) == 0 && !priorities.add(scope.getPriority())) {
				tied.add(scope.getPriority());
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
}
