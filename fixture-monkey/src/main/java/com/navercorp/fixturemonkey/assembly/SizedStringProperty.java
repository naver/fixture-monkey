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

import java.lang.annotation.Annotation;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.navercorp.fixturemonkey.api.property.Property;
import com.navercorp.objectfarm.api.type.JvmType;

final class SizedStringProperty implements Property {
	private final Property delegate;
	private final int length;

	SizedStringProperty(Property delegate, int length) {
		this.delegate = delegate;
		this.length = length;
	}

	int getLength() {
		return length;
	}

	@Override
	public JvmType getJvmType() {
		return delegate.getJvmType();
	}

	@Override
	public @Nullable String getName() {
		return delegate.getName();
	}

	@Override
	public List<Annotation> getAnnotations() {
		return delegate.getAnnotations();
	}

	@Override
	public <T extends Annotation> Optional<T> getAnnotation(Class<T> annotationClass) {
		return delegate.getAnnotation(annotationClass);
	}

	@Override
	public @Nullable Boolean isNullable() {
		return delegate.isNullable();
	}

	@Override
	public String toString() {
		return "SizedStringProperty{"
			+ "delegate=" + delegate
			+ ", length=" + length + '}';
	}
}
