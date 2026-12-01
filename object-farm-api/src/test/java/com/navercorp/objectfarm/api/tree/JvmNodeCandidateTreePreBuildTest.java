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

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import com.navercorp.objectfarm.api.node.FixedContainerSizeResolver;
import com.navercorp.objectfarm.api.node.InterfaceResolver;
import com.navercorp.objectfarm.api.node.JavaNodeContext;
import com.navercorp.objectfarm.api.node.SeedScope;
import com.navercorp.objectfarm.api.type.JvmType;
import com.navercorp.objectfarm.api.type.ReflectiveJvmType;

class JvmNodeCandidateTreePreBuildTest {
	@Test
	void everyImplementationIsPreBuiltFromDefaultScope() {
		// given
		List<SeedScope> givenScopes = new ArrayList<>();
		InterfaceResolver shapeResolver = new InterfaceResolver() {
			@Override
			public @Nullable JvmType resolve(JvmType interfaceType, SeedScope scope) {
				return null;
			}

			@Override
			public List<JvmType> listCandidates(JvmType interfaceType, SeedScope scope) {
				if (interfaceType.getRawType() != Shape.class) {
					return Collections.emptyList();
				}
				givenScopes.add(scope);
				return Arrays.asList(new ReflectiveJvmType(Circle.class), new ReflectiveJvmType(Square.class));
			}
		};
		JavaNodeContext context = JavaNodeContext.builder()
			.interfaceResolver(shapeResolver)
			.containerSizeResolver(new FixedContainerSizeResolver(1))
			.build();
		JvmNodeCandidateTreeContext treeContext = new JvmNodeCandidateTreeContext();

		// when
		new JvmNodeCandidateTree.Builder(new ReflectiveJvmType(Drawing.class), context)
			.withTreeContext(treeContext)
			.withPreBuildResolvedTypes(true)
			.build();

		// then
		then(givenScopes).containsExactly(SeedScope.DEFAULT);
		then(treeContext.isCached(new ReflectiveJvmType(Circle.class))).isTrue();
		then(treeContext.isCached(new ReflectiveJvmType(Square.class))).isTrue();
	}

	public interface Shape {
	}

	public static class Circle implements Shape {
		private int radius;
	}

	public static class Square implements Shape {
		private int side;
	}

	public static class Drawing {
		private Shape shape;
	}
}
