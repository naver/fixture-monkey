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

package com.navercorp.objectfarm.api.tree;

import static org.assertj.core.api.BDDAssertions.then;

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.navercorp.objectfarm.api.input.ClasslessJvmType;
import com.navercorp.objectfarm.api.input.ClasslessNodeCandidateGenerator;
import com.navercorp.objectfarm.api.node.FixedContainerSizeResolver;
import com.navercorp.objectfarm.api.node.JavaMapNodePromoter;
import com.navercorp.objectfarm.api.node.JavaNodeContext;
import com.navercorp.objectfarm.api.node.JavaObjectNodePromoter;
import com.navercorp.objectfarm.api.node.JvmNode;
import com.navercorp.objectfarm.api.type.JvmType;
import com.navercorp.objectfarm.api.type.ReflectiveJvmType;

class ClasslessJvmTypeTreeTest {
	private static final JavaNodeContext CONTEXT = JavaNodeContext.builder()
		.seed(-1L)
		.nodePromoters(Arrays.asList(new JavaMapNodePromoter(), new JavaObjectNodePromoter()))
		.containerSizeResolver(new FixedContainerSizeResolver(1))
		.addCustomGenerator(new ClasslessNodeCandidateGenerator())
		.build();

	private static final JvmType STRING = new ReflectiveJvmType(String.class);

	@Test
	void nestedClasslessObjectExpandsItsMembers() {
		// given
		ClasslessJvmType geo = ClasslessJvmType.builder("Geo").member("lat", STRING).build();
		ClasslessJvmType address = ClasslessJvmType.builder("Address").member("geo", geo).build();
		ClasslessJvmType user = ClasslessJvmType.builder("User").member("address", address).build();

		// when
		List<String> paths = paths(user);

		// then
		then(paths).contains("$.address.geo.lat");
	}

	@Test
	void listOfClasslessObjectInsideClasslessObjectKeepsItsElements() {
		// given
		ClasslessJvmType geo = ClasslessJvmType.builder("Geo").member("lat", STRING).build();
		ClasslessJvmType address = ClasslessJvmType.builder("Address")
			.member("geos", new ReflectiveJvmType(List.class, Collections.singletonList(geo), Collections.emptyList()))
			.build();
		ClasslessJvmType user = ClasslessJvmType.builder("User").member("address", address).build();

		// when
		List<String> paths = paths(user);

		// then
		then(paths).contains("$.address.geos[0].lat");
	}

	@Test
	void mapOfClasslessObjectInsideClasslessObjectExpandsItsValue() {
		// given
		ClasslessJvmType geo = ClasslessJvmType.builder("Geo").member("lat", STRING).build();
		ClasslessJvmType address = ClasslessJvmType.builder("Address")
			.member("geoByName", new ReflectiveJvmType(Map.class, Arrays.asList(STRING, geo), Collections.emptyList()))
			.build();
		ClasslessJvmType user = ClasslessJvmType.builder("User").member("address", address).build();

		// when
		List<String> paths = paths(user);

		// then
		then(paths).contains("$.address.geoByName[0][value].lat");
	}

	@Test
	void classlessTypesOfSameNameWithDifferentTypeArgumentsKeepTheirOwnMembers() {
		// given
		JvmType integer = new ReflectiveJvmType(Integer.class);
		ClasslessJvmType stringBox = ClasslessJvmType.builder("Box")
			.typeArguments(Collections.singletonList(STRING))
			.member("value", STRING)
			.build();
		ClasslessJvmType integerBox = ClasslessJvmType.builder("Box")
			.typeArguments(Collections.singletonList(integer))
			.member("value", integer)
			.build();
		ClasslessJvmType pair = ClasslessJvmType.builder("Pair")
			.member("first", stringBox)
			.member("second", integerBox)
			.build();
		JvmNodeTree nodeTree = transform(pair);

		// when
		JvmNode first = node(nodeTree, "$.first.value");
		JvmNode second = node(nodeTree, "$.second.value");

		// then
		then(first.getConcreteType().getRawType()).isEqualTo(String.class);
		then(second.getConcreteType().getRawType()).isEqualTo(Integer.class);
	}

	@Test
	void annotationOfClasslessTypeIsKeptOnItsNode() throws NoSuchFieldException {
		// given
		Annotation marker = Marked.class.getDeclaredField("value").getAnnotation(Marker.class);
		ClasslessJvmType address = ClasslessJvmType.builder("Address")
			.member("zip", STRING)
			.annotations(Collections.singletonList(marker))
			.build();
		ClasslessJvmType user = ClasslessJvmType.builder("User").member("address", address).build();
		JvmNodeTree nodeTree = transform(user);

		// when
		JvmNode addressNode = nodeTree.getChildren(nodeTree.getRootNode()).get(0);

		// then
		then(addressNode.getConcreteType().getAnnotations()).containsExactly(marker);
	}

	private static List<String> paths(JvmType rootType) {
		JvmNodeTree nodeTree = transform(rootType);
		return nodeTree.getAllNodes().stream()
			.map(node -> nodeTree.getPath(node).toString())
			.collect(Collectors.toList());
	}

	private static JvmNode node(JvmNodeTree nodeTree, String path) {
		return nodeTree.getAllNodes().stream()
			.filter(node -> nodeTree.getPath(node).toString().equals(path))
			.findFirst()
			.orElseThrow(() -> new AssertionError("No node at " + path));
	}

	private static JvmNodeTree transform(JvmType rootType) {
		JvmNodeCandidateTree candidateTree = new JvmNodeCandidateTree.Builder(rootType, CONTEXT).build();
		return new JvmNodeTreeTransformer(CONTEXT).transform(candidateTree);
	}

	@Retention(RetentionPolicy.RUNTIME)
	@Target(ElementType.FIELD)
	@interface Marker {
	}

	static class Marked {
		@Marker
		String value;
	}
}
