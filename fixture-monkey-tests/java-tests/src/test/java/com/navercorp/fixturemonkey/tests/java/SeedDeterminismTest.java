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

package com.navercorp.fixturemonkey.tests.java;

import static java.util.stream.Collectors.toList;
import static org.assertj.core.api.BDDAssertions.then;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import net.jqwik.api.Arbitraries;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;

import lombok.Data;

import com.navercorp.fixturemonkey.ArbitraryBuilder;
import com.navercorp.fixturemonkey.FixtureMonkey;
import com.navercorp.fixturemonkey.api.arbitrary.CombinableArbitrary;
import com.navercorp.fixturemonkey.api.generator.ArbitraryContainerInfo;
import com.navercorp.fixturemonkey.api.generator.ArbitraryGenerator;
import com.navercorp.fixturemonkey.api.generator.ContainerProperty;
import com.navercorp.fixturemonkey.api.generator.ContainerPropertyGenerator;
import com.navercorp.fixturemonkey.api.introspector.ArbitraryIntrospector;
import com.navercorp.fixturemonkey.api.introspector.ArbitraryIntrospectorResult;
import com.navercorp.fixturemonkey.api.plugin.InterfacePlugin;
import com.navercorp.fixturemonkey.api.property.DefaultContainerElementProperty;
import com.navercorp.fixturemonkey.api.property.Property;
import com.navercorp.fixturemonkey.api.property.TypeParameterProperty;
import com.navercorp.fixturemonkey.api.random.SeedClaim;
import com.navercorp.fixturemonkey.api.type.TypeReference;
import com.navercorp.fixturemonkey.jackson.plugin.JacksonPlugin;
import com.navercorp.fixturemonkey.tests.java.specs.JacksonSpecs.JsonTypeInfoIdName;

class SeedDeterminismTest {
	private static final long SEED = 20260925L;
	private static final int SAMPLE_SIZE = 20;

	private static final ObjectMapper OBJECT_MAPPER = JsonMapper.builder()
		.enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
		.enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
		.build();

	private static final Map<String, Function<FixtureMonkey, Object>> SCENARIOS = scenarios();

	private static final ContainerPropertyGenerator POCKET_SIZE_DRAWN_BY_GENERATOR = context -> {
		Property property = context.getProperty();
		int size = SeedClaim.current().nextInt(10);
		List<Property> elements = new ArrayList<>();
		for (int index = 0; index < size; index++) {
			elements.add(new DefaultContainerElementProperty(
				property,
				new TypeParameterProperty(new TypeReference<String>() {
				}.getJvmType()),
				index,
				index
			));
		}
		return new ContainerProperty(elements, new ArbitraryContainerInfo(size, size));
	};

	private static final ArbitraryIntrospector POCKET_INTROSPECTOR = context -> {
		if (context.getResolvedType() != Pocket.class) {
			return ArbitraryIntrospectorResult.NOT_INTROSPECTED;
		}
		return new ArbitraryIntrospectorResult(
			CombinableArbitrary.containerBuilder()
				.elements(context.getElementCombinableArbitraryList())
				.build(elements -> new Pocket(elements.size()))
		);
	};

	private static final ArbitraryIntrospector GRADE_PICKED_ON_INTROSPECTION = context -> {
		Grade picked = Grade.values()[SeedClaim.current().nextInt(Grade.values().length)];
		return new ArbitraryIntrospectorResult(CombinableArbitrary.from(picked));
	};

	@Test
	void sameSeedGivesSameResultAcrossInstances() {
		// given
		Map<String, String> first = dumpEachWithNewInstance(SEED);

		// when
		Map<String, String> second = dumpEachWithNewInstance(SEED);

		// then
		then(mismatchedScenarios(first, second)).isEmpty();
	}

	@Test
	void sameSeedGivesSameResultWhenCachesAreWarm() {
		// given
		Map<String, String> cold = new LinkedHashMap<>();
		Map<String, String> warm = new LinkedHashMap<>();

		// when
		SCENARIOS.forEach((name, scenario) -> {
			FixtureMonkey fixtureMonkey = newFixtureMonkey(SEED);
			try (SeedClaim ignored = SeedClaim.establish(SEED)) {
				cold.put(name, dump(scenario.apply(fixtureMonkey)));
			}
			try (SeedClaim ignored = SeedClaim.establish(SEED)) {
				warm.put(name, dump(scenario.apply(fixtureMonkey)));
			}
		});

		// then
		then(mismatchedScenarios(cold, warm)).isEmpty();
	}

	@Test
	void sizeDecisionDoesNotDependOnOtherDecisions() {
		// given
		List<List<Integer>> plain = newNotNullFixtureMonkey(SEED).giveMeBuilder(Order.class)
			.sampleList(SAMPLE_SIZE)
			.stream()
			.map(SeedDeterminismTest::containerSizesExceptItems)
			.collect(toList());

		// when
		List<List<Integer>> itemsSized = newNotNullFixtureMonkey(SEED).giveMeBuilder(Order.class)
			.size("items", 2)
			.sampleList(SAMPLE_SIZE)
			.stream()
			.map(SeedDeterminismTest::containerSizesExceptItems)
			.collect(toList());

		// then
		then(itemsSized).isEqualTo(plain);
	}

	@Test
	void explicitSizeRangeIsDeterministic() {
		// given
		List<Integer> first = itemSizes(newNotNullFixtureMonkey(SEED));

		// when
		List<Integer> second = itemSizes(newNotNullFixtureMonkey(SEED));

		// then
		then(second).isEqualTo(first);
	}

	@Test
	void explicitSizeRangeDoesNotDependOnElementClass() {
		// given
		List<Integer> stringValueSizes = valueSizesOf(new TypeReference<GenericBox<String>>() {
		});

		// when
		List<Integer> integerValueSizes = valueSizesOf(new TypeReference<GenericBox<Integer>>() {
		});

		// then
		then(integerValueSizes).isEqualTo(stringValueSizes);
	}

	@Test
	void builderResultDoesNotDependOnOtherBuildersSampling() {
		// given
		List<String> alone = shapesOfBuilderB(0);

		// when
		List<String> afterOtherBuilderSampled = shapesOfBuilderB(5);

		// then
		then(afterOtherBuilderSampled).isEqualTo(alone);
	}

	@Test
	void valuesDoNotDependOnOtherBuildersSampling() {
		// given
		String alone = valuesOfBuilderB(0);

		// when
		String afterOtherBuilderSampled = valuesOfBuilderB(5);

		// then
		then(afterOtherBuilderSampled).isEqualTo(alone);
	}

	@Test
	void valuesDoNotDependOnOtherFieldsBeingSet() {
		// given
		List<String> plain = newFixtureMonkey(SEED).giveMeBuilder(Profile.class)
			.sampleList(SAMPLE_SIZE)
			.stream()
			.map(profile -> profile.getName() + profile.getTags())
			.collect(toList());

		// when
		List<String> countSet = newFixtureMonkey(SEED).giveMeBuilder(Profile.class)
			.set("count", 7)
			.sampleList(SAMPLE_SIZE)
			.stream()
			.map(profile -> profile.getName() + profile.getTags())
			.collect(toList());

		// then
		then(countSet).isEqualTo(plain);
	}

	@Test
	void valuesOfEveryKindDoNotDependOnOtherBuildersSampling() {
		// given
		String alone = orderValuesOfBuilderB(0);

		// when
		String afterOtherBuilderSampled = orderValuesOfBuilderB(5);

		// then
		then(afterOtherBuilderSampled).isEqualTo(alone);
	}

	@Test
	void fixedSizesDoNotDependOnOtherBuildersBeingFixed() {
		// given
		List<Integer> alone = fixedSizesOfBuilderB(false);

		// when
		List<Integer> afterOtherBuilderFixed = fixedSizesOfBuilderB(true);

		// then
		then(afterOtherBuilderFixed).isEqualTo(alone);
	}

	@Test
	void unspecifiedFixedSizesDoNotDependOnOtherBuildersBeingFixed() {
		// given
		List<Integer> alone = unspecifiedFixedSizesOfBuilderB(false);

		// when
		List<Integer> afterOtherBuilderFixed = unspecifiedFixedSizesOfBuilderB(true);

		// then
		then(afterOtherBuilderFixed).isEqualTo(alone);
	}

	@Test
	void thenApplySizesDoNotDependOnOtherBuildersThenApply() {
		// given
		List<Integer> alone = thenApplySizesOfBuilderB(false);

		// when
		List<Integer> afterOtherBuilderThenApply = thenApplySizesOfBuilderB(true);

		// then
		then(afterOtherBuilderThenApply).isEqualTo(alone);
	}

	@Test
	void samplesDoNotDependOnCopiesOfTheBuilder() {
		// given
		String alone = samplesInterleavedWith(builder -> {
		});

		// when
		String withCopies = samplesInterleavedWith(ArbitraryBuilder::copy);

		// then
		then(withCopies).isEqualTo(alone);
	}

	@Test
	void samplesDoNotDependOnBuildersMappedFromTheBuilder() {
		// given
		String alone = samplesInterleavedWith(builder -> {
		});

		// when
		String withMappedBuilders = samplesInterleavedWith(builder -> builder.map(Order::getName));

		// then
		then(withMappedBuilders).isEqualTo(alone);
	}

	@Test
	void samplesDoNotDependOnSamplingBuildersMappedFromTheBuilder() {
		// given
		String alone = samplesInterleavedWith(builder -> {
		});

		// when
		String withMappedSamples = samplesInterleavedWith(builder -> builder.map(Order::getName).sample());

		// then
		then(withMappedSamples).isEqualTo(alone);
	}

	@Test
	void samplesDoNotDependOnSamplingBuildersZippedWithTheBuilder() {
		// given
		String alone = samplesInterleavedWith(builder -> {
		});

		// when
		String withZippedSamples = samplesInterleavedWith(
			builder -> builder.zipWith(builder, (first, second) -> first.getName() + second.getName()).sample()
		);

		// then
		then(withZippedSamples).isEqualTo(alone);
	}

	@Test
	void fixedSizesDoNotDependOnSamplesBeforeFixed() {
		// given
		List<Integer> fixedWithoutSamples = sizesFixedAfterSamples(0);

		// when
		List<Integer> fixedAfterSamples = sizesFixedAfterSamples(3);

		// then
		then(fixedAfterSamples).isEqualTo(fixedWithoutSamples);
	}

	@Test
	void jsonSubTypeChoiceDoesNotDependOnOtherBuildersSampling() {
		// given
		List<String> alone = jsonSubTypesOfBuilderB(0);

		// when
		List<String> afterOtherBuilderSampled = jsonSubTypesOfBuilderB(5);

		// then
		then(afterOtherBuilderSampled).isEqualTo(alone);
	}

	@Test
	void setArbitraryValuesDoNotDependOnOtherSetArbitraries() {
		// given
		List<String> alone = namesSetWithArbitrary(false);

		// when
		List<String> afterOtherSetArbitrary = namesSetWithArbitrary(true);

		// then
		then(afterOtherSetArbitrary).isEqualTo(alone);
	}

	@Test
	void lazyBuilderValuesDoNotDependOnOtherLazyBuilders() {
		// given
		List<String> alone = namesFromLazyBuilder(false);

		// when
		List<String> afterOtherLazyBuilder = namesFromLazyBuilder(true);

		// then
		then(afterOtherLazyBuilder).isEqualTo(alone);
	}

	@Test
	void lazyElementValuesDoNotDependOnOtherLazyElements() {
		// given
		List<List<String>> booksAlone = lazyElementsOf(Shelf::getBooks, true, false);
		List<List<String>> notesAlone = lazyElementsOf(Shelf::getNotes, false, true);

		// when
		List<List<String>> booksWithLazyNotes = lazyElementsOf(Shelf::getBooks, true, true);
		List<List<String>> notesWithLazyBooks = lazyElementsOf(Shelf::getNotes, true, true);

		// then
		then(booksWithLazyNotes).isEqualTo(booksAlone);
		then(notesWithLazyBooks).isEqualTo(notesAlone);
	}

	@Test
	void lazyArbitraryElementValuesDoNotDependOnDirectJqwikDraws() {
		// given
		List<List<String>> alone = booksFromLazyArbitraryAfterDirectJqwikDraws(0);

		// when
		List<List<String>> afterDirectDraws = booksFromLazyArbitraryAfterDirectJqwikDraws(5);

		// then
		then(afterDirectDraws).isEqualTo(alone);
	}

	@Test
	void introspectorDrawsDoNotDependOnOtherBuildersSampling() {
		// given
		List<Grade> alone = introspectedGradesOfBuilderB(0);

		// when
		List<Grade> afterOtherBuilderSampled = introspectedGradesOfBuilderB(5);

		// then
		then(afterOtherBuilderSampled).isEqualTo(alone);
	}

	@Test
	void arbitraryGeneratorDrawsDoNotDependOnOtherBuildersSampling() {
		// given
		List<Grade> alone = generatedGradesOfBuilderB(0);

		// when
		List<Grade> afterOtherBuilderSampled = generatedGradesOfBuilderB(5);

		// then
		then(afterOtherBuilderSampled).isEqualTo(alone);
	}

	@Test
	void containerPropertyGeneratorSizesDoNotDependOnOtherBuildersSampling() {
		// given
		List<Integer> alone = pocketSizesOfBuilderB(0);

		// when
		List<Integer> afterOtherBuilderSampled = pocketSizesOfBuilderB(5);

		// then
		then(afterOtherBuilderSampled).isEqualTo(alone);
	}

	@Test
	void introspectorDrawsAreRedrawnWhenSampleIsRetried() {
		// when
		List<Grade> grades = goldGradesOfRetriedSamples();

		// then
		then(grades).containsOnly(Grade.GOLD);
	}

	@Test
	void retriedSamplesAreSameForSameSeed() {
		// given
		String first = dump(goldOrdersOfRetriedSamples());

		// when
		String second = dump(goldOrdersOfRetriedSamples());

		// then
		then(second).isEqualTo(first);
	}

	@Test
	void samplingJsonSubTypesDoesNotDrawFromThreadRandom() {
		// given
		List<Integer> alone = threadDrawsAfterSamplingJsonSubTypes(false);

		// when
		List<Integer> afterSampling = threadDrawsAfterSamplingJsonSubTypes(true);

		// then
		then(afterSampling).isEqualTo(alone);
	}

	@Test
	void directDrawsOutsideSamplingDoNotChangeSamples() {
		// given
		String alone = valuesOfBuilderBAfterDirectDraws(0);

		// when
		String afterDirectDraws = valuesOfBuilderBAfterDirectDraws(5);

		// then
		then(afterDirectDraws).isEqualTo(alone);
	}

	private static List<String> namesFromLazyBuilder(boolean setOtherLazyBuilderFirst) {
		FixtureMonkey fixtureMonkey = newNotNullFixtureMonkey(SEED);
		ArbitraryBuilder<Order> builder = fixtureMonkey.giveMeBuilder(Order.class);
		if (setOtherLazyBuilderFirst) {
			builder = builder.setLazy("count", () -> fixtureMonkey.giveMeOne(Item.class).getQuantity());
		}
		return builder.setLazy("name", () -> fixtureMonkey.giveMeOne(Item.class).getCode())
			.sampleList(SAMPLE_SIZE)
			.stream()
			.map(Order::getName)
			.collect(toList());
	}

	private static List<List<String>> lazyElementsOf(
		Function<Shelf, List<String>> field,
		boolean lazyBooks,
		boolean lazyNotes
	) {
		FixtureMonkey fixtureMonkey = newNotNullFixtureMonkey(SEED);
		ArbitraryBuilder<Shelf> builder = fixtureMonkey.giveMeBuilder(Shelf.class)
			.size("books", 3)
			.size("notes", 3);
		if (lazyBooks) {
			builder = builder.setLazy("books[*]", () -> fixtureMonkey.giveMeOne(String.class));
		}
		if (lazyNotes) {
			builder = builder.setLazy("notes[*]", () -> fixtureMonkey.giveMeOne(String.class));
		}
		return builder.sampleList(SAMPLE_SIZE).stream().map(field).collect(toList());
	}

	private static List<List<String>> booksFromLazyArbitraryAfterDirectJqwikDraws(int directDrawCount) {
		ArbitraryBuilder<Shelf> builder = newNotNullFixtureMonkey(SEED).giveMeBuilder(Shelf.class)
			.size("books", 3)
			.setLazy("books[*]", () -> Arbitraries.strings().alpha().ofLength(8));
		for (int i = 0; i < directDrawCount; i++) {
			Arbitraries.integers().sample();
		}
		return builder.sampleList(SAMPLE_SIZE).stream().map(Shelf::getBooks).collect(toList());
	}

	private static List<String> namesSetWithArbitrary(boolean setOtherArbitraryFirst) {
		ArbitraryBuilder<Order> builder = newNotNullFixtureMonkey(SEED).giveMeBuilder(Order.class);
		if (setOtherArbitraryFirst) {
			builder = builder.set("rate", Arbitraries.doubles().between(0, 1));
		}
		return builder.set("name", Arbitraries.strings().alpha().ofLength(8))
			.sampleList(SAMPLE_SIZE)
			.stream()
			.map(Order::getName)
			.collect(toList());
	}

	private static List<Grade> introspectedGradesOfBuilderB(int builderASampleCount) {
		FixtureMonkey fixtureMonkey = newGradePickingFixtureMonkey();
		ArbitraryBuilder<Order> builderA = fixtureMonkey.giveMeBuilder(Order.class);
		ArbitraryBuilder<Order> builderB = fixtureMonkey.giveMeBuilder(Order.class);
		builderA.sampleList(builderASampleCount);
		return builderB.sampleList(SAMPLE_SIZE).stream().map(Order::getGrade).collect(toList());
	}

	private static List<Grade> generatedGradesOfBuilderB(int builderASampleCount) {
		FixtureMonkey fixtureMonkey = FixtureMonkey.builder()
			.seed(SEED)
			.defaultNotNull(true)
			.defaultArbitraryGenerator(SeedDeterminismTest::pickingGradeOnGeneration)
			.build();
		ArbitraryBuilder<Order> builderA = fixtureMonkey.giveMeBuilder(Order.class);
		ArbitraryBuilder<Order> builderB = fixtureMonkey.giveMeBuilder(Order.class);
		builderA.sampleList(builderASampleCount);
		return builderB.sampleList(SAMPLE_SIZE).stream().map(Order::getGrade).collect(toList());
	}

	private static ArbitraryGenerator pickingGradeOnGeneration(ArbitraryGenerator delegate) {
		return context -> {
			if (context.getResolvedType() != Grade.class) {
				return delegate.generate(context);
			}
			Grade picked = Grade.values()[SeedClaim.current().nextInt(Grade.values().length)];
			return CombinableArbitrary.from(picked);
		};
	}

	private static List<Integer> pocketSizesOfBuilderB(int builderASampleCount) {
		FixtureMonkey fixtureMonkey = FixtureMonkey.builder()
			.seed(SEED)
			.defaultNotNull(true)
			.pushExactTypeContainerPropertyGenerator(Pocket.class, POCKET_SIZE_DRAWN_BY_GENERATOR)
			.pushContainerIntrospector(POCKET_INTROSPECTOR)
			.build();
		ArbitraryBuilder<Pocket> builderA = fixtureMonkey.giveMeBuilder(Pocket.class);
		ArbitraryBuilder<Pocket> builderB = fixtureMonkey.giveMeBuilder(Pocket.class);
		builderA.sampleList(builderASampleCount);
		return builderB.sampleList(SAMPLE_SIZE).stream().map(Pocket::getSize).collect(toList());
	}

	private static List<Grade> goldGradesOfRetriedSamples() {
		return goldOrdersOfRetriedSamples().stream().map(Order::getGrade).collect(toList());
	}

	private static List<Order> goldOrdersOfRetriedSamples() {
		return newGradePickingFixtureMonkey().giveMeBuilder(Order.class)
			.setPostCondition("grade", Grade.class, grade -> grade == Grade.GOLD)
			.sampleList(SAMPLE_SIZE);
	}

	private static List<Integer> threadDrawsAfterSamplingJsonSubTypes(boolean sample) {
		FixtureMonkey fixtureMonkey = FixtureMonkey.builder()
			.seed(SEED)
			.plugin(new JacksonPlugin())
			.defaultNotNull(true)
			.build();
		if (sample) {
			ArbitraryBuilder<JsonTypeInfoIdName> builder = fixtureMonkey.giveMeBuilder(JsonTypeInfoIdName.class);
			for (int i = 0; i < SAMPLE_SIZE; i++) {
				builder.sample();
			}
		}
		List<Integer> draws = new ArrayList<>();
		for (int i = 0; i < SAMPLE_SIZE; i++) {
			draws.add(CombinableArbitrary.integers().combined());
		}
		return draws;
	}

	private static String valuesOfBuilderBAfterDirectDraws(int directDrawCount) {
		FixtureMonkey fixtureMonkey = newFixtureMonkey(SEED);
		ArbitraryBuilder<Profile> builderB = fixtureMonkey.giveMeBuilder(Profile.class);
		for (int i = 0; i < directDrawCount; i++) {
			CombinableArbitrary.integers().combined();
		}
		return dump(builderB.sampleList(SAMPLE_SIZE));
	}

	private static FixtureMonkey newGradePickingFixtureMonkey() {
		return FixtureMonkey.builder()
			.seed(SEED)
			.defaultNotNull(true)
			.pushExactTypeArbitraryIntrospector(Grade.class, GRADE_PICKED_ON_INTROSPECTION)
			.build();
	}

	private static List<Integer> fixedSizesOfBuilderB(boolean fixOtherBuilderFirst) {
		FixtureMonkey fixtureMonkey = newNotNullFixtureMonkey(SEED);
		ArbitraryBuilder<Order> builderA = sizedOrderBuilder(fixtureMonkey);
		ArbitraryBuilder<Order> builderB = sizedOrderBuilder(fixtureMonkey);
		if (fixOtherBuilderFirst) {
			builderA.fixed();
		}
		return containerSizes(builderB.fixed().sample());
	}

	private static List<Integer> unspecifiedFixedSizesOfBuilderB(boolean fixOtherBuilderFirst) {
		FixtureMonkey fixtureMonkey = newNotNullFixtureMonkey(SEED);
		ArbitraryBuilder<Order> builderA = fixtureMonkey.giveMeBuilder(Order.class);
		ArbitraryBuilder<Order> builderB = fixtureMonkey.giveMeBuilder(Order.class);
		if (fixOtherBuilderFirst) {
			builderA.fixed().sample();
		}
		return containerSizes(builderB.fixed().sample());
	}

	private static List<Integer> thenApplySizesOfBuilderB(boolean thenApplyOtherBuilderFirst) {
		FixtureMonkey fixtureMonkey = newNotNullFixtureMonkey(SEED);
		ArbitraryBuilder<Order> builderA = sizedOrderBuilder(fixtureMonkey);
		ArbitraryBuilder<Order> builderB = sizedOrderBuilder(fixtureMonkey);
		if (thenApplyOtherBuilderFirst) {
			builderA.thenApply((order, builder) -> builder.set("count", 1));
		}
		return containerSizes(builderB.thenApply((order, builder) -> builder.set("count", 1)).sample());
	}

	private static ArbitraryBuilder<Order> sizedOrderBuilder(FixtureMonkey fixtureMonkey) {
		return fixtureMonkey.giveMeBuilder(Order.class)
			.size("items", 0, 30)
			.size("tags", 0, 30)
			.size("stock", 0, 30)
			.size("matrix", 0, 30);
	}

	private static List<Integer> containerSizes(Order order) {
		return Arrays.asList(
			order.getItems().size(),
			order.getTags().size(),
			order.getStock().size(),
			order.getMatrix().size()
		);
	}

	private static List<String> jsonSubTypesOfBuilderB(int builderASampleCount) {
		FixtureMonkey fixtureMonkey = FixtureMonkey.builder()
			.seed(SEED)
			.plugin(new JacksonPlugin())
			.defaultNotNull(true)
			.build();
		ArbitraryBuilder<JsonTypeInfoIdName> builderA = fixtureMonkey.giveMeBuilder(JsonTypeInfoIdName.class);
		ArbitraryBuilder<JsonTypeInfoIdName> builderB = fixtureMonkey.giveMeBuilder(JsonTypeInfoIdName.class);
		builderA.sampleList(builderASampleCount);
		return builderB.sampleList(SAMPLE_SIZE)
			.stream()
			.map(value -> value.getType().getClass().getSimpleName())
			.collect(toList());
	}

	private static String orderValuesOfBuilderB(int builderASampleCount) {
		FixtureMonkey fixtureMonkey = newFixtureMonkey(SEED);
		ArbitraryBuilder<Order> builderA = fixtureMonkey.giveMeBuilder(Order.class);
		ArbitraryBuilder<Order> builderB = fixtureMonkey.giveMeBuilder(Order.class)
			.set("name", Arbitraries.strings().alpha().ofLength(8));
		builderA.sampleList(builderASampleCount);

		return dump(builderB.sampleList(SAMPLE_SIZE));
	}

	private static String valuesOfBuilderB(int builderASampleCount) {
		FixtureMonkey fixtureMonkey = newFixtureMonkey(SEED);
		ArbitraryBuilder<Profile> builderA = fixtureMonkey.giveMeBuilder(Profile.class);
		ArbitraryBuilder<Profile> builderB = fixtureMonkey.giveMeBuilder(Profile.class);
		builderA.sampleList(builderASampleCount);

		return dump(builderB.sampleList(SAMPLE_SIZE));
	}

	private static List<String> shapesOfBuilderB(int builderASampleCount) {
		FixtureMonkey fixtureMonkey = newNotNullFixtureMonkey(SEED);
		ArbitraryBuilder<Order> builderA = fixtureMonkey.giveMeBuilder(Order.class)
			.setLazy("name", () -> fixtureMonkey.giveMeBuilder(Item.class).sample().getCode())
			.thenApply((order, builder) -> builder.set("count", order.getItems().size()));
		ArbitraryBuilder<Zoo> builderB = fixtureMonkey.giveMeBuilder(Zoo.class);
		builderA.sampleList(builderASampleCount);

		return builderB.sampleList(SAMPLE_SIZE).stream().map(SeedDeterminismTest::shapeOf).collect(toList());
	}

	private static List<Integer> itemSizes(FixtureMonkey fixtureMonkey) {
		return fixtureMonkey.giveMeBuilder(Order.class)
			.size("items", 1, 3)
			.sampleList(SAMPLE_SIZE)
			.stream()
			.map(order -> order.getItems().size())
			.collect(toList());
	}

	private static String samplesInterleavedWith(Consumer<ArbitraryBuilder<Order>> betweenSamples) {
		ArbitraryBuilder<Order> builder = newNotNullFixtureMonkey(SEED).giveMeBuilder(Order.class);
		List<Order> samples = new ArrayList<>();
		for (int i = 0; i < SAMPLE_SIZE; i++) {
			betweenSamples.accept(builder);
			samples.add(builder.sample());
		}
		return dump(samples);
	}

	private static List<Integer> sizesFixedAfterSamples(int sampleCount) {
		ArbitraryBuilder<Order> builder = newNotNullFixtureMonkey(SEED).giveMeBuilder(Order.class)
			.size("items", 0, 10)
			.size("tags", 0, 10)
			.size("stock", 0, 10)
			.size("matrix", 0, 10);
		for (int i = 0; i < sampleCount; i++) {
			builder.sample();
		}
		Order fixed = builder.fixed().sample();
		return Arrays.asList(
			fixed.getItems().size(),
			fixed.getTags().size(),
			fixed.getStock().size(),
			fixed.getMatrix().size()
		);
	}

	private static <T> List<Integer> valueSizesOf(TypeReference<GenericBox<T>> boxType) {
		return newNotNullFixtureMonkey(SEED).giveMeBuilder(boxType)
			.size("values", 1, 3)
			.sampleList(SAMPLE_SIZE)
			.stream()
			.map(box -> box.getValues().size())
			.collect(toList());
	}

	private static List<Integer> containerSizesExceptItems(Order order) {
		List<Integer> sizes = new ArrayList<>();
		sizes.add(order.getTags().size());
		sizes.add(order.getStock().size());
		sizes.add(order.getMatrix().size());
		order.getMatrix().forEach(row -> sizes.add(row.size()));
		return sizes;
	}

	private static String shapeOf(Zoo zoo) {
		List<String> animalTypes = zoo.getAnimals()
			.stream()
			.map(animal -> animal.getClass().getSimpleName())
			.collect(toList());
		return zoo.getAnimal().getClass().getSimpleName() + animalTypes;
	}

	private static FixtureMonkey newNotNullFixtureMonkey(long seed) {
		return FixtureMonkey.builder()
			.seed(seed)
			.defaultNotNull(true)
			.plugin(new InterfacePlugin().interfaceImplements(Animal.class, Arrays.asList(Dog.class, Cat.class)))
			.build();
	}

	private static FixtureMonkey newFixtureMonkey(long seed) {
		return FixtureMonkey.builder()
			.seed(seed)
			.plugin(new InterfacePlugin().interfaceImplements(Animal.class, Arrays.asList(Dog.class, Cat.class)))
			.register(Item.class, fixtureMonkey -> fixtureMonkey.giveMeBuilder(Item.class).size("labels", 2))
			.build();
	}

	private static Map<String, Function<FixtureMonkey, Object>> scenarios() {
		Map<String, Function<FixtureMonkey, Object>> scenarios = new LinkedHashMap<>();
		scenarios.put("primitivesAndContainers", fixtureMonkey -> fixtureMonkey.giveMe(Order.class, SAMPLE_SIZE));
		scenarios.put("interfaceField", fixtureMonkey -> fixtureMonkey.giveMe(Zoo.class, SAMPLE_SIZE));
		scenarios.put("abstractRoot", fixtureMonkey -> fixtureMonkey.giveMe(Animal.class, SAMPLE_SIZE));
		scenarios.put(
			"generic",
			fixtureMonkey -> fixtureMonkey.giveMe(new TypeReference<GenericBox<String>>() {
			}, SAMPLE_SIZE)
		);
		scenarios.put(
			"customized",
			fixtureMonkey -> fixtureMonkey.giveMeBuilder(Order.class)
				.size("items", 1, 3)
				.set("name", "fixed")
				.thenApply((order, builder) -> builder.set("count", order.getItems().size()))
				.sampleList(SAMPLE_SIZE)
		);
		return scenarios;
	}

	private static Map<String, String> dumpEachWithNewInstance(long seed) {
		Map<String, String> dumps = new LinkedHashMap<>();
		SCENARIOS.forEach((name, scenario) -> dumps.put(name, dump(scenario.apply(newFixtureMonkey(seed)))));
		return dumps;
	}

	private static String dump(Object value) {
		try {
			return OBJECT_MAPPER.writeValueAsString(value);
		} catch (JsonProcessingException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private static List<String> mismatchedScenarios(Map<String, String> expected, Map<String, String> actual) {
		List<String> mismatched = new ArrayList<>();
		expected.forEach((name, dump) -> {
			if (!dump.equals(actual.get(name))) {
				mismatched.add(name);
			}
		});
		return mismatched;
	}

	public enum Grade {
		BRONZE, SILVER, GOLD
	}

	@Data
	public static class Order {
		private String name;
		private int count;
		private long amount;
		private double rate;
		private boolean paid;
		private Grade grade;
		private List<Item> items;
		private Set<String> tags;
		private Map<String, Integer> stock;
		private List<List<String>> matrix;
	}

	@Data
	public static class Pocket {
		private final int size;
	}

	@Data
	public static class Profile {
		private String name;
		private int count;
		private List<String> tags;
	}

	@Data
	public static class Item {
		private String code;
		private int quantity;
		private List<String> labels;
	}

	public interface Animal {
		String getName();
	}

	@Data
	public static class Dog implements Animal {
		private String name;
		private int barkVolume;
	}

	@Data
	public static class Cat implements Animal {
		private String name;
		private int lives;
	}

	@Data
	public static class Zoo {
		private Animal animal;
		private List<Animal> animals;
	}

	@Data
	public static class GenericBox<T> {
		private T value;
		private List<T> values;
	}

	@Data
	public static class Shelf {
		private List<String> books;
		private List<String> notes;
	}
}
