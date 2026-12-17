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

import static com.navercorp.fixturemonkey.api.expression.JavaGetterMethodPropertySelector.javaGetter;
import static org.assertj.core.api.BDDAssertions.then;
import static org.assertj.core.api.BDDAssertions.thenThrownBy;

import java.util.List;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import lombok.Data;

import com.navercorp.fixturemonkey.FixtureMonkey;
import com.navercorp.fixturemonkey.api.exception.ValidationFailedException;
import com.navercorp.fixturemonkey.api.introspector.FieldReflectionArbitraryIntrospector;
import com.navercorp.fixturemonkey.api.plugin.SimpleValueJqwikPlugin;
import com.navercorp.fixturemonkey.javax.validation.plugin.JavaxValidationPlugin;

class StringSizeTest {
	private static final FixtureMonkey SUT = FixtureMonkey.builder()
		.objectIntrospector(FieldReflectionArbitraryIntrospector.INSTANCE)
		.build();

	private static final FixtureMonkey STRICT_SUT = FixtureMonkey.builder()
		.objectIntrospector(FieldReflectionArbitraryIntrospector.INSTANCE)
		.useExpressionStrictMode()
		.build();

	private static final FixtureMonkey VALIDATION_SUT = FixtureMonkey.builder()
		.objectIntrospector(FieldReflectionArbitraryIntrospector.INSTANCE)
		.plugin(new JavaxValidationPlugin())
		.build();

	private static final FixtureMonkey SIMPLE_VALUE_SUT = FixtureMonkey.builder()
		.objectIntrospector(FieldReflectionArbitraryIntrospector.INSTANCE)
		.plugin(new SimpleValueJqwikPlugin())
		.build();

	@RepeatedTest(30)
	void sizeString() {
		// when
		StringObject actual = SUT.giveMeBuilder(StringObject.class)
			.size("str", 10)
			.sample();

		// then
		then(actual.getStr()).hasSize(10);
	}

	@RepeatedTest(30)
	void sizeStringWithRange() {
		// when
		StringObject actual = SUT.giveMeBuilder(StringObject.class)
			.size("str", 3, 7)
			.sample();

		// then
		then(actual.getStr().length()).isBetween(3, 7);
	}

	@RepeatedTest(30)
	void minSizeString() {
		// when
		StringObject actual = SUT.giveMeBuilder(StringObject.class)
			.minSize("str", 5)
			.sample();

		// then
		then(actual.getStr().length()).isGreaterThanOrEqualTo(5);
	}

	@RepeatedTest(30)
	void maxSizeString() {
		// when
		StringObject actual = SUT.giveMeBuilder(StringObject.class)
			.maxSize("str", 2)
			.sample();

		// then
		then(actual.getStr().length()).isLessThanOrEqualTo(2);
	}

	@RepeatedTest(30)
	void sizeZeroString() {
		// when
		StringObject actual = SUT.giveMeBuilder(StringObject.class)
			.size("str", 0)
			.sample();

		// then
		then(actual.getStr()).isEmpty();
	}

	@RepeatedTest(30)
	void sizeStringByPropertySelector() {
		// when
		StringObject actual = SUT.giveMeBuilder(StringObject.class)
			.size(javaGetter(StringObject::getStr), 4)
			.sample();

		// then
		then(actual.getStr()).hasSize(4);
	}

	@RepeatedTest(30)
	void sizeStringElements() {
		// when
		StringObject actual = SUT.giveMeBuilder(StringObject.class)
			.size("strs", 3)
			.size("strs[*]", 5)
			.sample();

		// then
		then(actual.getStrs()).hasSize(3);
		then(actual.getStrs()).allSatisfy(it -> then(it).hasSize(5));
	}

	@RepeatedTest(30)
	void sizeStringElementAtIndex() {
		// when
		StringObject actual = SUT.giveMeBuilder(StringObject.class)
			.size("strs", 2)
			.size("strs[*]", 1)
			.size("strs[1]", 6)
			.sample();

		// then
		then(actual.getStrs().get(0)).hasSize(1);
		then(actual.getStrs().get(1)).hasSize(6);
	}

	@RepeatedTest(30)
	void sizeNestedString() {
		// when
		StringObject actual = SUT.giveMeBuilder(StringObject.class)
			.size("nested.str", 8)
			.sample();

		// then
		then(actual.getNested().getStr()).hasSize(8);
	}

	@Test
	void setStringWinsOverSizeDeclaredBefore() {
		// when
		StringObject actual = SUT.giveMeBuilder(StringObject.class)
			.size("str", 5)
			.set("str", "abc")
			.sample();

		// then
		then(actual.getStr()).isEqualTo("abc");
	}

	@RepeatedTest(30)
	void sizeStringWinsOverSetDeclaredBefore() {
		// when
		StringObject actual = SUT.giveMeBuilder(StringObject.class)
			.set("str", "abc")
			.size("str", 5)
			.sample();

		// then
		then(actual.getStr()).hasSize(5);
	}

	@RepeatedTest(30)
	void sizeStringWinsOverObjectSetDeclaredBefore() {
		// given
		StringObject value = new StringObject();
		value.setStr("abc");

		// when
		StringObject actual = SUT.giveMeBuilder(StringObject.class)
			.set("$", value)
			.size("str", 5)
			.sample();

		// then
		then(actual.getStr()).hasSize(5);
	}

	@RepeatedTest(30)
	void sizeRootString() {
		// when
		String actual = SUT.giveMeBuilder(String.class)
			.size("$", 6)
			.sample();

		// then
		then(actual).hasSize(6);
	}

	@RepeatedTest(30)
	void sizeStringInRegisteredBuilder() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.objectIntrospector(FieldReflectionArbitraryIntrospector.INSTANCE)
			.register(StringObject.class, fixture -> fixture.giveMeBuilder(StringObject.class).size("str", 7))
			.build();

		// when
		StringObject actual = sut.giveMeOne(StringObject.class);

		// then
		then(actual.getStr()).hasSize(7);
	}

	@RepeatedTest(30)
	void sizeStringOverridesRegisteredSize() {
		// given
		FixtureMonkey sut = FixtureMonkey.builder()
			.objectIntrospector(FieldReflectionArbitraryIntrospector.INSTANCE)
			.register(StringObject.class, fixture -> fixture.giveMeBuilder(StringObject.class).size("str", 7))
			.build();

		// when
		StringObject actual = sut.giveMeBuilder(StringObject.class)
			.size("str", 2)
			.sample();

		// then
		then(actual.getStr()).hasSize(2);
	}

	@Test
	void sizeStringFixed() {
		// given
		StringObject first = SUT.giveMeBuilder(StringObject.class)
			.size("str", 1, 30)
			.fixed()
			.sample();

		// when
		List<StringObject> actual = SUT.giveMeBuilder(StringObject.class)
			.size("str", first.getStr().length())
			.sampleList(10);

		// then
		then(actual).allSatisfy(it -> then(it.getStr()).hasSize(first.getStr().length()));
	}

	@RepeatedTest(30)
	void sizeStringInStrictMode() {
		// when
		StringObject actual = STRICT_SUT.giveMeBuilder(StringObject.class)
			.size("str", 3)
			.sample();

		// then
		then(actual.getStr()).hasSize(3);
	}

	@Test
	void sizeNotExistingStringInStrictModeThrows() {
		thenThrownBy(() -> STRICT_SUT.giveMeBuilder(StringObject.class)
			.size("notExist", 3)
			.sample()
		)
			.isExactlyInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("No matching results for given container expression");
	}

	@RepeatedTest(30)
	void sizeStringOverridesSizeAnnotation() {
		// when
		AnnotatedStringObject actual = VALIDATION_SUT.giveMeBuilder(AnnotatedStringObject.class)
			.size("sized", 2)
			.sample();

		// then
		then(actual.getSized()).hasSize(2);
	}

	@RepeatedTest(30)
	void sizeStringBeyondSizeAnnotationWithoutValidation() {
		// when
		AnnotatedStringObject actual = VALIDATION_SUT.giveMeBuilder(AnnotatedStringObject.class)
			.size("sized", 5)
			.validOnly(false)
			.sample();

		// then
		then(actual.getSized()).hasSize(5);
	}

	@Test
	void sizeStringBeyondSizeAnnotationFailsValidation() {
		thenThrownBy(() -> VALIDATION_SUT.giveMeBuilder(AnnotatedStringObject.class)
			.size("sized", 5)
			.sample()
		)
			.hasRootCauseInstanceOf(ValidationFailedException.class);
	}

	@RepeatedTest(30)
	void sizeStringKeepsOtherAnnotationConstraints() {
		// when
		AnnotatedStringObject actual = VALIDATION_SUT.giveMeBuilder(AnnotatedStringObject.class)
			.size("notBlank", 4)
			.sample();

		// then
		then(actual.getNotBlank()).hasSize(4);
		then(actual.getNotBlank().trim()).isNotEmpty();
	}

	@RepeatedTest(30)
	void sizeStringOverridesPluginStringLength() {
		// when
		StringObject actual = SIMPLE_VALUE_SUT.giveMeBuilder(StringObject.class)
			.size("str", 12)
			.sample();

		// then
		then(actual.getStr()).hasSize(12);
	}

	@Data
	public static class StringObject {
		private String str;
		private List<String> strs;
		private NestedStringObject nested;
	}

	@Data
	public static class NestedStringObject {
		private String str;
	}

	@Data
	public static class AnnotatedStringObject {
		@Size(min = 1, max = 3)
		private String sized;

		@NotBlank
		private String notBlank;
	}
}
