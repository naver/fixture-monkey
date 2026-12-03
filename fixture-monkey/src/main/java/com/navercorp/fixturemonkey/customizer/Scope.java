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

import java.util.List;
import java.util.Map;

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;

import com.navercorp.fixturemonkey.api.instantiator.InstantiatorProcessResult;

/**
 * Directives and instantiators declared for the nodes a {@link ScopeSelector} selects, with paths relative to a
 * scope node, a node the scope selects and applies at.
 * <p>
 * What the sampled builder itself declared is the root scope: it applies at the node a sample starts from and wins
 * over every other scope. Any other scope is a defined scope, whose nodes the user defines: {@code register(...)}
 * declares one, the matcher it is registered with becomes the selector, and what its builder declared becomes the
 * directives and instantiators of the scope. Where defined scopes conflict, a scope that ranks higher in the sample
 * takes precedence wherever its node sits, then the one with the outer node (the inner node for a container size).
 * Of the scopes of the same rank selecting the same node, one is picked for that node from the sample's seed, and
 * only the picked one applies there. How scopes rank is up to the {@link ScopeRankResolver}s of the sample's
 * {@link ScopeSet}, such as {@link ScopeRankResolver#PRIORITY}.
 *
 * @see ScopeSet#rankOf(Scope)
 * @see TiedScopeResolver
 */
@API(since = "1.2.4", status = Status.EXPERIMENTAL)
public final class Scope {
	/**
	 * The priority of the root scope, lower than any {@code register(...)} priority can be. The root scope is not
	 * ranked among the defined scopes: it ranks {@link ScopeSet#ROOT_RANK}, so it wins over every one of them.
	 */
	public static final int ROOT_PRIORITY = Integer.MIN_VALUE;

	/**
	 * The depth of the root scope's node: the node a sample starts from, with no segment leading to it.
	 */
	public static final int ROOT_DEPTH = 0;

	private final ScopeSelector selector;
	private final int priority;
	private final List<PathDirective> directives;
	private final Map<Class<?>, InstantiatorProcessResult> instantiators;

	/**
	 * Returns the root scope of what the sampled builder itself declared.
	 *
	 * @param directives    the directives the builder declared, in order
	 * @param instantiators the instantiators the builder declared
	 * @return the root scope
	 */
	public static Scope root(List<PathDirective> directives, Map<Class<?>, InstantiatorProcessResult> instantiators) {
		return new Scope(ScopeSelector.root(), ROOT_PRIORITY, directives, instantiators);
	}

	public Scope(
		ScopeSelector selector,
		int priority,
		List<PathDirective> directives,
		Map<Class<?>, InstantiatorProcessResult> instantiators
	) {
		this.selector = selector;
		this.priority = priority;
		this.directives = directives;
		this.instantiators = instantiators;
	}

	/**
	 * The selector of the nodes this scope applies to.
	 */
	public ScopeSelector getSelector() {
		return selector;
	}

	/**
	 * The priority of this scope; a lower number takes precedence.
	 */
	public int getPriority() {
		return priority;
	}

	public List<PathDirective> getDirectives() {
		return directives;
	}

	public Map<Class<?>, InstantiatorProcessResult> getInstantiators() {
		return instantiators;
	}
}
