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

package com.navercorp.fixturemonkey.api.jqwik;

import static org.assertj.core.api.BDDAssertions.then;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.MonthDay;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import net.jqwik.time.api.Dates;

import com.navercorp.fixturemonkey.api.constraint.JavaConstraintGenerator;
import com.navercorp.fixturemonkey.api.constraint.JavaContainerConstraint;
import com.navercorp.fixturemonkey.api.constraint.JavaDateTimeConstraint;
import com.navercorp.fixturemonkey.api.constraint.JavaDecimalConstraint;
import com.navercorp.fixturemonkey.api.constraint.JavaIntegerConstraint;
import com.navercorp.fixturemonkey.api.constraint.JavaStringConstraint;
import com.navercorp.fixturemonkey.api.generator.ArbitraryGeneratorContext;

class JqwikJavaTimeArbitraryResolverTest {
	private static final LocalDateTime MIN = LocalDateTime.of(2026, 12, 25, 12, 0);
	private static final LocalDateTime MAX = LocalDateTime.of(2026, 12, 27, 12, 0);
	private static final int SAMPLE_SIZE = 100;

	@Test
	void localDatesExcludeDaysOfMinAndMax() {
		// given
		JqwikJavaTimeArbitraryResolver sut = resolver(MIN, MAX);

		// when
		List<LocalDate> actual = sut.localDates(Dates.dates(), null)
			.sampleStream()
			.limit(SAMPLE_SIZE)
			.collect(Collectors.toList());

		// then
		then(actual).containsOnly(LocalDate.of(2026, 12, 26));
	}

	@Test
	void monthDaysExcludeDaysOfMinAndMax() {
		// given
		JqwikJavaTimeArbitraryResolver sut = resolver(MIN, MAX);

		// when
		List<MonthDay> actual = sut.monthDays(Dates.monthDays(), null)
			.sampleStream()
			.limit(SAMPLE_SIZE)
			.collect(Collectors.toList());

		// then
		then(actual).containsOnly(MonthDay.of(12, 26));
	}

	@Test
	void monthDaysKeepLastDayOfYearAsMin() {
		// given
		JqwikJavaTimeArbitraryResolver sut = resolver(LocalDateTime.of(2026, 12, 31, 12, 0), null);

		// when
		List<MonthDay> actual = sut.monthDays(Dates.monthDays(), null)
			.sampleStream()
			.limit(SAMPLE_SIZE)
			.collect(Collectors.toList());

		// then
		then(actual).containsOnly(MonthDay.of(12, 31));
	}

	@Test
	void monthDaysKeepFirstDayOfYearAsMax() {
		// given
		JqwikJavaTimeArbitraryResolver sut = resolver(null, LocalDateTime.of(2027, 1, 1, 12, 0));

		// when
		List<MonthDay> actual = sut.monthDays(Dates.monthDays(), null)
			.sampleStream()
			.limit(SAMPLE_SIZE)
			.collect(Collectors.toList());

		// then
		then(actual).containsOnly(MonthDay.of(1, 1));
	}

	private static JqwikJavaTimeArbitraryResolver resolver(LocalDateTime min, LocalDateTime max) {
		return new JqwikJavaTimeArbitraryResolver(new DateTimeConstraintGenerator(min, max));
	}

	private static class DateTimeConstraintGenerator implements JavaConstraintGenerator {
		private final LocalDateTime min;
		private final LocalDateTime max;

		DateTimeConstraintGenerator(LocalDateTime min, LocalDateTime max) {
			this.min = min;
			this.max = max;
		}

		@Override
		public JavaStringConstraint generateStringConstraint(ArbitraryGeneratorContext context) {
			return null;
		}

		@Override
		public JavaIntegerConstraint generateIntegerConstraint(ArbitraryGeneratorContext context) {
			return null;
		}

		@Override
		public JavaDecimalConstraint generateDecimalConstraint(ArbitraryGeneratorContext context) {
			return null;
		}

		@Override
		public JavaContainerConstraint generateContainerConstraint(ArbitraryGeneratorContext context) {
			return null;
		}

		@Override
		public JavaDateTimeConstraint generateDateTimeConstraint(ArbitraryGeneratorContext context) {
			return new JavaDateTimeConstraint(
				min == null ? null : () -> min,
				max == null ? null : () -> max
			);
		}
	}
}
