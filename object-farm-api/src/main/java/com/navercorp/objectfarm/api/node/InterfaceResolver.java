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

import java.util.Collections;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.navercorp.objectfarm.api.type.JvmType;

/**
 * A functional interface for resolving interface types to their concrete implementation types.
 * <p>
 * This resolver is used to determine which concrete type should be used when generating
 * nodes for an interface type.
 * <p>
 * For deterministic resolution when multiple implementations are available, draw from the scope given to
 * {@link #resolve(JvmType, SeedScope)}, so the choice depends only on where the node sits in the sample. A resolver
 * that draws nothing ignores the scope.
 * <p>
 * Example implementations:
 * <pre>
 * InterfaceResolver resolver = (interfaceType, scope) -&gt; {
 *     if (interfaceType.getRawType() == List.class) {
 *         return JvmTypes.of(ArrayList.class, interfaceType.getTypeVariables());
 *     }
 *     if (interfaceType.getRawType() == Map.class) {
 *         return JvmTypes.of(HashMap.class, interfaceType.getTypeVariables());
 *     }
 *     return interfaceType;
 * };
 * </pre>
 */
@FunctionalInterface
public interface InterfaceResolver extends NodeCustomizer {
	/**
	 * Resolves an interface type to its concrete implementation type, drawing any randomness from the scope of the
	 * node being resolved, so the same node in the same sample resolves the same way however the tree was built.
	 *
	 * @param interfaceType the interface type to resolve
	 * @param scope         the seed scope of the node
	 * @return the concrete implementation type to use for node generation, or null if not resolvable
	 */
	@Nullable
	JvmType resolve(JvmType interfaceType, SeedScope scope);

	/**
	 * Lists the concrete types {@link #resolve(JvmType, SeedScope)} can choose from for an interface type, without
	 * choosing one, drawing any randomness from the given scope.
	 * <p>
	 * The list is not necessarily every implementation: by default it holds what {@code resolve} returns, and a
	 * resolver that picks an implementation at random may list only the one it picked.
	 * <p>
	 * This method is used during pre-building to cache the subtrees of the candidates,
	 * enabling per-sample selection of implementations during assembly.
	 *
	 * @param interfaceType the interface type to list the candidates of
	 * @param scope         the seed scope to draw from
	 * @return the candidate concrete types, or an empty list if there are none
	 */
	default List<JvmType> listCandidates(JvmType interfaceType, SeedScope scope) {
		JvmType resolved = resolve(interfaceType, scope);
		return resolved != null ? Collections.singletonList(resolved) : Collections.emptyList();
	}
}

