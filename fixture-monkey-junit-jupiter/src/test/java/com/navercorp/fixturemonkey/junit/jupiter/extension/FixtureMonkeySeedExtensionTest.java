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
package com.navercorp.fixturemonkey.junit.jupiter.extension;

import static org.assertj.core.api.BDDAssertions.then;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.extension.ExtendWith;

import lombok.Data;

import com.navercorp.fixturemonkey.FixtureMonkey;
import com.navercorp.fixturemonkey.api.type.TypeReference;
import com.navercorp.fixturemonkey.junit.jupiter.annotation.Seed;

@ExtendWith(FixtureMonkeySeedExtension.class)
class FixtureMonkeySeedExtensionTest {
	private static final FixtureMonkey SUT = FixtureMonkey.create();

	private static String noSeedAnnotationFirstValue;
	private static boolean noSeedAnnotationFirstValueCaptured;


	@Seed(1)
	@RepeatedTest(100)
	void seedReturnsSame() {
		String expected = "㼌✠섨ꝓ仛禦催ᘓ蓊類౺阹瞻";

		String actual = SUT.giveMeOne(String.class);

		then(actual).isEqualTo(expected);
	}

	@Seed(1)
	@RepeatedTest(100)
	void latterValue() {
		String expected = "婵얎⽒竻·俌欕悳잸횑ٻ킐結㗗蜵ꓣ몒둡塸聩";
		SUT.giveMeOne(String.class);

		String actual = SUT.giveMeOne(String.class);

		then(actual).isEqualTo(expected);
	}

	@Seed(1)
	@RepeatedTest(100)
	void containerReturnsSame() {
		List<String> expected = Arrays.asList(
			"\u3f0c\u2720\uc128\ua753\u4edb\u79a6\u50ac\u1613\u84ca\u985e\u0c7a\u9639\u77bb",
			"\u5a75\uc58e\u2f52\u7afb\u00b7\u4fcc\u6b15\u60b3\uc7b8\ud691\u067b\ud090\u7d50\u35d7"
				+ "\u8735\ua4e3\uba92\ub461\u5878\u8069"
		);

		List<String> actual = SUT.giveMeOne(new TypeReference<List<String>>() {
		});

		then(actual).isEqualTo(expected);
	}

	@Seed(1)
	@RepeatedTest(100)
	void containerMattersOrder() {
		Set<String> expected = new HashSet<>(Arrays.asList(
			"\u3f0c\u2720\uc128\ua753\u4edb\u79a6\u50ac\u1613\u84ca\u985e\u0c7a\u9639\u77bb",
			"\u18ee\u938a\u7187\u637a\uc17e\u58cd\ua73a\ua329\u5785\u51d7\u2749\u511f\u7c90\ubbe9"
				+ "\u0831\u54e0\ud69b\u413b\u3e66\u4914\u1aff\u742c\ufa44\u4a0a",
			"\u5a75\uc58e\u2f52\u7afb\u00b7\u4fcc\u6b15\u60b3\uc7b8\ud691\u067b\ud090\u7d50\u35d7"
				+ "\u8735\ua4e3\uba92\ub461\u5878\u8069"
		));

		Set<String> actual = SUT.giveMeOne(new TypeReference<Set<String>>() {
		});

		then(actual).isEqualTo(expected);
	}

	@Seed(1)
	@RepeatedTest(100)
	void multipleContainerReturnsDiff() {
		Set<String> firstSet = SUT.giveMeOne(new TypeReference<Set<String>>() {
		});

		List<String> secondList = SUT.giveMeOne(new TypeReference<List<String>>() {
		});

		then(firstSet).isNotEqualTo(secondList);
	}

	@Seed(1)
	@RepeatedTest(100)
	void multipleFixtureMonkeyInstancesReturnsAsOneInstance() {
		List<String> expected = Arrays.asList(
			"㼌✠섨ꝓ仛禦催ᘓ蓊類౺阹瞻",
			"婵얎⽒竻·俌欕悳잸횑ٻ킐結㗗蜵ꓣ몒둡塸聩"
		);
		FixtureMonkey firstFixtureMonkey = FixtureMonkey.create();
		FixtureMonkey secondFixtureMonkey = FixtureMonkey.create();

		List<String> actual = Arrays.asList(
			firstFixtureMonkey.giveMeOne(String.class),
			secondFixtureMonkey.giveMeOne(String.class)
		);

		then(actual).isEqualTo(expected);
	}

	@Seed(2)
	@RepeatedTest(100)
	void differentSeedReturnsDifferentValue() {
		String seedOneFirstValue = "㼌✠섨ꝓ仛禦催ᘓ蓊類౺阹瞻";

		String actual = SUT.giveMeOne(String.class);

		then(actual).isNotEqualTo(seedOneFirstValue);
	}

	@Seed(1)
	@RepeatedTest(100)
	void thirdSequentialStringReturnsSame() {
		String expected = "ᣮ鎊熇捺셾壍Ꜻꌩ垅凗❉償粐믩࠱哠횛䄻㹦䤔᫿琬梅䨊";
		SUT.giveMeOne(String.class);
		SUT.giveMeOne(String.class);

		String actual = SUT.giveMeOne(String.class);

		then(actual).isEqualTo(expected);
	}

	@Seed(1)
	@RepeatedTest(100)
	void integerReturnsSame() {
		Integer expected = 86904;
		Integer actual = SUT.giveMeOne(Integer.class);

		then(actual).isEqualTo(expected);
	}

	@Seed(1)
	@RepeatedTest(100)
	void longReturnsSame() {
		Long expected = -1555898L;
		Long actual = SUT.giveMeOne(Long.class);

		then(actual).isEqualTo(expected);
	}

	@Seed(1)
	@RepeatedTest(100)
	void giveMeListReturnsSame() {
		List<String> expected = Arrays.asList(
			"㼌✠섨ꝓ仛禦催ᘓ蓊類౺阹瞻",
			"婵얎⽒竻·俌欕悳잸횑ٻ킐結㗗蜵ꓣ몒둡塸聩",
			"ᣮ鎊熇捺셾壍Ꜻꌩ垅凗❉償粐믩࠱哠횛䄻㹦䤔᫿琬梅䨊"
		);

		List<String> actual = SUT.giveMe(String.class, 3);

		then(actual).isEqualTo(expected);
	}

	@Seed(1)
	@RepeatedTest(100)
	void arbitraryBuilderSampleReturnsSame() {
		String expected = "㼌✠섨ꝓ仛禦催ᘓ蓊類౺阹瞻";

		String actual = SUT.giveMeBuilder(String.class).sample();

		then(actual).isEqualTo(expected);
	}

	@Seed(1)
	@RepeatedTest(100)
	void builderSetPreservesDeterminism() {
		String fixedValue = "fixed";

		String actual = SUT.giveMeBuilder(String.class).set("$", fixedValue).sample();

		then(actual).isEqualTo(fixedValue);
	}

	@RepeatedTest(100)
	void noSeedAnnotationFallsBackToMethodHashDeterministically() {
		String actual = SUT.giveMeOne(String.class);

		if (!noSeedAnnotationFirstValueCaptured) {
			noSeedAnnotationFirstValue = actual;
			noSeedAnnotationFirstValueCaptured = true;
			return;
		}
		then(actual).isEqualTo(noSeedAnnotationFirstValue);
	}

	@Seed(1)
	@RepeatedTest(100)
	void pojoReturnsSame() {
		Person expected = new Person();
		expected.setName("㼌✠섨ꝓ仛禦催ᘓ蓊類౺阹瞻");
		expected.setAge(-3336);

		Person actual = SUT.giveMeOne(Person.class);

		then(actual).isEqualTo(expected);
	}

	@Seed(1)
	@RepeatedTest(100)
	void mapReturnsSame() {
		Map<String, Integer> expected = new HashMap<>();
		expected.put("\u2f52\u7afb\u00b7\u4fcc\u6b15\u60b3\uc7b8\ud691\u067b\ud090\u7d50\u35d7\u8735", 286);
		expected.put("\u3f0c\u2720\uc128\ua753\u4edb\u79a6\u50ac\u1613\u84ca\u985e\u0c7a\u9639\u77bb", 29413);

		Map<String, Integer> actual = SUT.giveMeOne(new TypeReference<Map<String, Integer>>() {
		});

		then(actual).isEqualTo(expected);
	}

	@Seed(1)
	@RepeatedTest(100)
	void seedResetsBetweenInvocationsDespitePollution() {
		String expected = "㼌✠섨ꝓ仛禦催ᘓ蓊類౺阹瞻";

		String actual = SUT.giveMeOne(String.class);
		for (int i = 0; i < 50; i++) {
			SUT.giveMeOne(String.class);
		}

		then(actual).isEqualTo(expected);
	}

	@Seed(1)
	@RepeatedTest(100)
	void thenApplyWithChildSampleIsDeterministic() {
		// given — a builder that uses thenApply to inject a separately-sampled child
		Parent actual = SUT.giveMeBuilder(Parent.class)
			.thenApply((parent, b) -> b.set("child", SUT.giveMeBuilder(Child.class).sample()))
			.sample();

		// then — under @Seed(1), every iteration must produce this exact child
		Child expected = new Child();
		expected.setLabel("\ub146\u4450\u0441\ub1bd\u1f9a\u4456\u9a80\uf97e\ud5bb\ua4ad\u3310\u12b3\u98b3\u3b9b"
			+ "\u3109\u2c2f\ubc1e\u598e\uc838\ud7f0");
		expected.setOptions(Arrays.asList(
			"\u32d6\u5bb7\u1d32\u8129\u6d5c\uceaf\u9678\u65ef\u9a20\u88d9\u3e9d\u6f6e\u4347\uc1f9"
				+ "\u9115\ufb23\u809c\u7ac2\ua7f9\u38fa\u7f45\u0572\u9b18\ua79e\u954b\u112d\u89c4\u129d"
				+ "\u95f4\ua815\uc94d\u9896\u6c76\ucca9\u45db\u920c\u6fa5\u4c43\u8d25\ua522\u8319",
			"\uaa96\u2316\u32ce\u5fa3\u6d0f\ua276\u40b7\u59e7\ub8c0\u1ed1\u91e9\u7435\u2583\u76fb"
				+ "\u9736\ud400\uc02b"
		));
		then(actual.getChild()).isEqualTo(expected);
	}

	@Data
	public static class Person {
		private String name;
		private Integer age;
	}

	@Data
	public static class Parent {
		private String name;
		private Child child;
	}

	@Data
	public static class Child {
		private String label;
		private List<String> options;
	}
}
