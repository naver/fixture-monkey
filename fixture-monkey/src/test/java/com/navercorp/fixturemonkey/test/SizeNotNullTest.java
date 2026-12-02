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

import static org.assertj.core.api.BDDAssertions.then;

import java.util.List;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import com.navercorp.fixturemonkey.FixtureMonkey;
import com.navercorp.fixturemonkey.customizer.InnerSpec;
import com.navercorp.fixturemonkey.test.FixtureMonkeyTestSpecs.ListListStringObject;
import com.navercorp.fixturemonkey.test.FixtureMonkeyTestSpecs.NestedStringListWrapper;
import com.navercorp.fixturemonkey.test.FixtureMonkeyTestSpecs.StringListWrapper;

class SizeNotNullTest {

	private static final FixtureMonkey SUT = FixtureMonkey.builder()
		.pushAssignableTypeNullInjectGenerator(List.class, context -> 1.0d)
		.build();

	@Test
	void containerWithoutSizeIsNullInjected() {
		// when
		List<String> actual = SUT.giveMeBuilder(StringListWrapper.class)
			.sample()
			.getValues();

		// then
		then(actual).isNull();
	}

	@Test
	void sizeKeepsContainerNotNull() {
		// when
		List<String> actual = SUT.giveMeBuilder(StringListWrapper.class)
			.size("values", 3)
			.sample()
			.getValues();

		// then
		then(actual).hasSize(3);
	}

	@Test
	void sizeRangeKeepsContainerNotNull() {
		// when
		List<String> actual = SUT.giveMeBuilder(StringListWrapper.class)
			.size("values", 1, 3)
			.sample()
			.getValues();

		// then
		then(actual).isNotNull();
		then(actual.size()).isBetween(1, 3);
	}

	@Test
	void minSizeKeepsContainerNotNull() {
		// when
		List<String> actual = SUT.giveMeBuilder(StringListWrapper.class)
			.minSize("values", 1)
			.sample()
			.getValues();

		// then
		then(actual).isNotEmpty();
	}

	@Test
	void sizeZeroKeepsContainerNotNull() {
		// when
		List<String> actual = SUT.giveMeBuilder(StringListWrapper.class)
			.size("values", 0)
			.sample()
			.getValues();

		// then
		then(actual).isEmpty();
	}

	@Test
	void maxSizeKeepsContainerNotNull() {
		// when
		List<String> actual = SUT.giveMeBuilder(StringListWrapper.class)
			.maxSize("values", 3)
			.sample()
			.getValues();

		// then
		then(actual).isNotNull();
		then(actual.size()).isLessThanOrEqualTo(3);
	}

	@Test
	void minSizeThenSetNull() {
		// when
		List<String> actual = SUT.giveMeBuilder(StringListWrapper.class)
			.minSize("values", 1)
			.setNull("values")
			.sample()
			.getValues();

		// then
		then(actual).isNull();
	}

	@Test
	void setNullThenMinSize() {
		// when
		List<String> actual = SUT.giveMeBuilder(StringListWrapper.class)
			.setNull("values")
			.minSize("values", 1)
			.sample()
			.getValues();

		// then
		then(actual).isNotEmpty();
	}

	@Test
	void thenApplyMinSizeKeepsContainerNotNull() {
		// when
		List<String> actual = SUT.giveMeBuilder(StringListWrapper.class)
			.thenApply((it, builder) -> builder.minSize("values", 1))
			.sample()
			.getValues();

		// then
		then(actual).isNotEmpty();
	}

	@Test
	void setInnerMinSizeKeepsContainerNotNull() {
		// when
		List<String> actual = SUT.giveMeBuilder(StringListWrapper.class)
			.setInner(new InnerSpec().property("values", values -> values.minSize(1)))
			.sample()
			.getValues();

		// then
		then(actual).isNotEmpty();
	}

	@Test
	void registeredMinSizeKeepsContainerNotNull() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.pushAssignableTypeNullInjectGenerator(List.class, context -> 1.0d)
			.register(StringListWrapper.class, fixture -> fixture.giveMeBuilder(StringListWrapper.class)
				.minSize("values", 1))
			.build();

		// when
		List<String> actual = sut.giveMeBuilder(StringListWrapper.class)
			.sample()
			.getValues();

		// then
		then(actual).isNotEmpty();
	}

	@Test
	void registeredMinSizeThenSetNull() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.pushAssignableTypeNullInjectGenerator(List.class, context -> 1.0d)
			.register(StringListWrapper.class, fixture -> fixture.giveMeBuilder(StringListWrapper.class)
				.minSize("values", 1)
				.setNull("values"))
			.build();

		// when
		List<String> actual = sut.giveMeBuilder(StringListWrapper.class)
			.sample()
			.getValues();

		// then
		then(actual).isNull();
	}

	@Test
	void registeredSetNullThenMinSize() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.pushAssignableTypeNullInjectGenerator(List.class, context -> 1.0d)
			.register(StringListWrapper.class, fixture -> fixture.giveMeBuilder(StringListWrapper.class)
				.setNull("values")
				.minSize("values", 1))
			.build();

		// when
		List<String> actual = sut.giveMeBuilder(StringListWrapper.class)
			.sample()
			.getValues();

		// then
		then(actual).isNotEmpty();
	}

	@Test
	void registeredMaxSizeKeepsNullInjection() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.pushAssignableTypeNullInjectGenerator(List.class, context -> 1.0d)
			.register(StringListWrapper.class, fixture -> fixture.giveMeBuilder(StringListWrapper.class)
				.maxSize("values", 3))
			.build();

		// when
		List<String> actual = sut.giveMeBuilder(StringListWrapper.class)
			.sample()
			.getValues();

		// then
		then(actual).isNull();
	}

	@Test
	void rootSetNullOverridesRegisteredMinSize() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.pushAssignableTypeNullInjectGenerator(List.class, context -> 1.0d)
			.register(StringListWrapper.class, fixture -> fixture.giveMeBuilder(StringListWrapper.class)
				.minSize("values", 1))
			.build();

		// when
		List<String> actual = sut.giveMeBuilder(StringListWrapper.class)
			.setNull("values")
			.sample()
			.getValues();

		// then
		then(actual).isNull();
	}

	@Test
	void registeredMinSizeKeepsNestedContainerNotNull() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.pushAssignableTypeNullInjectGenerator(List.class, context -> 1.0d)
			.register(StringListWrapper.class, fixture -> fixture.giveMeBuilder(StringListWrapper.class)
				.setNotNull("$")
				.minSize("values", 1))
			.build();

		// when
		List<StringListWrapper> actual = sut.giveMeBuilder(NestedStringListWrapper.class)
			.size("values", 3)
			.sample()
			.getValues();

		// then
		then(actual).hasSize(3);
		then(actual).allSatisfy(element -> then(element.getValues()).isNotEmpty());
	}

	@Test
	void minSizeOfNestedContainerKeepsElementsNotNull() {
		// when
		List<List<String>> actual = SUT.giveMeBuilder(ListListStringObject.class)
			.size("values", 3)
			.minSize("values[*]", 1)
			.sample()
			.getValues();

		// then
		then(actual).hasSize(3);
		then(actual).allSatisfy(element -> then(element).isNotEmpty());
	}

	@Test
	void minSizeOfContainerInsideElementKeepsItNotNull() {
		// when
		List<StringListWrapper> actual = SUT.giveMeBuilder(NestedStringListWrapper.class)
			.size("values", 3)
			.setNotNull("values[*]")
			.minSize("values[*].values", 1)
			.sample()
			.getValues();

		// then
		then(actual).hasSize(3);
		then(actual).allSatisfy(element -> then(element.getValues()).isNotEmpty());
	}

	@RepeatedTest(30)
	void minSizeKeepsContainerNotNullWithDefaultNullInject() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.defaultNotNull(false)
			.nullableContainer(true)
			.build();

		// when
		List<String> actual = sut.giveMeBuilder(StringListWrapper.class)
			.minSize("values", 1)
			.sample()
			.getValues();

		// then
		then(actual).isNotEmpty();
	}
}
