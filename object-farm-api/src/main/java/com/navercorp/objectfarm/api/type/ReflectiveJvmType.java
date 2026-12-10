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

package com.navercorp.objectfarm.api.type;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedType;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

/**
 * Reflection-backed {@link JvmType} implementation.
 * <p>
 * Represents any JVM type whose identity is anchored on a real {@link Class} obtained
 * via Java reflection — covering Java, Kotlin, Scala, and other JVM languages alike.
 * Language-specific metadata that can be expressed through {@link JvmType}'s abstract
 * channels (raw type, type variables, annotations, component type, nullability)
 * is carried directly on this type; no language-specific subclass is required.
 * <p>
 * Contrast with {@link com.navercorp.objectfarm.api.input.ClasslessJvmType}, which
 * represents types that have no backing {@link Class}, such as schema-defined types.
 */
public final class ReflectiveJvmType implements JvmType {
	private final Class<?> rawType;
	private final List<? extends JvmType> typeVariables;
	private final List<Annotation> annotations;
	@Nullable
	private final JvmType componentType;
	@Nullable
	private final Boolean nullable;
	private int cachedHashCode;

	/**
	 * Use for a bare raw class with no generics, annotations, or nullability information.
	 * This is the common case for constants and simple value types (e.g. {@code String.class}).
	 */
	public ReflectiveJvmType(Class<?> rawType) {
		this(rawType, Collections.emptyList(), Collections.emptyList());
	}

	/**
	 * Use when the raw class plus its generics and annotations are known but nullability is not
	 * (nullability defaults to {@code null}, meaning "unknown").
	 * The component type is derived automatically: for an array raw type, {@code typeVariables}
	 * are treated as the component type's generics.
	 */
	public ReflectiveJvmType(Class<?> rawType, List<? extends JvmType> typeVariables, List<Annotation> annotations) {
		this(rawType, typeVariables, annotations, deriveComponentType(rawType, typeVariables), null);
	}

	/**
	 * Use when the raw class, generics, annotations, and an explicit nullability are all known.
	 * The component type is derived automatically, as in
	 * {@link #ReflectiveJvmType(Class, List, List)}.
	 */
	public ReflectiveJvmType(
		Class<?> rawType,
		List<? extends JvmType> typeVariables,
		List<Annotation> annotations,
		@Nullable Boolean nullable
	) {
		this(rawType, typeVariables, annotations, deriveComponentType(rawType, typeVariables), nullable);
	}

	/**
	 * Canonical constructor that all other {@code Class}-based constructors delegate to.
	 * Use when the component type must be supplied explicitly rather than derived &mdash; for
	 * example, to preserve a container or array element type taken from an existing
	 * {@link JvmType} (see {@code SingleElementProperty}).
	 */
	public ReflectiveJvmType(
		Class<?> rawType,
		List<? extends JvmType> typeVariables,
		List<Annotation> annotations,
		@Nullable JvmType componentType,
		@Nullable Boolean nullable
	) {
		this.rawType = rawType;
		this.typeVariables = typeVariables;
		this.annotations = annotations;
		this.componentType = componentType;
		this.nullable = nullable;
	}

	/**
	 * Use when building from a reflection-backed type reference. Resolves wildcards to their
	 * upper bound and derives the raw type, generics, annotations, and component type from the
	 * JDK {@link AnnotatedType}.
	 */
	public ReflectiveJvmType(ObjectTypeReference<?> typeReference) {
		AnnotatedType originalType = typeReference.getAnnotatedType();
		// Resolve wildcard types to their upper bound
		AnnotatedType resolvedType = Types.resolveWildcardType(originalType);
		this.rawType = Types.getActualType(resolvedType);
		this.typeVariables = Types.getGenericsTypes(resolvedType).stream()
			.map(annotatedType -> new ReflectiveJvmType(Types.toTypeReference(annotatedType)))
			.collect(Collectors.toList());
		this.componentType = resolveComponentType(resolvedType, this.rawType);
		this.annotations = Arrays.stream(resolvedType.getAnnotations())
			.collect(Collectors.toList());
		this.nullable = null;
	}

	@Nullable
	private static JvmType resolveComponentType(AnnotatedType annotatedType, Class<?> rawType) {
		Type type = annotatedType.getType();
		if (type instanceof GenericArrayType) {
			Type genericComponentType = ((GenericArrayType)type).getGenericComponentType();
			return new ReflectiveJvmType(
				Types.toTypeReference(Types.generateAnnotatedTypeWithoutAnnotation(genericComponentType)
				)
			);
		}
		if (rawType.isArray()) {
			return new ReflectiveJvmType(rawType.getComponentType());
		}
		return null;
	}

	@Nullable
	private static JvmType deriveComponentType(Class<?> rawType, List<? extends JvmType> typeVariables) {
		if (!rawType.isArray()) {
			return null;
		}
		Class<?> componentClass = rawType.getComponentType();
		// Preserve the legacy convention: when constructing an array type with typeVariables,
		// those typeVariables represent the component type's generics.
		return new ReflectiveJvmType(componentClass, typeVariables, Collections.emptyList());
	}

	@Override
	public Class<?> getRawType() {
		return rawType;
	}

	@Override
	public List<? extends JvmType> getTypeVariables() {
		return typeVariables;
	}

	@Override
	public List<Annotation> getAnnotations() {
		return annotations;
	}

	@Override
	@Nullable
	public Boolean getNullable() {
		return nullable;
	}

	@Override
	@Nullable
	public JvmType getComponentType() {
		return componentType;
	}

	@Override
	public boolean equals(@Nullable Object obj) {
		if (obj == null || getClass() != obj.getClass()) {
			return false;
		}
		ReflectiveJvmType other = (ReflectiveJvmType)obj;
		return Objects.equals(rawType, other.rawType)
			&& Objects.equals(typeVariables, other.typeVariables)
			&& Objects.equals(annotations, other.annotations)
			&& Objects.equals(componentType, other.componentType);
	}

	@Override
	public int hashCode() {
		int hash = cachedHashCode;
		if (hash == 0) {
			hash = Objects.hash(rawType, typeVariables, annotations, componentType);
			if (hash == 0) {
				hash = 1;
			}
			cachedHashCode = hash;
		}
		return hash;
	}
}
