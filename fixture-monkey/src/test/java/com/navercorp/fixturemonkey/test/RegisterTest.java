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
package com.navercorp.fixturemonkey.test;

import static com.navercorp.fixturemonkey.api.experimental.TypedExpressionGenerator.typedString;
import static org.assertj.core.api.BDDAssertions.then;

import java.beans.ConstructorProperties;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import net.jqwik.api.Arbitraries;

import lombok.Data;

import com.navercorp.fixturemonkey.ArbitraryBuilder;
import com.navercorp.fixturemonkey.FixtureMonkey;
import com.navercorp.fixturemonkey.FixtureMonkeyBuilder;
import com.navercorp.fixturemonkey.api.instantiator.Instantiator;
import com.navercorp.fixturemonkey.api.introspector.ConstructorPropertiesArbitraryIntrospector;
import com.navercorp.fixturemonkey.api.introspector.FieldReflectionArbitraryIntrospector;
import com.navercorp.fixturemonkey.api.matcher.MatcherOperator;
import com.navercorp.fixturemonkey.api.plugin.InterfacePlugin;
import com.navercorp.fixturemonkey.api.type.TypeReference;
import com.navercorp.fixturemonkey.customizer.Values;
import com.navercorp.fixturemonkey.test.FixtureMonkeyOptionsAdditionalTestSpecs.ChildBuilderGroup;
import com.navercorp.fixturemonkey.test.FixtureMonkeyOptionsAdditionalTestSpecs.ConcreteIntValue;
import com.navercorp.fixturemonkey.test.FixtureMonkeyOptionsAdditionalTestSpecs.RegisterGroup;
import com.navercorp.fixturemonkey.test.FixtureMonkeyTestSpecs.ComplexObject;
import com.navercorp.fixturemonkey.test.FixtureMonkeyTestSpecs.DoubleNestedStringListWrapper;
import com.navercorp.fixturemonkey.test.FixtureMonkeyTestSpecs.NestedStringListWrapper;
import com.navercorp.fixturemonkey.test.FixtureMonkeyTestSpecs.SelfRecursiveListObject;
import com.navercorp.fixturemonkey.test.FixtureMonkeyTestSpecs.SimpleObject;
import com.navercorp.fixturemonkey.test.FixtureMonkeyTestSpecs.StringListWrapper;
import com.navercorp.fixturemonkey.test.FixtureMonkeyTestSpecs.StringPair;
import com.navercorp.fixturemonkey.test.FixtureMonkeyTestSpecs.StringWrapper;
import com.navercorp.fixturemonkey.test.FixtureMonkeyTestSpecs.StringWrapperList;
import com.navercorp.fixturemonkey.test.FixtureMonkeyTestSpecs.StringWrapperPair;

class RegisterTest {
	private static final FixtureMonkey CONTAINER_SUT = FixtureMonkey.builder()
		.defaultNotNull(true)
		.register(
			new MatcherOperator<>(
				it -> it.getJvmType().getRawType().equals(Set.class),
				fixture -> fixture.giveMeBuilder(new TypeReference<Set<String>>() {
					})
					.size("$", 3)
			)
		)
		.register(
			new MatcherOperator<>(
				it -> it.getJvmType().getRawType().equals(Map.class),
				fixture -> fixture.giveMeBuilder(new TypeReference<Map<String, String>>() {
					})
					.size("$", 2)
			)
		)
		.build();

	private static final FixtureMonkey LIST_SUT = FixtureMonkey.builder()
		.defaultNotNull(true)
		.register(
			new MatcherOperator<>(
				it -> it.getJvmType().getRawType().equals(List.class)
					&& it.getJvmType().getTypeVariables().size() == 1
					&& it.getJvmType().getTypeVariables().get(0).getRawType().equals(String.class),
				fixture -> fixture.giveMeBuilder(new TypeReference<List<String>>() {
					})
					.size("$", 2)
					.set("$[0]", "x")
			)
		)
		.build();

	@Test
	void registerInstance() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(String.class, monkey -> monkey.giveMeBuilder("test"))
			.build();

		// when
		String actual = sut.giveMeOne(String.class);

		// then
		then(actual).isEqualTo("test");
	}

	@Test
	void registerSizeWithCustomMatcher() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(
				new com.navercorp.fixturemonkey.api.matcher.MatcherOperator<>(
					it -> it.getJvmType().getRawType().equals(List.class)
						&& it.getJvmType().getTypeVariables().size() == 1
						&& it.getJvmType().getTypeVariables().get(0).getRawType().equals(String.class),
					fixture -> fixture.giveMeBuilder(new TypeReference<List<String>>() {
					}).size("$", 5)
				)
			)
			.build();

		// when
		List<String> actual = sut.giveMeOne(new TypeReference<List<String>>() {
		});

		// then
		then(actual).hasSize(5);
	}

	@Test
	void registerFieldSize() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringListWrapper.class, fixture ->
				fixture.giveMeBuilder(StringListWrapper.class).size("values", 1)
			)
			.build();

		// when
		List<StringListWrapper> actual = sut.giveMeOne(NestedStringListWrapper.class).getValues();

		// then
		then(actual).allMatch(it -> it.getValues().size() == 1);
	}

	@Test
	void registerNestedListSize() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringListWrapper.class, fixture ->
				fixture.giveMeBuilder(StringListWrapper.class).size("values", 2)
			)
			.build();

		// when
		List<StringListWrapper> actual = sut.giveMeOne(NestedStringListWrapper.class).getValues();

		// then
		then(actual).allMatch(it -> it.getValues().size() == 2);
	}

	@Test
	void registerThirdNestedListSize() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringListWrapper.class, fixture ->
				fixture.giveMeBuilder(StringListWrapper.class).size("values", 1)
			)
			.build();

		// when
		DoubleNestedStringListWrapper actual = sut.giveMeOne(DoubleNestedStringListWrapper.class);

		// then
		for (NestedStringListWrapper nested : actual.getValues()) {
			for (StringListWrapper list : nested.getValues()) {
				then(list.getValues()).hasSize(1);
			}
		}
	}

	@Test
	void registerRecursiveTypeSize() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(SelfRecursiveListObject.class, fixture ->
				fixture.giveMeBuilder(SelfRecursiveListObject.class).size("recursives", 1)
			)
			.build();

		// when
		SelfRecursiveListObject actual = sut.giveMeOne(SelfRecursiveListObject.class);

		// then
		then(actual.getRecursives()).hasSize(1);
	}

	@Test
	void registerMultipleFieldSizes() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(ComplexObject.class, fixture ->
				fixture.giveMeBuilder(ComplexObject.class).size("strList", 2).size("list", 3)
			)
			.build();

		// when
		ComplexObject actual = sut.giveMeOne(ComplexObject.class);

		// then
		then(actual.getStrList()).hasSize(2);
		then(actual.getList()).hasSize(3);
	}

	@Test
	void builderSizeOverridesRegisterSize() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringListWrapper.class, fixture ->
				fixture.giveMeBuilder(StringListWrapper.class).size("values", 1)
			)
			.build();

		// when
		StringListWrapper actual = sut.giveMeBuilder(StringListWrapper.class).size("values", 5).sample();

		// then
		then(actual.getValues()).hasSize(5);
	}

	@Test
	void registerTypeAffectsNestedPaths() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringListWrapper.class, fixture ->
				fixture.giveMeBuilder(StringListWrapper.class).size("values", 2)
			)
			.build();

		// when
		NestedStringListWrapper actual = sut.giveMeOne(NestedStringListWrapper.class);

		// then
		then(actual.getValues()).allMatch(it -> it.getValues().size() == 2);
	}

	@Test
	void registerWithSizeRange() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringListWrapper.class, fixture ->
				fixture.giveMeBuilder(StringListWrapper.class).minSize("values", 2).maxSize("values", 4)
			)
			.build();

		// when
		List<StringListWrapper> samples = Stream.generate(
				() -> sut.giveMeOne(NestedStringListWrapper.class).getValues())
			.limit(10)
			.flatMap(List::stream)
			.collect(Collectors.toList());

		// then
		then(samples).allMatch(it -> it.getValues().size() <= 4);
	}

	@Test
	void registerNestedFieldPathSize() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(NestedStringListWrapper.class, fixture ->
				fixture.giveMeBuilder(NestedStringListWrapper.class).size("values[*].values", 2)
			)
			.build();

		// when
		NestedStringListWrapper actual = sut.giveMeOne(NestedStringListWrapper.class);

		// then
		then(actual.getValues()).allMatch(it -> it.getValues().size() == 2);
	}

	@Test
	void registerObjectFieldSize() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(NestedStringListWrapper.class, fixture ->
				fixture
					.giveMeBuilder(NestedStringListWrapper.class)
					.size("values", 2)
					.size("values[0].values", 3)
					.size("values[1].values", 4)
			)
			.build();

		// when
		NestedStringListWrapper actual = sut.giveMeOne(NestedStringListWrapper.class);

		// then
		then(actual.getValues()).hasSize(2);
		then(actual.getValues().get(0).getValues()).hasSize(3);
		then(actual.getValues().get(1).getValues()).hasSize(4);
	}

	@Test
	void registerTypeSizeAndPathSizeCombined() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringListWrapper.class, fixture ->
				fixture.giveMeBuilder(StringListWrapper.class).size("values", 1)
			)
			.build();

		// when
		NestedStringListWrapper actual = sut
			.giveMeBuilder(NestedStringListWrapper.class)
			.size("values", 1)
			.size("values[0].values", 5)
			.sample();

		// then
		then(actual.getValues().get(0).getValues()).hasSize(5);
		for (int i = 1; i < actual.getValues().size(); i++) {
			then(actual.getValues().get(i).getValues()).hasSize(1);
		}
	}

	@Test
	void registerDeepNestedPathSize() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(DoubleNestedStringListWrapper.class, fixture ->
				fixture
					.giveMeBuilder(DoubleNestedStringListWrapper.class)
					.size("values", 1)
					.size("values[0].values", 1)
					.size("values[0].values[0].values", 2)
			)
			.build();

		// when
		DoubleNestedStringListWrapper actual = sut.giveMeOne(DoubleNestedStringListWrapper.class);

		// then
		then(actual.getValues()).hasSize(1);
		then(actual.getValues().get(0).getValues()).hasSize(1);
		then(actual.getValues().get(0).getValues().get(0).getValues()).hasSize(2);
	}

	@Test
	void registerOverlappingTypesInnerTypeHasPriority() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(NestedStringListWrapper.class, fixture ->
				fixture.giveMeBuilder(NestedStringListWrapper.class).size("values[*].values", 3)
			)
			.register(StringListWrapper.class, fixture ->
				fixture.giveMeBuilder(StringListWrapper.class).size("values", 5)
			)
			.build();

		// when
		NestedStringListWrapper actual = sut.giveMeOne(NestedStringListWrapper.class);

		// then
		then(actual.getValues()).allMatch(it -> it.getValues().size() == 5);
	}

	@Test
	void registerOverlappingTypesInnerTypeHasPriorityRegardlessOfOrder() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringListWrapper.class, fixture ->
				fixture.giveMeBuilder(StringListWrapper.class).size("values", 5)
			)
			.register(NestedStringListWrapper.class, fixture ->
				fixture.giveMeBuilder(NestedStringListWrapper.class).size("values[*].values", 3)
			)
			.build();

		// when
		NestedStringListWrapper actual = sut.giveMeOne(NestedStringListWrapper.class);

		// then
		then(actual.getValues()).allMatch(it -> it.getValues().size() == 5);
	}

	@Test
	void registerTypeSetValue() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringListWrapper.class, fixture ->
				fixture.giveMeBuilder(StringListWrapper.class).size("values", 1).set("values[0]", "registered")
			)
			.build();

		// when
		StringListWrapper actual = sut.giveMeOne(StringListWrapper.class);

		// then
		then(actual.getValues().get(0)).isEqualTo("registered");
	}

	@Test
	void registerOverlappingTypesSetOuterTypeHasPriority() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(NestedStringListWrapper.class, fixture ->
				fixture
					.giveMeBuilder(NestedStringListWrapper.class)
					.size("values", 2)
					.set("values[*].values[0]", "fromOuter")
			)
			.register(StringListWrapper.class, fixture ->
				fixture.giveMeBuilder(StringListWrapper.class).size("values", 1).set("values[0]", "fromInner")
			)
			.build();

		// when
		NestedStringListWrapper actual = sut.giveMeOne(NestedStringListWrapper.class);

		// then
		then(actual.getValues()).allMatch(it -> it.getValues().get(0).equals("fromOuter"));
	}

	@Test
	void registerOverlappingTypesSetOuterTypeHasPriorityRegardlessOfOrder() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringListWrapper.class, fixture ->
				fixture.giveMeBuilder(StringListWrapper.class).size("values", 1).set("values[0]", "fromInner")
			)
			.register(NestedStringListWrapper.class, fixture ->
				fixture
					.giveMeBuilder(NestedStringListWrapper.class)
					.size("values", 2)
					.set("values[*].values[0]", "fromOuter")
			)
			.build();

		// when
		NestedStringListWrapper actual = sut.giveMeOne(NestedStringListWrapper.class);

		// then
		then(actual.getValues()).allMatch(it -> it.getValues().get(0).equals("fromOuter"));
	}

	@Test
	void registerField() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(String.class, monkey -> monkey.giveMeBuilder("test"))
			.build();

		// when
		String actual = sut.giveMeOne(SimpleObject.class).getStr();

		// then
		then(actual).isEqualTo("test");
	}

	@Test
	void registerGroup() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.registerGroup(RegisterGroup.class)
			.build();

		// when
		String actual = sut.giveMeOne(SimpleObject.class).getStr();
		List<String> actual2 = sut.giveMeOne(new TypeReference<List<String>>() {
		});
		ConcreteIntValue actual3 = sut.giveMeOne(ConcreteIntValue.class);

		// then
		then(actual).hasSizeBetween(1, 3);
		then(actual2).hasSizeLessThan(5);
		then(actual3.getIntValue()).isEqualTo(RegisterGroup.FIXED_INT_VALUE.getIntValue());
	}

	@Test
	void registerBuilderGroup() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.registerGroup(new ChildBuilderGroup())
			.build();

		// when
		String actual = sut.giveMeOne(SimpleObject.class).getStr();
		List<String> actual2 = sut.giveMeOne(new TypeReference<List<String>>() {
		});
		ConcreteIntValue actual3 = sut.giveMeOne(ConcreteIntValue.class);

		// then
		then(actual).hasSizeBetween(1, 3);
		then(actual2).hasSizeLessThan(5);
		then(actual3.getIntValue()).isEqualTo(ChildBuilderGroup.FIXED_INT_VALUE.getIntValue());
	}

	@Test
	void registerSetFirst() {
		// given
		String expected = "test2";
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(String.class, monkey -> monkey.giveMeBuilder("test"))
			.build();

		// when
		String actual = sut.giveMeBuilder(String.class).set("$", expected).sample();

		// then
		then(actual).isEqualTo(expected);
	}

	@Test
	void registerWithPriority() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(String.class, monkey -> monkey.giveMeBuilder("test2"), 2)
			.register(String.class, monkey -> monkey.giveMeBuilder("test"), 1)
			.build();

		// when
		String actual = sut.giveMeBuilder(String.class).sample();

		// then
		then(actual).isEqualTo("test");
	}

	@Test
	void registerMultipleTimesWithHierarchyReturnsCorrectOrder() {
		// given
		String expected = "test";
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(String.class, fixture -> fixture.giveMeBuilder(String.class).set(expected))
			.register(SimpleObject.class, fixture -> fixture.giveMeBuilder(SimpleObject.class).set("integer", 1))
			.build();

		// when
		String actual = sut.giveMeBuilder(SimpleObject.class).setNotNull("str").sample().getStr();

		// then
		then(actual).isEqualTo(expected);
	}

	@Test
	void registerRootAndChildElementGeneratingRoot() {
		// given
		String expected = "test";
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(ComplexObject.class, fixture -> fixture.giveMeBuilder(ComplexObject.class))
			.register(String.class, fixture -> fixture.giveMeBuilder(String.class).set(expected))
			.build();

		// when
		List<String> actual = sut
			.giveMeBuilder(ComplexObject.class)
			.size("map", 1)
			.sample()
			.getList()
			.stream()
			.map(SimpleObject::getStr)
			.collect(Collectors.toList());

		// then
		then(actual).allMatch(expected::equals);
	}

	@Test
	void registerSize() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(ComplexObject.class, fixture -> fixture.giveMeBuilder(ComplexObject.class).size("strList", 1))
			.build();

		// when
		List<String> actual = sut.giveMeOne(ComplexObject.class).getStrList();

		// then
		then(actual).hasSize(1);
	}

	@Test
	void registerFieldSet() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringWrapper.class, fixture -> fixture.giveMeBuilder(StringWrapper.class).set("value", "test"))
			.build();

		// when
		List<StringWrapper> actual = sut.giveMeOne(StringWrapperList.class).getValues();

		// then
		then(actual).allMatch(it -> "test".equals(it.getValue()));
	}

	@Test
	void sizeBiggerThanRegisterSized() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(ComplexObject.class, fixture -> fixture.giveMeBuilder(ComplexObject.class).size("strList", 3))
			.build();

		// when
		List<String> actual = sut.giveMeBuilder(ComplexObject.class).size("strList", 10).sample().getStrList();

		// then
		then(actual).hasSize(10);
	}

	@Test
	void registerObjectNotFixed() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(String.class, it -> it.giveMeBuilder(String.class).set("$", Arbitraries.strings().ofLength(10)))
			.build();

		// when
		List<String> sampled = sut.giveMeBuilder(new TypeReference<List<String>>() {
		}).minSize("$", 3).sample();

		Set<String> actual = new HashSet<>(sampled);

		// then
		then(actual).hasSizeGreaterThan(1);
	}

	@Test
	void registerParentSetNullChildAndChildRegistered() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(SimpleObject.class, fixture -> fixture.giveMeBuilder(SimpleObject.class).set("str", "test"))
			.register(ComplexObject.class, fixture -> fixture.giveMeBuilder(ComplexObject.class).setNull("object"))
			.build();

		// when
		SimpleObject actual = sut
			.giveMeBuilder(new TypeReference<List<ComplexObject>>() {
			})
			.size("$", 1)
			.sample()
			.get(0)
			.getObject();

		// then
		then(actual).isNull();
	}

	@Test
	void registerAffectsAllSameTypeFields() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(String.class, monkey -> monkey.giveMeBuilder("registered"))
			.build();

		// when
		StringPair actual = sut.giveMeOne(StringPair.class);

		// then
		then(actual.getValue1()).isEqualTo("registered");
		then(actual.getValue2()).isEqualTo("registered");
	}

	@Test
	void registerSameTypeFieldWithBuilderOverride() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(String.class, monkey -> monkey.giveMeBuilder("registered"))
			.build();

		// when
		StringPair actual = sut.giveMeBuilder(StringPair.class).set("value1", "overridden").sample();

		// then
		then(actual.getValue1()).isEqualTo("overridden");
		then(actual.getValue2()).isEqualTo("registered");
	}

	@Test
	void registerComplexTypeAffectsAllSameTypeFields() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringWrapper.class,
				monkey -> monkey.giveMeBuilder(StringWrapper.class).set("value", "registered"))
			.build();

		// when
		StringWrapperPair actual = sut.giveMeOne(StringWrapperPair.class);

		// then
		then(actual.getValue1().getValue()).isEqualTo("registered");
		then(actual.getValue2().getValue()).isEqualTo("registered");
	}

	@Test
	void registerSameTypeFieldWithThenApply() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringWrapper.class, monkey ->
				monkey.giveMeBuilder(StringWrapper.class).thenApply((it, builder) -> builder.set("value", "applied"))
			)
			.build();

		// when
		StringWrapperPair actual = sut.giveMeOne(StringWrapperPair.class);

		// then
		then(actual.getValue1().getValue()).isEqualTo("applied");
		then(actual.getValue2().getValue()).isEqualTo("applied");
	}

	@Test
	void applySizeWhenRegisteredWithSize() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringListWrapper.class, fixture ->
				fixture.giveMeBuilder(StringListWrapper.class).size("values", 5)
			)
			.build();

		// when
		List<String> actual = sut
			.giveMeBuilder(StringListWrapper.class)
			.thenApply((it, builder) -> builder.size("values", 10))
			.sample()
			.getValues();

		// then
		then(actual).hasSize(10);
	}

	@Test
	void sizeWhenRegisterSizeInApply() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringListWrapper.class, fixture ->
				fixture.giveMeBuilder(StringListWrapper.class).thenApply((it, builder) -> builder.size("values", 1))
			)
			.build();

		// when
		List<String> actual = sut.giveMeBuilder(StringListWrapper.class).size("values", 2).sample().getValues();

		// then
		then(actual).hasSize(2);
	}

	@Test
	void sizeWhenRegisterApply() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(StringListWrapper.class, fixture ->
				fixture
					.giveMeBuilder(StringListWrapper.class)
					.size("values", 1)
					.thenApply((it, builder) -> {
					})
			)
			.build();

		// when
		List<String> actual = sut.giveMeBuilder(StringListWrapper.class).size("values", 2).sample().getValues();

		// then
		then(actual).hasSize(2);
	}

	@Test
	void sizeElementWhenRegisteredSize() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(NestedStringListWrapper.class, fixture ->
				fixture.giveMeBuilder(new TypeReference<NestedStringListWrapper>() {
				}).size("values", 5)
			)
			.build();

		// when
		List<StringListWrapper> actual = sut
			.giveMeBuilder(NestedStringListWrapper.class)
			.size("values[*].values", 3, 5)
			.sample()
			.getValues();

		// then
		then(actual).allMatch(it -> it.getValues().size() >= 3 && it.getValues().size() <= 5);
	}

	@Test
	void sizeRegisteredElement() {
		String expected = "test";
		FixtureMonkey sut = FixtureMonkey.builder()
			.register(String.class, fixture -> fixture.giveMeBuilder(String.class).set(expected))
			.build();

		List<String> actual = sut.giveMeBuilder(StringListWrapper.class).size("values", 5).sample().getValues();

		then(actual).allMatch(expected::equals);
	}

	@Test
	void registerSetThenSetNull() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(SimpleObject.class, fixture -> fixture.giveMeBuilder(SimpleObject.class).set("str", "registered"))
			.build();

		// when
		String actual = sut.giveMeBuilder(SimpleObject.class)
			.setNull("str")
			.sample()
			.getStr();

		// then
		then(actual).isNull();
	}

	@Test
	void registerSetThenSetNotNull() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(SimpleObject.class, fixture -> fixture.giveMeBuilder(SimpleObject.class).set("str", "registered"))
			.build();

		// when
		String actual = sut.giveMeBuilder(SimpleObject.class)
			.setNotNull("str")
			.sample()
			.getStr();

		// then
		then(actual).isNotNull();
	}

	@Test
	void registerSetNullThenDirectSet() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(SimpleObject.class, fixture -> fixture.giveMeBuilder(SimpleObject.class).setNull("str"))
			.build();

		// when
		String actual = sut.giveMeBuilder(SimpleObject.class)
			.set("str", "direct")
			.sample()
			.getStr();

		// then
		then(actual).isEqualTo("direct");
	}

	@Test
	void registerSetNullThenDirectSetNotNull() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(SimpleObject.class, fixture -> fixture.giveMeBuilder(SimpleObject.class).setNull("str"))
			.build();

		// when
		String actual = sut.giveMeBuilder(SimpleObject.class)
			.setNotNull("str")
			.sample()
			.getStr();

		// then
		then(actual).isNotNull();
	}

	@Test
	void registerContainerSizeThenSetNull() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(ComplexObject.class, fixture -> fixture.giveMeBuilder(ComplexObject.class).size("strList", 3))
			.build();

		// when
		List<String> actual = sut.giveMeBuilder(ComplexObject.class)
			.setNull("strList")
			.sample()
			.getStrList();

		// then
		then(actual).isNull();
	}

	@Test
	void registerSetNotNullThenDirectSetNull() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(SimpleObject.class, fixture -> fixture.giveMeBuilder(SimpleObject.class).setNotNull("str"))
			.build();

		// when
		String actual = sut.giveMeBuilder(SimpleObject.class)
			.setNull("str")
			.sample()
			.getStr();

		// then
		then(actual).isNull();
	}

	@RepeatedTest(10)
	void customMatcherSeesDeclaredTypeOfSampledRoot() {
		// when
		List<String> actual = LIST_SUT.giveMeOne(new TypeReference<List<String>>() {
		});

		// then
		then(actual).hasSize(2);
		then(actual.get(0)).isEqualTo("x");
	}

	@RepeatedTest(10)
	void customMatcherSeesDeclaredTypeOfField() {
		// when
		List<String> actual = LIST_SUT.giveMeOne(ListHolder.class).getNames();

		// then
		then(actual).hasSize(2);
		then(actual.get(0)).isEqualTo("x");
	}

	@RepeatedTest(10)
	void customMatcherSeesDeclaredTypeOfContainerElement() {
		// when
		List<List<String>> actual = LIST_SUT.giveMeBuilder(ListHolder.class).size("nested", 2).sample().getNested();

		// then
		then(actual).hasSize(2).allSatisfy(it -> {
			then(it).hasSize(2);
			then(it.get(0)).isEqualTo("x");
		});
	}

	@RepeatedTest(10)
	void customMatcherSeesDeclaredSetTypeOfField() {
		// when
		Set<String> actual = CONTAINER_SUT.giveMeOne(ContainerHolder.class).getSet();

		// then
		then(actual).hasSize(3);
	}

	@RepeatedTest(10)
	void customMatcherSeesDeclaredMapTypeOfField() {
		// when
		Map<String, String> actual = CONTAINER_SUT.giveMeOne(ContainerHolder.class).getMap();

		// then
		then(actual).hasSize(2);
	}

	@RepeatedTest(10)
	void customMatcherSeesDeclaredMapTypeOfSampledRoot() {
		// when
		Map<String, String> actual = CONTAINER_SUT.giveMeOne(new TypeReference<Map<String, String>>() {
		});

		// then
		then(actual).hasSize(2);
	}

	@RepeatedTest(10)
	void customMatcherSeesDeclaredInterfaceTypeOfField() {
		// given
		FixtureMonkey sut = interfaceFixtureMonkey()
			.register(
				new MatcherOperator<>(
					it -> it.getJvmType().getRawType().equals(Named.class),
					fixture -> fixture.giveMeBuilder(NamedImpl.class).set("name", "fixed")
				)
			)
			.build();

		// when
		Named actual = sut.giveMeOne(InterfaceHolder.class).getNamed();

		// then
		then(actual.getName()).isEqualTo("fixed");
	}

	@RepeatedTest(10)
	void exactTypeRegisterOfInterfaceAppliesToInterfaceField() {
		// given
		FixtureMonkey sut = interfaceFixtureMonkey()
			.registerExactType(Named.class, fixture -> fixture.giveMeBuilder(NamedImpl.class).set("name", "fixed"))
			.build();

		// when
		Named actual = sut.giveMeOne(InterfaceHolder.class).getNamed();

		// then
		then(actual.getName()).isEqualTo("fixed");
	}

	@RepeatedTest(10)
	void exactTypeRegisterOfInterfaceAppliesToInterfaceElements() {
		// given
		FixtureMonkey sut = interfaceFixtureMonkey()
			.registerExactType(Named.class, fixture -> fixture.giveMeBuilder(NamedImpl.class).set("name", "fixed"))
			.build();

		// when
		List<Named> actual = sut.giveMeBuilder(InterfaceHolder.class).size("names", 2).sample().getNames();

		// then
		then(actual).hasSize(2).allSatisfy(it -> then(it.getName()).isEqualTo("fixed"));
	}

	@RepeatedTest(10)
	void exactTypeRegisterOfImplementationAppliesToInterfaceField() {
		// given
		FixtureMonkey sut = interfaceFixtureMonkey()
			.registerExactType(NamedImpl.class, fixture -> fixture.giveMeBuilder(NamedImpl.class).set("name", "fixed"))
			.build();

		// when
		Named actual = sut.giveMeOne(InterfaceHolder.class).getNamed();

		// then
		then(actual.getName()).isEqualTo("fixed");
	}

	private static FixtureMonkeyBuilder interfaceFixtureMonkey() {
		return FixtureMonkey.builder()
			.defaultNotNull(true)
			.plugin(new InterfacePlugin().interfaceImplements(Named.class, Collections.singletonList(NamedImpl.class)));
	}

	@RepeatedTest(10)
	void samePriorityRegistersOfSameTypeArePickedBySeedPerNode() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "first").size("tags", 1))
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "second").size("tags", 2))
			.build();

		// when
		List<Order> actual = sut.giveMe(Customer.class, 50)
			.stream()
			.map(Customer::getOrder)
			.collect(Collectors.toList());

		// then
		then(actual).allSatisfy(order -> then(order.getTags()).hasSize(order.getName().equals("first") ? 1 : 2));
		then(actual).extracting(Order::getName).contains("first", "second").containsOnly("first", "second");
	}

	@RepeatedTest(10)
	void samePriorityAnnotationMatcherRegisterAndTypeRegisterArePickedBySeedPerNode() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "type").size("tags", 3))
			.register(vipRegister())
			.build();

		// when
		List<Customer> actual = sut.giveMe(Customer.class, 50);

		// then
		List<Order> vipOrders = actual.stream().map(Customer::getVipOrder).collect(Collectors.toList());
		then(vipOrders).allSatisfy(order -> then(order.getTags()).hasSize(order.getName().equals("vip") ? 1 : 3));
		then(vipOrders).extracting(Order::getName).contains("vip", "type").containsOnly("vip", "type");
		then(actual).allSatisfy(customer -> {
			then(customer.getOrder().getName()).isEqualTo("type");
			then(customer.getOrder().getTags()).hasSize(3);
		});
	}

	@Test
	void tiedRegisterPickIsDeterministicWithSameSeed() {
		// given
		long seed = 12345L;

		// when
		List<String> first = vipOrderNamesWithSeed(seed);
		List<String> second = vipOrderNamesWithSeed(seed);

		// then
		then(first).contains("vip", "type");
		then(second).isEqualTo(first);
	}

	@Test
	void tiedRegisterPickStaysWhetherAnotherRegisterRanksAboveOrBelowThem() {
		// given
		long seed = 12345L;

		// when
		List<String> belowTied = vipOrderNamesWithOrderRegisterOfPriority(seed, 9);
		List<String> aboveTied = vipOrderNamesWithOrderRegisterOfPriority(seed, 1);

		// then
		then(belowTied).contains("vip", "type", "named");
		then(aboveTied).isEqualTo(belowTied);
	}

	@RepeatedTest(10)
	void tiedRegistersDoNotMixDirectivesAtTheSameNode() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(
				new MatcherOperator<>(
					property -> property.getAnnotation(Vip.class).isPresent(),
					fm -> fm.giveMeBuilder(Order.class).set("name", "vip")
				)
			)
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).size("tags", 5))
			.build();

		// when
		List<Order> actual = sut.giveMe(Customer.class, 50)
			.stream()
			.map(Customer::getVipOrder)
			.collect(Collectors.toList());

		// then
		then(actual).allSatisfy(order -> then(order.getName().equals("vip")).isNotEqualTo(order.getTags().size() == 5));
		then(actual).anySatisfy(order -> then(order.getName()).isEqualTo("vip"));
		then(actual).anySatisfy(order -> then(order.getTags()).hasSize(5));
	}

	@RepeatedTest(10)
	void tiedRegistersArePickedForEachNodeOnItsOwn() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "first").size("tags", 1))
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "second").size("tags", 2))
			.build();

		// when
		List<Order> actual = sut.giveMeBuilder(OrderListHolder.class)
			.size("orders", 50)
			.sample()
			.getOrders();

		// then
		then(actual).allSatisfy(order -> then(order.getTags()).hasSize(order.getName().equals("first") ? 1 : 2));
		then(actual).extracting(Order::getName).contains("first", "second");
	}

	@RepeatedTest(10)
	void tiedTypeRegistersInstantiateArePickedForEachNodeOnItsOwn() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.objectIntrospector(ConstructorPropertiesArbitraryIntrospector.INSTANCE)
			.defaultNotNull(true)
			.register(
				Labeled.class,
				fm -> fm.giveMeBuilder(Labeled.class)
					.instantiate(Labeled.class, Instantiator.constructor().parameter(String.class))
			)
			.register(
				Labeled.class,
				fm -> fm.giveMeBuilder(Labeled.class)
					.instantiate(Labeled.class, Instantiator.constructor().parameter(long.class))
			)
			.build();

		// when
		List<String> actual = sut.giveMeBuilder(new TypeReference<List<Labeled>>() {
			})
			.size("$", 50)
			.sample()
			.stream()
			.map(Labeled::getOrigin)
			.collect(Collectors.toList());

		// then
		then(actual).contains("string", "long");
	}

	@RepeatedTest(10)
	void tiedRegistersDoNotMixInstantiateAndDirectivesAtTheSameNode() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.objectIntrospector(ConstructorPropertiesArbitraryIntrospector.INSTANCE)
			.defaultNotNull(true)
			.register(
				TextLabeled.class,
				fm -> fm.giveMeBuilder(TextLabeled.class)
					.instantiate(TextLabeled.class, Instantiator.constructor().parameter(String.class, "text"))
					.set("text", "first")
			)
			.register(
				TextLabeled.class,
				fm -> fm.giveMeBuilder(TextLabeled.class)
					.instantiate(
						TextLabeled.class,
						Instantiator.constructor().parameter(String.class, "text").parameter(long.class)
					)
					.set("text", "second")
			)
			.build();

		// when
		List<TextLabeled> actual = sut.giveMeBuilder(new TypeReference<List<TextLabeled>>() {
			})
			.size("$", 50)
			.sample();

		// then
		then(actual).allSatisfy(it -> then(it.getOrigin()).isEqualTo(it.getText().equals("first") ? "string" : "long"));
		then(actual).extracting(TextLabeled::getText).contains("first", "second");
	}

	@RepeatedTest(10)
	void tiedRegistersInsideOptionalElementsArePickedForEachElementConsistently() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "first").size("tags", 1))
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "second").size("tags", 2))
			.build();

		// when
		List<Order> actual = sut.giveMeBuilder(OptionalOrderListHolder.class)
			.size("orders", 50)
			.sample()
			.getOrders()
			.stream()
			.filter(Optional::isPresent)
			.map(Optional::get)
			.collect(Collectors.toList());

		// then
		then(actual).allSatisfy(order -> then(order.getTags()).hasSize(order.getName().equals("first") ? 1 : 2));
		then(actual).extracting(Order::getName).contains("first", "second");
	}

	@RepeatedTest(10)
	void tiedRegistersInsideMapValuesArePickedForEachValueConsistently() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "first").size("tags", 1))
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "second").size("tags", 2))
			.build();

		// when
		Collection<Order> actual = sut.giveMeBuilder(new TypeReference<Map<String, Order>>() {
			})
			.size("$", 30)
			.sample()
			.values();

		// then
		then(actual).allSatisfy(order -> then(order.getTags()).hasSize(order.getName().equals("first") ? 1 : 2));
		then(actual).extracting(Order::getName).contains("first", "second");
	}

	@RepeatedTest(10)
	void annotationMatcherRegisterAndTypeRegisterBothApplyOnDifferentPaths() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(
				new MatcherOperator<>(
					property -> property.getAnnotation(Vip.class).isPresent(),
					fm -> fm.giveMeBuilder(Order.class).set("name", "vip")
				),
				1
			)
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).size("tags", 3), 2)
			.build();

		// when
		Order actual = sut.giveMeOne(Customer.class).getVipOrder();

		// then
		then(actual.getName()).isEqualTo("vip");
		then(actual.getTags()).hasSize(3);
	}

	@RepeatedTest(10)
	void outerTypeRegisterPropertyWinsOverLaterAnnotationMatcherRegister() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("vipOrder.name", "outer"))
			.register(vipRegister())
			.build();

		// when
		Order actual = sut.giveMeOne(Customer.class).getVipOrder();

		// then
		then(actual.getName()).isEqualTo("outer");
		then(actual.getTags()).hasSize(1);
	}

	@RepeatedTest(10)
	void outerTypeRegisterPropertyWinsOverAnnotationMatcherRegisterWhenOuterIsNotSampleRoot() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("vipOrder.name", "outer"))
			.register(vipRegister())
			.build();

		// when
		Order actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getVipOrder();

		// then
		then(actual.getName()).isEqualTo("outer");
		then(actual.getTags()).hasSize(1);
	}

	@RepeatedTest(10)
	void higherPriorityAnnotationMatcherRegisterWinsOverOuterTypeRegisterProperty() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(vipRegister(), 1)
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("vipOrder.name", "outer"), 2)
			.build();

		// when
		Order actual = sut.giveMeOne(Customer.class).getVipOrder();

		// then
		then(actual.getName()).isEqualTo("vip");
		then(actual.getTags()).hasSize(1);
	}

	@RepeatedTest(10)
	void higherPriorityOuterRegisterSizeWinsOverInnerRegisterSize() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).size("order.tags", 1), 1)
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).size("tags", 2))
			.build();

		// when
		List<String> actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder().getTags();

		// then
		then(actual).hasSize(1);
	}

	@RepeatedTest(10)
	void higherPriorityInnerRegisterPropertyWinsOverOuterRegisterSetNull() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).setNull("order"))
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "inner"), 1)
			.build();

		// when
		Order actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder();

		// then
		then(actual).isNotNull();
		then(actual.getName()).isEqualTo("inner");
	}

	@RepeatedTest(10)
	void higherPriorityInnerRegisterPropertyWinsInsideOuterRegisterWholeValue() {
		// given
		Customer outer = outerCustomer();
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("$", outer), 2)
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "inner"), 1)
			.build();

		// when
		String actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder().getName();

		// then
		then(actual).isEqualTo("inner");
	}

	@RepeatedTest(10)
	void higherPriorityInnerRegisterThenApplyWinsInsideOuterRegisterThenApply() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(
				Customer.class,
				fm -> fm.giveMeBuilder(Customer.class).thenApply((it, builder) -> builder.set("order.name", "outer")),
				2
			)
			.register(
				Order.class,
				fm -> fm.giveMeBuilder(Order.class).thenApply((it, builder) -> builder.set("name", "inner")),
				1
			)
			.build();

		// when
		String actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder().getName();

		// then
		then(actual).isEqualTo("inner");
	}

	@RepeatedTest(10)
	void samePriorityOuterRegisterWholeValueWinsOverInnerRegisterProperty() {
		// given
		Customer outer = outerCustomer();
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("$", outer))
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "inner"))
			.build();

		// when
		String actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder().getName();

		// then
		then(actual).isEqualTo("outer");
	}

	@RepeatedTest(10)
	void higherPriorityInnerRegisterSizeWinsInsideOuterRegisterWholeValue() {
		// given
		Customer outer = outerCustomer();
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("$", outer), 2)
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).size("tags", 3), 1)
			.build();

		// when
		Order actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder();

		// then
		then(actual.getName()).isEqualTo("outer");
		then(actual.getTags()).hasSize(3);
		then(actual.getTags().get(0)).isEqualTo("outer");
	}

	@RepeatedTest(10)
	void higherPriorityInnerRegisterSizeWinsInsideOuterRegisterThenApply() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(
				Customer.class,
				fm -> fm.giveMeBuilder(Customer.class)
					.thenApply((it, builder) -> builder.set("order.tags", Collections.singletonList("outer"))),
				2
			)
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).size("tags", 3), 1)
			.build();

		// when
		List<String> actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder().getTags();

		// then
		then(actual).hasSize(3);
		then(actual.get(0)).isEqualTo("outer");
	}

	@RepeatedTest(10)
	void samePriorityOuterRegisterWholeValueWinsOverInnerRegisterSize() {
		// given
		Customer outer = outerCustomer();
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("$", outer))
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).size("tags", 3))
			.build();

		// when
		List<String> actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder().getTags();

		// then
		then(actual).containsExactly("outer");
	}

	@RepeatedTest(10)
	void rootScopeValueWinsOverHighestPriorityRegister() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "registered"), 0)
			.build();

		// when
		String actual = sut.giveMeBuilder(Customer.class)
			.set("order.name", "user")
			.sample()
			.getOrder()
			.getName();

		// then
		then(actual).isEqualTo("user");
	}

	@RepeatedTest(10)
	void higherPrioritySampleRootRegisterSizeWinsOverInnerRegisterSize() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).size("tags", 2), 5)
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).size("order.tags", 5), 1)
			.build();

		// when
		List<String> actual = sut.giveMeOne(Customer.class).getOrder().getTags();

		// then
		then(actual).hasSize(5);
	}

	@RepeatedTest(10)
	void higherPriorityInnerRegisterSizeWinsOverSampleRootRegisterSize() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).size("tags", 2), 1)
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).size("order.tags", 5), 5)
			.build();

		// when
		List<String> actual = sut.giveMeOne(Customer.class).getOrder().getTags();

		// then
		then(actual).hasSize(2);
	}

	@RepeatedTest(10)
	void higherPriorityInnerRegisterPropertyWinsOverSampleRootRegisterProperty() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("order.name", "outer"), 5)
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "inner"), 1)
			.build();

		// when
		String actual = sut.giveMeOne(Customer.class).getOrder().getName();

		// then
		then(actual).isEqualTo("inner");
	}

	@RepeatedTest(10)
	void higherPriorityInnerRegisterSetNullWinsOverSampleRootRegisterSetNotNull() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).setNotNull("order.name"), 5)
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).setNull("name"), 1)
			.build();

		// when
		String actual = sut.giveMeOne(Customer.class).getOrder().getName();

		// then
		then(actual).isNull();
	}

	@RepeatedTest(10)
	void higherPriorityInnerRegisterWholeValueNullWinsOverSampleRootRegisterSetNotNull() {
		// given
		Order inner = new Order();
		inner.setTags(Collections.singletonList("inner"));
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).setNotNull("order.name"), 5)
			.register(Order.class, fm -> fm.giveMeBuilder(inner), 1)
			.build();

		// when
		Order actual = sut.giveMeOne(Customer.class).getOrder();

		// then
		then(actual.getName()).isNull();
		then(actual.getTags()).containsExactly("inner");
	}

	@RepeatedTest(10)
	void higherPriorityInnerRegisterWholeValueNullWinsOverOuterRegisterSetNotNull() {
		// given
		Order inner = new Order();
		inner.setTags(Collections.singletonList("inner"));
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).setNotNull("order.name"), 5)
			.register(Order.class, fm -> fm.giveMeBuilder(inner), 1)
			.build();

		// when
		Order actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder();

		// then
		then(actual.getName()).isNull();
		then(actual.getTags()).containsExactly("inner");
	}

	@RepeatedTest(10)
	void samePriorityOuterRegisterSetNotNullWinsOverInnerRegisterWholeValueNull() {
		// given
		Order inner = new Order();
		inner.setTags(Collections.singletonList("inner"));
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).setNotNull("order.name"))
			.register(Order.class, fm -> fm.giveMeBuilder(inner))
			.build();

		// when
		String actual = sut.giveMeOne(Customer.class).getOrder().getName();

		// then
		then(actual).isNotNull();
	}

	@RepeatedTest(10)
	void higherPriorityOuterRegisterWholeValueWinsOverLowerPriorityInnerRegisterProperty() {
		// given
		Customer outer = outerCustomer();
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("$", outer), 1)
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "inner"), 5)
			.build();

		// when
		Order actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder();

		// then
		then(actual.getName()).isEqualTo("outer");
		then(actual.getTags()).containsExactly("outer");
	}

	@RepeatedTest(10)
	void laterPropertyOfSameRegisterWinsInsideItsEarlierValue() {
		// given
		Order order = new Order();
		order.setName("earlier");
		order.setTags(Collections.singletonList("earlier"));
		FixtureMonkey sut = fixtureMonkey()
			.register(
				Customer.class,
				fm -> fm.giveMeBuilder(Customer.class).set("order", order).set("order.name", "later")
			)
			.build();

		// when
		Order actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder();

		// then
		then(actual.getName()).isEqualTo("later");
		then(actual.getTags()).containsExactly("earlier");
	}

	@RepeatedTest(10)
	void samePriorityRegisterValueAndRegisterPropertyAtSameNodeArePickedBySeedPerNode() {
		// given
		Order order = new Order();
		order.setName("earlier");
		order.setTags(Collections.singletonList("earlier"));
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("order", order))
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("order.name", "later"))
			.build();

		// when
		List<Order> actual = sut.giveMe(CustomerHolder.class, 50)
			.stream()
			.map(holder -> holder.getCustomer().getOrder())
			.collect(Collectors.toList());

		// then
		then(actual).allSatisfy(it -> {
			if ("later".equals(it.getName())) {
				then(it.getTags()).isNotEqualTo(Collections.singletonList("earlier"));
			} else {
				then(it.getName()).isEqualTo("earlier");
				then(it.getTags()).containsExactly("earlier");
			}
		});
		then(actual).extracting(Order::getName).contains("earlier", "later");
	}

	@RepeatedTest(10)
	void samePriorityInnerRegisterSizeWinsOverOuterRegisterSize() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).size("order.tags", 5))
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).size("tags", 2))
			.build();

		// when
		List<String> actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder().getTags();

		// then
		then(actual).hasSize(2);
	}

	@RepeatedTest(10)
	void rootExactElementDeclaredAfterRootWildcardWinsInsideRegisterWholeValue() {
		// given
		Customer outer = outerCustomer();
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("$", outer))
			.build();

		// when
		List<String> actual = sut.giveMeBuilder(CustomerHolder.class)
			.set("customer.order.tags[*]", "wildcard")
			.set("customer.order.tags[0]", "exact")
			.sample()
			.getCustomer()
			.getOrder()
			.getTags();

		// then
		then(actual).containsExactly("exact");
	}

	@RepeatedTest(10)
	void higherPriorityInnerRegisterWholeNullWinsOverOuterRegisterProperty() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).setNull("$"), 1)
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("order.name", "outer"), 5)
			.build();

		// when
		Order actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder();

		// then
		then(actual).isNull();
	}

	@RepeatedTest(10)
	void higherPriorityInnerRegisterValueWinsOverOuterRegisterValueWhenRootSetsBelow() {
		// given
		Order outerOrder = new Order();
		outerOrder.setName("outer");
		Order innerOrder = new Order();
		innerOrder.setName("inner");
		FixtureMonkey sut = fixtureMonkey()
			.register(
				CustomerHolder.class,
				fm -> fm.giveMeBuilder(CustomerHolder.class).set("customer.order", outerOrder),
				5
			)
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("order", innerOrder), 1)
			.build();

		// when
		Order actual = sut.giveMeBuilder(CustomerHolder.class)
			.set("customer.order.tags", Collections.singletonList("root"))
			.sample()
			.getCustomer()
			.getOrder();

		// then
		then(actual.getName()).isEqualTo("inner");
		then(actual.getTags()).containsExactly("root");
	}

	@RepeatedTest(10)
	void higherPriorityInnerRegisterSizeWinsOverLowerPriorityOuterRegisterElement() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).size("tags", 1), 1)
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("order.tags[2]", "outer"), 5)
			.build();

		// when
		List<String> actual = sut.giveMeOne(Customer.class).getOrder().getTags();

		// then
		then(actual).hasSize(1);
	}

	@RepeatedTest(10)
	void samePriorityRegisterValueAndRegisterCustomizerArePickedBySeedPerNode() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(
				Order.class,
				fm -> fm.giveMeBuilder(Order.class)
					.<String>customizeProperty(typedString("name"), it -> it.map(name -> name + "!"))
			)
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "later"))
			.build();

		// when
		List<String> actual = sut.giveMe(Customer.class, 50)
			.stream()
			.map(customer -> customer.getOrder().getName())
			.collect(Collectors.toList());

		// then
		then(actual).allSatisfy(it -> {
			if (!"later".equals(it)) {
				then(it).endsWith("!").isNotEqualTo("later!");
			}
		});
		then(actual).contains("later").anySatisfy(it -> then(it).endsWith("!"));
	}

	@RepeatedTest(10)
	void registerSizeDeclaredAfterContainerValueWins() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(
				Order.class,
				fm -> fm.giveMeBuilder(Order.class).set("tags", Collections.singletonList("a")).size("tags", 3)
			)
			.build();

		// when
		List<String> actual = sut.giveMeOne(Customer.class).getOrder().getTags();

		// then
		then(actual).hasSize(3);
	}

	@RepeatedTest(10)
	void registerContainerValueDeclaredAfterSizeWins() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(
				Order.class,
				fm -> fm.giveMeBuilder(Order.class).size("tags", 3).set("tags", Collections.singletonList("a"))
			)
			.build();

		// when
		List<String> actual = sut.giveMeOne(Customer.class).getOrder().getTags();

		// then
		then(actual).containsExactly("a");
	}

	@RepeatedTest(10)
	void registerAppliesToArrayElements() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "registered"))
			.build();

		// when
		Order[] actual = sut.giveMeBuilder(OrderArray.class).size("orders", 2).sample().getOrders();

		// then
		then(actual).hasSize(2).allSatisfy(order -> then(order.getName()).isEqualTo("registered"));
	}

	@RepeatedTest(10)
	void registerAppliesToElementsOfRootArray() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "registered"))
			.build();

		// when
		Order[] actual = sut.giveMeBuilder(Order[].class).size("$", 2).sample();

		// then
		then(actual).hasSize(2).allSatisfy(order -> then(order.getName()).isEqualTo("registered"));
	}

	@RepeatedTest(10)
	void rootWildcardSizeWinsOverInnerRegisterSize() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).size("tags", 2))
			.build();

		// when
		List<Order> actual = sut.giveMeBuilder(OrderList.class)
			.size("orders", 2)
			.size("orders[*].tags", 4)
			.sample()
			.getOrders();

		// then
		then(actual).allSatisfy(order -> then(order.getTags()).hasSize(4));
	}

	@RepeatedTest(10)
	void registeredValueIsKeptWhenMatcherWithLowerPriorityNumberIsRegistered() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "registered"))
			.register(
				new MatcherOperator<>(
					property -> "price".equals(property.getName()),
					fm -> fm.giveMeBuilder(Long.class).set("$", 5L)
				),
				0
			)
			.build();

		// when
		String actual = sut.giveMeOne(Order.class).getName();

		// then
		then(actual).isEqualTo("registered");
	}

	@RepeatedTest(10)
	void registeredValueWithUserTypeArgumentIsKeptBesidePropertyRegisteredWithLowerPriorityNumber() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(TypeHolder.class, fm -> fm.giveMeBuilder(TypeHolder.class).set("type", Order.class))
			.register(UUID.class, fm -> fm.giveMeBuilder(UUID.class).set("$", new UUID(0, 0)), 0)
			.build();

		// when
		Class<Order> actual = sut.giveMeOne(TypeHolder.class).getType();

		// then
		then(actual).isEqualTo(Order.class);
	}

	@Test
	void wholeValueIsKeptWhenTypeRegisteredWithLowerPriorityNumberSitsOutsideIt() {
		// given
		Order order = new Order();
		order.setName("registered");
		OrderList registered = new OrderList();
		registered.setOrders(Arrays.asList(order, order));
		FixtureMonkey sut = fixtureMonkey()
			.register(OrderList.class, fm -> fm.giveMeBuilder(registered))
			.register(UUID.class, fm -> fm.giveMeBuilder(UUID.class).set("$", new UUID(0, 0)), 0)
			.build();

		// when
		List<OrderList> actual = sut.giveMeBuilder(OrderListAndIdHolder.class)
			.sampleList(50)
			.stream()
			.map(OrderListAndIdHolder::getOrderList)
			.collect(Collectors.toList());

		// then
		then(actual).allSatisfy(it -> then(it).isEqualTo(registered));
	}

	@RepeatedTest(10)
	void registerElementContainerValueDeclaredAfterWildcardSizeWins() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(
				OrderList.class,
				fm -> fm.giveMeBuilder(OrderList.class)
					.size("orders", 2)
					.size("orders[*].tags", 3)
					.set("orders[0].tags", Collections.singletonList("a"))
			)
			.build();

		// when
		List<Order> actual = sut.giveMeOne(OrderList.class).getOrders();

		// then
		then(actual.get(0).getTags()).containsExactly("a");
		then(actual.get(1).getTags()).hasSize(3);
	}

	@RepeatedTest(10)
	void registerWildcardSizeDeclaredAfterElementContainerValueWins() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(
				OrderList.class,
				fm -> fm.giveMeBuilder(OrderList.class)
					.size("orders", 2)
					.set("orders[0].tags", Collections.singletonList("a"))
					.size("orders[*].tags", 3)
			)
			.build();

		// when
		List<Order> actual = sut.giveMeOne(OrderList.class).getOrders();

		// then
		then(actual).allSatisfy(order -> then(order.getTags()).hasSize(3));
	}

	@RepeatedTest(10)
	void registerSizeDeclaredLastWinsAmongAlternatingSizesAndContainerValues() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(
				Order.class,
				fm -> fm.giveMeBuilder(Order.class)
					.set("tags", Collections.singletonList("a"))
					.size("tags", 3)
					.set("tags", Arrays.asList("b", "c"))
					.size("tags", 5)
			)
			.build();

		// when
		List<String> actual = sut.giveMeOne(Customer.class).getOrder().getTags();

		// then
		then(actual).hasSize(5);
	}

	@RepeatedTest(10)
	void registerSetNotNullDeclaredAfterWholeValueWinsOverItsNullField() {
		// given
		Order order = new Order();
		order.setTags(Collections.singletonList("value"));
		FixtureMonkey sut = fixtureMonkey()
			.register(
				Customer.class,
				fm -> fm.giveMeBuilder(Customer.class).set("order", order).setNotNull("order.name")
			)
			.build();

		// when
		Order actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder();

		// then
		then(actual.getName()).isNotNull();
		then(actual.getTags()).containsExactly("value");
	}

	@RepeatedTest(10)
	void registerElementOutOfSizeDeclaredAfterSizeIsIgnored() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).size("tags", 1).set("tags[2]", "x"))
			.build();

		// when
		List<String> actual = sut.giveMeOne(Customer.class).getOrder().getTags();

		// then
		then(actual).hasSize(1);
		then(actual).doesNotContain("x");
	}

	@RepeatedTest(10)
	void registerElementOutOfSizeDeclaredBeforeSizeIsIgnored() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("tags[2]", "x").size("tags", 1))
			.build();

		// when
		List<String> actual = sut.giveMeOne(Customer.class).getOrder().getTags();

		// then
		then(actual).hasSize(1);
		then(actual).doesNotContain("x");
	}

	@RepeatedTest(10)
	void higherPriorityRegisterElementDoesNotGrowContainerSizedByOtherRegister() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).size("order.tags", 1), 5)
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("tags[2]", "x"), 1)
			.build();

		// when
		List<String> actual = sut.giveMeOne(Customer.class).getOrder().getTags();

		// then
		then(actual).hasSize(1);
		then(actual).doesNotContain("x");
	}

	@RepeatedTest(10)
	void registerContainerValueGrowsContainerToItsElements() {
		// given
		List<String> tags = Arrays.asList("a", "b", "c", "d", "e");
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("tags", tags))
			.build();

		// when
		List<String> actual = sut.giveMeOne(Customer.class).getOrder().getTags();

		// then
		then(actual).isEqualTo(tags);
	}

	@RepeatedTest(10)
	void registerObjectValueGrowsContainerInsideItToItsElements() {
		// given
		List<String> tags = Arrays.asList("a", "b", "c", "d", "e");
		Order order = new Order();
		order.setName("value");
		order.setTags(tags);
		FixtureMonkey sut = fixtureMonkey()
			.register(Customer.class, fm -> fm.giveMeBuilder(Customer.class).set("order", order))
			.build();

		// when
		Order actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder();

		// then
		then(actual.getName()).isEqualTo("value");
		then(actual.getTags()).isEqualTo(tags);
	}

	@RepeatedTest(10)
	void sampledBuilderContainerValueGrowsContainerToItsElements() {
		// given
		List<String> tags = Arrays.asList("a", "b", "c", "d", "e");

		// when
		List<String> actual = fixtureMonkey().build()
			.giveMeBuilder(Customer.class)
			.set("order.tags", tags)
			.sample()
			.getOrder()
			.getTags();

		// then
		then(actual).isEqualTo(tags);
	}

	@RepeatedTest(10)
	void registerElementAppliesInsideContainerSizedBySampledBuilder() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("tags[2]", "x"))
			.build();

		// when
		List<String> actual = sut.giveMeBuilder(Customer.class)
			.size("order.tags", 3)
			.sample()
			.getOrder()
			.getTags();

		// then
		then(actual).hasSize(3);
		then(actual.get(2)).isEqualTo("x");
	}

	@RepeatedTest(10)
	void registerJustValueIgnoresLaterPropertyInsideIt() {
		// given
		Order order = new Order();
		order.setName("just");
		order.setTags(Collections.singletonList("just"));
		FixtureMonkey sut = fixtureMonkey()
			.register(
				Customer.class,
				fm -> fm.giveMeBuilder(Customer.class).set("order", Values.just(order)).set("order.name", "later")
			)
			.build();

		// when
		Order actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder();

		// then
		then(actual.getName()).isEqualTo("just");
		then(actual.getTags()).containsExactly("just");
	}

	@RepeatedTest(10)
	void registerJustValueIgnoresLaterSizeInsideIt() {
		// given
		Order order = new Order();
		order.setName("just");
		order.setTags(Collections.singletonList("just"));
		FixtureMonkey sut = fixtureMonkey()
			.register(
				Customer.class,
				fm -> fm.giveMeBuilder(Customer.class).set("order", Values.just(order)).size("order.tags", 3)
			)
			.build();

		// when
		List<String> actual = sut.giveMeOne(CustomerHolder.class).getCustomer().getOrder().getTags();

		// then
		then(actual).containsExactly("just");
	}

	@RepeatedTest(10)
	void registerOptionalValueKeepsItsValueWhenSizeIsDeclaredAfterIt() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(
				OptionalHolder.class,
				fm -> fm.giveMeBuilder(OptionalHolder.class).set("value", Optional.of("a")).size("value", 0)
			)
			.build();

		// when
		Optional<String> actual = sut.giveMeOne(OptionalHolderHolder.class).getHolder().getValue();

		// then
		then(actual).contains("a");
	}

	@RepeatedTest(10)
	void registerOptionalElementKeepsItsValueWhenWildcardSizeIsDeclaredAfterIt() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(
				OptionalListHolder.class,
				fm -> fm.giveMeBuilder(OptionalListHolder.class)
					.size("values", 1)
					.set("values[0]", Optional.of("a"))
					.size("values[*]", 0)
			)
			.build();

		// when
		List<Optional<String>> actual = sut.giveMeOne(OptionalHolderHolder.class).getListHolder().getValues();

		// then
		then(actual).containsExactly(Optional.of("a"));
	}

	@RepeatedTest(10)
	void registerSetNullDeclaredAfterSetNotNullWins() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).setNotNull("name").setNull("name"))
			.build();

		// when
		String actual = sut.giveMeOne(Customer.class).getOrder().getName();

		// then
		then(actual).isNull();
	}

	@RepeatedTest(10)
	void higherPriorityInnerRegisterInstantiateWinsOverSampleRootRegisterInstantiate() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.objectIntrospector(ConstructorPropertiesArbitraryIntrospector.INSTANCE)
			.defaultNotNull(true)
			.register(
				LabeledHolder.class,
				fm -> fm.giveMeBuilder(LabeledHolder.class)
					.instantiate(Labeled.class, Instantiator.constructor().parameter(String.class)),
				5
			)
			.register(
				Labeled.class,
				fm -> fm.giveMeBuilder(Labeled.class)
					.instantiate(Labeled.class, Instantiator.constructor().parameter(long.class)),
				1
			)
			.build();

		// when
		String actual = sut.giveMeOne(LabeledHolder.class).getLabeled().getOrigin();

		// then
		then(actual).isEqualTo("long");
	}

	@RepeatedTest(10)
	void samePrioritySampleRootRegisterInstantiateWinsOverInnerRegisterInstantiate() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.objectIntrospector(ConstructorPropertiesArbitraryIntrospector.INSTANCE)
			.defaultNotNull(true)
			.register(
				LabeledHolder.class,
				fm -> fm.giveMeBuilder(LabeledHolder.class)
					.instantiate(Labeled.class, Instantiator.constructor().parameter(String.class))
			)
			.register(
				Labeled.class,
				fm -> fm.giveMeBuilder(Labeled.class)
					.instantiate(Labeled.class, Instantiator.constructor().parameter(long.class))
			)
			.build();

		// when
		String actual = sut.giveMeOne(LabeledHolder.class).getLabeled().getOrigin();

		// then
		then(actual).isEqualTo("string");
	}

	@RepeatedTest(10)
	void higherPriorityRegisterWinsRegardlessOfDeclarationOrder() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "prior").size("tags", 1), 1)
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "later").size("tags", 2))
			.build();

		// when
		Order actual = sut.giveMeOne(Customer.class).getOrder();

		// then
		then(actual.getName()).isEqualTo("prior");
		then(actual.getTags()).hasSize(1);
	}

	@RepeatedTest(10)
	void higherPriorityValueSkipsLowerPriorityCustomizer() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "prior"), 1)
			.register(
				Order.class,
				fm -> fm.giveMeBuilder(Order.class)
					.<String>customizeProperty(typedString("name"), it -> it.map(name -> name + "!")),
				2
			)
			.build();

		// when
		String actual = sut.giveMeOne(Customer.class).getOrder().getName();

		// then
		then(actual).isEqualTo("prior");
	}

	@RepeatedTest(10)
	void lowerPriorityValueTakesHigherPriorityCustomizer() {
		// given
		FixtureMonkey sut = fixtureMonkey()
			.register(
				Order.class,
				fm -> fm.giveMeBuilder(Order.class)
					.<String>customizeProperty(typedString("name"), it -> it.map(name -> name + "!")),
				1
			)
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "later"), 2)
			.build();

		// when
		String actual = sut.giveMeOne(Customer.class).getOrder().getName();

		// then
		then(actual).isEqualTo("later!");
	}

	@RepeatedTest(10)
	void rootSizeInsideRegisteredThenApplyValueIsSameForSameSeed() {
		// given
		long seed = 777L;

		// when
		List<List<String>> first = rootSizedValuesOfRegisteredThenApply(seed);
		List<List<String>> second = rootSizedValuesOfRegisteredThenApply(seed);

		// then
		then(first).allSatisfy(values -> then(values).hasSize(2));
		then(second).isEqualTo(first);
	}

	@RepeatedTest(10)
	void rootSizeKeepsElementsOfRegisteredThenApplyValue() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(
				StringListWrapper.class,
				fm -> fm.giveMeBuilder(StringListWrapper.class)
					.thenApply((it, builder) -> builder.set("values", Collections.singletonList("registered")))
			)
			.build();

		// when
		List<String> actual = sut.giveMeBuilder(StringListWrapper.class)
			.size("values", 2)
			.sample()
			.getValues();

		// then
		then(actual).hasSize(2);
		then(actual.get(0)).isEqualTo("registered");
	}

	@RepeatedTest(10)
	void rootSizeKeepsElementsOfRegisteredLazyWholeValue() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(true)
			.register(
				StringListWrapper.class,
				fm -> fm.giveMeBuilder(StringListWrapper.class)
					.setLazy("$", () -> {
						StringListWrapper registered = new StringListWrapper();
						registered.setValues(Collections.singletonList("registered"));
						return registered;
					})
			)
			.build();

		// when
		List<String> actual = sut.giveMeBuilder(StringListWrapper.class)
			.size("values", 2)
			.sample()
			.getValues();

		// then
		then(actual).hasSize(2);
		then(actual.get(0)).isEqualTo("registered");
	}

	@Test
	void registeredThenApplyRunsOncePerSampleUnderRootSize() {
		// given
		AtomicInteger thenApplyCount = new AtomicInteger();
		FixtureMonkey sut = FixtureMonkey.builder()
			.register(
				StringListWrapper.class,
				fm -> fm.giveMeBuilder(StringListWrapper.class)
					.thenApply((it, builder) -> builder.size("values", 1))
					.thenApply((it, builder) -> thenApplyCount.incrementAndGet())
			)
			.build();

		// when
		sut.giveMeBuilder(StringListWrapper.class)
			.size("values", 2)
			.sampleList(100);

		// then
		then(thenApplyCount).hasValue(100);
	}

	private static List<List<String>> rootSizedValuesOfRegisteredThenApply(long seed) {
		FixtureMonkey sut = FixtureMonkey.builder()
			.seed(seed)
			.register(
				StringListWrapper.class,
				fm -> fm.giveMeBuilder(StringListWrapper.class)
					.size("values", 1)
					.thenApply((it, builder) -> {
					})
			)
			.build();
		return sut.giveMeBuilder(StringListWrapper.class)
			.size("values", 2)
			.sampleList(20)
			.stream()
			.map(StringListWrapper::getValues)
			.collect(Collectors.toList());
	}

	private static FixtureMonkeyBuilder fixtureMonkey() {
		return FixtureMonkey.builder()
			.objectIntrospector(FieldReflectionArbitraryIntrospector.INSTANCE)
			.defaultNotNull(true);
	}

	private static Customer outerCustomer() {
		Order order = new Order();
		order.setName("outer");
		order.setTags(Collections.singletonList("outer"));
		Customer customer = new Customer();
		customer.setOrder(order);
		return customer;
	}

	private static List<String> vipOrderNamesWithSeed(long seed) {
		FixtureMonkey sut = fixtureMonkey()
			.seed(seed)
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "type"))
			.register(vipRegister())
			.build();
		return sut.giveMe(Customer.class, 30)
			.stream()
			.map(it -> it.getVipOrder().getName())
			.collect(Collectors.toList());
	}

	private static List<String> vipOrderNamesWithOrderRegisterOfPriority(long seed, int orderRegisterPriority) {
		FixtureMonkey sut = fixtureMonkey()
			.seed(seed)
			.register(Order.class, fm -> fm.giveMeBuilder(Order.class).set("name", "type"), 5)
			.register(vipRegister(), 5)
			.register(
				new MatcherOperator<>(
					property -> "vipOrder".equals(property.getName()),
					fm -> fm.giveMeBuilder(Order.class).set("name", "named")
				),
				5
			)
			.register(
				new MatcherOperator<>(
					property -> "order".equals(property.getName()),
					fm -> fm.giveMeBuilder(Order.class).size("tags", 2)
				),
				orderRegisterPriority
			)
			.build();
		return sut.giveMe(Customer.class, 30)
			.stream()
			.map(it -> it.getVipOrder().getName())
			.collect(Collectors.toList());
	}

	private static MatcherOperator<Function<FixtureMonkey, ? extends ArbitraryBuilder<?>>> vipRegister() {
		return new MatcherOperator<>(
			property -> property.getAnnotation(Vip.class).isPresent(),
			fm -> fm.giveMeBuilder(Order.class).set("name", "vip").size("tags", 1)
		);
	}

	@Data
	public static class ListHolder {
		private List<String> names;
		private List<List<String>> nested;
	}

	@Data
	public static class ContainerHolder {
		private Set<String> set;
		private Map<String, String> map;
	}

	@Data
	public static class InterfaceHolder {
		private Named named;
		private List<Named> names;
	}

	public interface Named {
		String getName();
	}

	@Data
	public static class NamedImpl implements Named {
		private String name;
	}

	@Retention(RetentionPolicy.RUNTIME)
	@Target(ElementType.FIELD)
	public @interface Vip {
	}

	@Data
	public static class Customer {
		@Vip
		private Order vipOrder;
		private Order order;
	}

	@Data
	public static class CustomerHolder {
		private Customer customer;
	}

	@Data
	public static class OptionalOrderListHolder {
		private List<Optional<Order>> orders;
	}

	@Data
	public static class OrderListHolder {
		private List<Order> orders;
	}

	@Data
	public static class OrderList {
		private List<Order> orders;
	}

	@Data
	public static class TypeHolder {
		private Class<Order> type;
		private UUID id;
	}

	@Data
	public static class OrderListAndIdHolder {
		private OrderList orderList;
		private UUID id;
	}

	@Data
	public static class OrderArray {
		private Order[] orders;
	}

	@Data
	public static class OptionalHolder {
		private Optional<String> value;
	}

	@Data
	public static class OptionalListHolder {
		private List<Optional<String>> values;
	}

	@Data
	public static class OptionalHolderHolder {
		private OptionalHolder holder;
		private OptionalListHolder listHolder;
	}

	@Data
	public static class Order {
		private String name;
		private List<String> tags;
	}

	public static class Labeled {
		private final String origin;

		@ConstructorProperties("number")
		public Labeled(int number) {
			this.origin = "int";
		}

		public Labeled(String text) {
			this.origin = "string";
		}

		public Labeled(long number) {
			this.origin = "long";
		}

		public String getOrigin() {
			return origin;
		}
	}

	public static class TextLabeled {
		private final String origin;
		private final String text;

		public TextLabeled(String text) {
			this.origin = "string";
			this.text = text;
		}

		public TextLabeled(String text, long number) {
			this.origin = "long";
			this.text = text;
		}

		public String getOrigin() {
			return origin;
		}

		public String getText() {
			return text;
		}
	}

	public static class LabeledHolder {
		private final Labeled labeled;

		@ConstructorProperties("labeled")
		public LabeledHolder(Labeled labeled) {
			this.labeled = labeled;
		}

		public Labeled getLabeled() {
			return labeled;
		}
	}
}
