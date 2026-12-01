/*
 * Fixture Monkey
 *
 * Copyright (c) 2021-present NAVER Corp.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.navercorp.objectfarm.api.tree;

import static org.assertj.core.api.BDDAssertions.then;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.navercorp.objectfarm.api.expression.PathExpression;
import com.navercorp.objectfarm.api.node.ContainerSizeResolver;
import com.navercorp.objectfarm.api.node.JavaMapNodePromoter;
import com.navercorp.objectfarm.api.node.JavaNodeContext;
import com.navercorp.objectfarm.api.node.JavaObjectNodePromoter;
import com.navercorp.objectfarm.api.node.SeedScope;
import com.navercorp.objectfarm.api.type.JvmType;
import com.navercorp.objectfarm.api.type.ReflectiveJvmType;

class JvmNodeTreeTransformerSampleScopeTest {
	private static final JvmType NESTED_STRING_LIST_TYPE = new ReflectiveJvmType(
		List.class,
		Collections.singletonList(new ReflectiveJvmType(
			List.class,
			Collections.singletonList(new ReflectiveJvmType(String.class)),
			Collections.emptyList()
		)),
		Collections.emptyList()
	);

	@Test
	void containerSizesAreResolvedWithDefaultScopeWithoutSampleScope() {
		// given
		List<SeedScope> givenScopes = new ArrayList<>();
		ContainerSizeResolver scopeRecordingResolver = (containerType, scope) -> {
			givenScopes.add(scope);
			return 1;
		};
		JavaNodeContext context = JavaNodeContext.builder()
			.nodePromoters(Arrays.asList(new JavaMapNodePromoter(), new JavaObjectNodePromoter()))
			.containerSizeResolver(scopeRecordingResolver)
			.build();
		JvmNodeCandidateTree candidateTree = new JvmNodeCandidateTree.Builder(NESTED_STRING_LIST_TYPE, context).build();

		// when
		JvmNodeTree tree = new JvmNodeTreeTransformer(context).transform(candidateTree);

		// then
		then(tree.getChildren(tree.getRootNode())).hasSize(1);
		then(givenScopes).containsExactly(SeedScope.DEFAULT, SeedScope.DEFAULT.at(PathExpression.of("$[0]")));
	}
}
