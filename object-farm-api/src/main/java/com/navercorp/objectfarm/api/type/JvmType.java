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
import java.util.Collections;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Represents a JVM type with complete type information, including generics and annotations.
 * <p>
 * JvmType encapsulates both the raw type and its type parameters, providing a structured
 * representation of Java types at runtime. It focuses on concrete, resolvable types
 * and ignores unbounded wildcards (?, ? extends, ? super) that cannot be instantiated.
 * <p>
 * Type structure examples:
 * <ul>
 *   <li>{@code List<String>} → {raw: List, typeVariables: [String]}</li>
 *   <li>{@code List<List<String>>} → {raw: List, typeVariables: [{raw: List, typeVariables: [String]}]}</li>
 *   <li>{@code Map<String, Integer>} → {raw: Map, typeVariables: [String, Integer]}</li>
 * </ul>
 * <p>
 * This abstraction allows for:
 * <ul>
 *   <li>Type-safe object creation and manipulation</li>
 *   <li>Generic type preservation during runtime</li>
 *   <li>Annotation-aware type handling</li>
 *   <li>Complex nested generic type support</li>
 * </ul>
 */
public interface JvmType {
	/**
	 * Returns the raw class type, stripping away all generic type information.
	 *
	 * @return the raw Class object representing this type
	 */
	Class<?> getRawType();

	/**
	 * Returns the type arguments for generic types.
	 * For non-generic types, this returns an empty list.
	 *
	 * @return a list of type variables, or empty list for non-generic types
	 */
	default List<? extends JvmType> getTypeVariables() {
		return Collections.emptyList();
	}

	/**
	 * Returns all annotations present on this type.
	 *
	 * @return a list of annotations associated with this type
	 */
	List<Annotation> getAnnotations();

	/**
	 * Returns the component type if this is an array type.
	 * <p>
	 * For array types like {@code String[]}, returns the component type ({@code String}).
	 * For generic array types like {@code GenericClass<String>[]}, returns the parameterized
	 * component type ({@code GenericClass<String>}) with generic information preserved.
	 * <p>
	 * For non-array types, returns {@code null}.
	 *
	 * @return the component JvmType if this is an array, null otherwise
	 */
	@Nullable
	default JvmType getComponentType() {
		return null;
	}

	/**
	 * Returns whether this type is nullable.
	 * <p>
	 * For most JVM types, nullability is unknown (returns {@code null}).
	 * Language-specific implementations (e.g., Kotlin) may override this
	 * to provide actual nullability information from their type system.
	 *
	 * @return {@code true} if nullable, {@code false} if non-nullable,
	 *         or {@code null} if nullability is unknown
	 */
	@Nullable
	default Boolean getNullable() {
		return null;
	}

	/**
	 * Returns whether this type has no class of its own.
	 * <p>
	 * The raw type of a classless type is a marker class shared by every classless type, so it does not identify
	 * the type. Cycle detection, which compares raw types, does not track a classless type, or a nested one would
	 * look like a cycle of the marker class and stop its expansion.
	 *
	 * @return {@code true} if the raw type is a shared marker class rather than the class of this type
	 */
	default boolean isClassless() {
		return false;
	}

}
