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

package com.navercorp.fixturemonkey.assembly;

import java.math.BigInteger;

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;
import org.jspecify.annotations.Nullable;

import com.navercorp.fixturemonkey.api.constraint.JavaConstraintGenerator;
import com.navercorp.fixturemonkey.api.constraint.JavaContainerConstraint;
import com.navercorp.fixturemonkey.api.constraint.JavaDateTimeConstraint;
import com.navercorp.fixturemonkey.api.constraint.JavaDecimalConstraint;
import com.navercorp.fixturemonkey.api.constraint.JavaIntegerConstraint;
import com.navercorp.fixturemonkey.api.constraint.JavaStringConstraint;
import com.navercorp.fixturemonkey.api.generator.ArbitraryGeneratorContext;
import com.navercorp.fixturemonkey.api.property.Property;

/**
 * Generates the length of a {@link String} a size was declared for, such as by {@code size("name", 5)}, in place of
 * the length the given {@link JavaConstraintGenerator} generates, such as from {@code @Size}. The other constraints
 * of the String, such as {@code @NotBlank} or {@code @Pattern}, are kept.
 */
@API(since = "1.2.6", status = Status.INTERNAL)
public final class SizedStringConstraintGenerator implements JavaConstraintGenerator {
	private final JavaConstraintGenerator delegate;

	private SizedStringConstraintGenerator(JavaConstraintGenerator delegate) {
		this.delegate = delegate;
	}

	/**
	 * Wraps the given generator, unless it is already wrapped.
	 *
	 * @param delegate the generator generating the constraints of a String whose size was not declared
	 * @return the generator generating the declared length of a String
	 */
	public static JavaConstraintGenerator wrap(JavaConstraintGenerator delegate) {
		if (delegate instanceof SizedStringConstraintGenerator) {
			return delegate;
		}
		return new SizedStringConstraintGenerator(delegate);
	}

	@Override
	public @Nullable JavaStringConstraint generateStringConstraint(ArbitraryGeneratorContext context) {
		JavaStringConstraint constraint = delegate.generateStringConstraint(context);
		Property property = context.getResolvedProperty();
		if (!(property instanceof SizedStringProperty)) {
			return constraint;
		}

		BigInteger length = BigInteger.valueOf(((SizedStringProperty)property).getLength());
		if (constraint == null) {
			return new JavaStringConstraint(length, length, false, false, false, null, false);
		}
		return new JavaStringConstraint(
			length,
			length,
			constraint.isDigits(),
			constraint.isNotNull(),
			constraint.isNotBlank(),
			constraint.getPattern(),
			constraint.isEmail()
		);
	}

	@Override
	public @Nullable JavaIntegerConstraint generateIntegerConstraint(ArbitraryGeneratorContext context) {
		return delegate.generateIntegerConstraint(context);
	}

	@Override
	public @Nullable JavaDecimalConstraint generateDecimalConstraint(ArbitraryGeneratorContext context) {
		return delegate.generateDecimalConstraint(context);
	}

	@Override
	public @Nullable JavaContainerConstraint generateContainerConstraint(ArbitraryGeneratorContext context) {
		return delegate.generateContainerConstraint(context);
	}

	@Override
	public @Nullable JavaDateTimeConstraint generateDateTimeConstraint(ArbitraryGeneratorContext context) {
		return delegate.generateDateTimeConstraint(context);
	}
}
