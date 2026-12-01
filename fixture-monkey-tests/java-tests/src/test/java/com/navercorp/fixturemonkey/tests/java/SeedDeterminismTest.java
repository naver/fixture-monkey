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
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;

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
import com.navercorp.fixturemonkey.api.generator.ContainerProperty;
import com.navercorp.fixturemonkey.api.generator.ContainerPropertyGenerator;
import com.navercorp.fixturemonkey.api.introspector.ArbitraryIntrospector;
import com.navercorp.fixturemonkey.api.introspector.ArbitraryIntrospectorResult;
import com.navercorp.fixturemonkey.api.plugin.InterfacePlugin;
import com.navercorp.fixturemonkey.api.property.DefaultContainerElementProperty;
import com.navercorp.fixturemonkey.api.property.Property;
import com.navercorp.fixturemonkey.api.property.TypeParameterProperty;
import com.navercorp.fixturemonkey.api.random.Randoms;
import com.navercorp.fixturemonkey.api.type.TypeReference;

class SeedDeterminismTest {
	private static final long SEED = 20260925L;
	private static final int SAMPLE_SIZE = 20;

	private static final ObjectMapper OBJECT_MAPPER = JsonMapper.builder()
		.enable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
		.enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
		.build();

	private static final ContainerPropertyGenerator POCKET_SIZE_DRAWN_BY_GENERATOR = context -> {
		Property property = context.getProperty();
		int size = Randoms.nextInt(10);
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

	@Test
	void sizeDecisionDoesNotDependOnOtherDecisions() {
		// given
		List<String> plain = newNotNullFixtureMonkey(SEED).giveMeBuilder(Order.class)
			.sampleList(SAMPLE_SIZE)
			.stream()
			.map(SeedDeterminismTest::shapeExceptItems)
			.collect(toList());

		// when
		List<String> itemsSized = newNotNullFixtureMonkey(SEED).giveMeBuilder(Order.class)
			.size("items", 2)
			.sampleList(SAMPLE_SIZE)
			.stream()
			.map(SeedDeterminismTest::shapeExceptItems)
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
	void fixedSizesDoNotDependOnOtherBuildersBeingFixed() {
		// given
		List<Integer> alone = fixedSizesOfBuilderB(false);

		// when
		List<Integer> afterOtherBuilderFixed = fixedSizesOfBuilderB(true);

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
	void fixedSizesDoNotDependOnSamplesBeforeFixed() {
		// given
		List<Integer> fixedWithoutSamples = sizesFixedAfterSamples(0);

		// when
		List<Integer> fixedAfterSamples = sizesFixedAfterSamples(3);

		// then
		then(fixedAfterSamples).isEqualTo(fixedWithoutSamples);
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

	private static List<Integer> fixedSizesOfBuilderB(boolean fixOtherBuilderFirst) {
		FixtureMonkey fixtureMonkey = newNotNullFixtureMonkey(SEED);
		ArbitraryBuilder<Order> builderA = sizedOrderBuilder(fixtureMonkey);
		ArbitraryBuilder<Order> builderB = sizedOrderBuilder(fixtureMonkey);
		if (fixOtherBuilderFirst) {
			builderA.fixed();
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

	private static String shapeExceptItems(Order order) {
		List<Integer> rowSizes = order.getMatrix().stream().map(List::size).collect(toList());
		return "tags=" + order.getTags().size() + ",stock=" + order.getStock().size() + ",matrix=" + rowSizes;
	}

	private static FixtureMonkey newNotNullFixtureMonkey(long seed) {
		return FixtureMonkey.builder()
			.seed(seed)
			.defaultNotNull(true)
			.plugin(new InterfacePlugin().interfaceImplements(Animal.class, Arrays.asList(Dog.class, Cat.class)))
			.build();
	}

	private static String dump(Object value) {
		try {
			return OBJECT_MAPPER.writeValueAsString(value);
		} catch (JsonProcessingException ex) {
			throw new IllegalStateException(ex);
		}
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
}
