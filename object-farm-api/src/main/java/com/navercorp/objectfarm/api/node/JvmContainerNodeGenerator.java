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

import java.util.List;

import com.navercorp.objectfarm.api.nodecandidate.JvmNodeCandidate;
import com.navercorp.objectfarm.api.type.JvmType;

/**
 * A generator interface for creating the element candidates of container types
 * such as arrays, collections, and maps.
 * <p>
 * The candidates are generated dynamically while transforming the node tree,
 * enabling different container sizes based on runtime customization.
 * They are promoted to element nodes by the {@link JvmNodePromoter}s, the same way as object property candidates.
 * <p>
 * Implementations of this interface are responsible for:
 * <ul>
 *   <li>Generating element candidates for their respective container types</li>
 *   <li>Determining the number of elements with the ContainerSizeResolver and the scope they are given</li>
 *   <li>Creating properly typed element candidates</li>
 * </ul>
 *
 * @see JvmNodeContext#getContainerNodeGenerators()
 */
public interface JvmContainerNodeGenerator {
	/**
	 * Checks whether this generator supports the given container type.
	 *
	 * @param containerType the container type to check
	 * @return true if this generator can generate elements for the container type
	 */
	boolean isSupported(JvmType containerType);

	/**
	 * Generates container element candidates for the given container node, sizing the container with the given
	 * resolver and the scope of the container's node.
	 * <p>
	 * The resolver is chosen for the node's path during tree transformation, enabling path-based customization of
	 * container sizes.
	 *
	 * @param containerNode the container node to generate elements for
	 * @param context the node context containing generators and other resolvers
	 * @param sizeResolver the container size resolver to use
	 * @param scope the seed scope of the container's node
	 * @return a list of generated element candidates
	 */
	List<JvmNodeCandidate> generateContainerElements(
		JvmNode containerNode,
		JvmNodeContext context,
		ContainerSizeResolver sizeResolver,
		SeedScope scope
	);
}
