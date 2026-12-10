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

package com.navercorp.objectfarm.api.input;

import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import com.navercorp.objectfarm.api.nodecandidate.CreationMethod.CreationMethodType;
import com.navercorp.objectfarm.api.type.JvmType;

/**
 * A JvmType that has no loaded Java class of its own and is described by its name, type arguments and members.
 * <p>
 * It represents types defined through schemas, such as JSON Schema and TypeScript-like definitions, and classes
 * declared in source but not loaded, such as classes seen by a compiler, within the existing type infrastructure
 * without requiring actual Java class generation. The members are given as they are with the type arguments.
 * <p>
 * Example usage:
 * <pre>{@code
 * ClasslessJvmType userType = ClasslessJvmType.builder("User")
 *     .member("name", new ReflectiveJvmType(String.class))
 *     .member("age", new ReflectiveJvmType(Integer.class))
 *     .build();
 * }</pre>
 */
public final class ClasslessJvmType implements JvmType {
	private final String typeName;
	private final List<JvmType> typeArguments;
	private final List<ClasslessMember> members;
	private final List<Annotation> annotations;

	private ClasslessJvmType(
		String typeName,
		List<JvmType> typeArguments,
		List<ClasslessMember> members,
		List<Annotation> annotations
	) {
		this.typeName = Objects.requireNonNull(typeName, "Type name must not be null");
		this.typeArguments = Collections.unmodifiableList(new ArrayList<>(typeArguments));
		this.members = Collections.unmodifiableList(new ArrayList<>(members));
		this.annotations = Collections.unmodifiableList(new ArrayList<>(annotations));
	}

	/**
	 * Creates a new builder for ClasslessJvmType.
	 *
	 * @param typeName the name of the classless type
	 * @return a new builder instance
	 */
	public static Builder builder(String typeName) {
		return new Builder(typeName);
	}

	/**
	 * Returns the name of this classless type.
	 *
	 * @return the type name
	 */
	public String getTypeName() {
		return typeName;
	}

	/**
	 * Returns the members of this classless type.
	 *
	 * @return unmodifiable list of members
	 */
	public List<ClasslessMember> getMembers() {
		return members;
	}

	@Override
	public boolean isClassless() {
		return true;
	}

	/**
	 * Returns a marker class for classless types.
	 * This is used to identify classless types in the type system.
	 *
	 * @return ClasslessObject.class as a marker
	 */
	@Override
	public Class<?> getRawType() {
		return ClasslessObject.class;
	}

	/**
	 * Returns the type arguments of this classless type.
	 *
	 * @return the type arguments, or an empty list if the type is not given type arguments
	 */
	@Override
	public List<? extends JvmType> getTypeVariables() {
		return typeArguments;
	}

	@Override
	public List<Annotation> getAnnotations() {
		return annotations;
	}

	@Override
	public boolean equals(@Nullable Object obj) {
		if (this == obj) {
			return true;
		}
		if (obj == null || getClass() != obj.getClass()) {
			return false;
		}
		ClasslessJvmType that = (ClasslessJvmType)obj;
		return Objects.equals(typeName, that.typeName)
			&& Objects.equals(typeArguments, that.typeArguments)
			&& Objects.equals(members, that.members)
			&& Objects.equals(annotations, that.annotations);
	}

	@Override
	public int hashCode() {
		return Objects.hash(typeName, typeArguments, members, annotations);
	}

	@Override
	public String toString() {
		return "ClasslessJvmType{typeName='" + typeName + "', typeArguments=" + typeArguments + ", members=" + members
			+ ", annotations=" + annotations + "}";
	}

	/**
	 * Builder for creating ClasslessJvmType instances.
	 */
	public static final class Builder {
		private final String typeName;
		private final List<JvmType> typeArguments = new ArrayList<>();
		private final List<ClasslessMember> members = new ArrayList<>();
		private final List<Annotation> annotations = new ArrayList<>();

		private Builder(String typeName) {
			this.typeName = typeName;
		}

		/**
		 * Adds type arguments to the classless type after the ones added before.
		 *
		 * @param typeArguments the type arguments to add
		 * @return this builder
		 */
		public Builder typeArguments(List<? extends JvmType> typeArguments) {
			this.typeArguments.addAll(typeArguments);
			return this;
		}

		/**
		 * Adds a member to the classless type with default creation method type (FIELD).
		 *
		 * @param name the member name
		 * @param type the member type
		 * @return this builder
		 */
		public Builder member(String name, JvmType type) {
			this.members.add(new ClasslessMember(name, type));
			return this;
		}

		/**
		 * Adds a member to the classless type with a specified creation method type.
		 *
		 * @param name               the member name
		 * @param type               the member type
		 * @param creationMethodType the creation method type for this member
		 * @return this builder
		 */
		public Builder member(String name, JvmType type, CreationMethodType creationMethodType) {
			this.members.add(new ClasslessMember(name, type, creationMethodType));
			return this;
		}

		/**
		 * Adds a member to the classless type.
		 *
		 * @param member the member to add
		 * @return this builder
		 */
		public Builder member(ClasslessMember member) {
			this.members.add(member);
			return this;
		}

		/**
		 * Adds multiple members to the classless type.
		 *
		 * @param members the members to add
		 * @return this builder
		 */
		public Builder members(List<ClasslessMember> members) {
			this.members.addAll(members);
			return this;
		}

		/**
		 * Adds annotations present on the classless type itself.
		 *
		 * @param annotations the annotations to add
		 * @return this builder
		 */
		public Builder annotations(List<Annotation> annotations) {
			this.annotations.addAll(annotations);
			return this;
		}

		/**
		 * Builds the ClasslessJvmType.
		 *
		 * @return the built ClasslessJvmType
		 */
		public ClasslessJvmType build() {
			return new ClasslessJvmType(typeName, typeArguments, members, annotations);
		}
	}

	/**
	 * Marker class to identify classless types.
	 * This class is used as the raw type for all ClasslessJvmType instances.
	 */
	public static final class ClasslessObject {
		private ClasslessObject() {
		}
	}
}
