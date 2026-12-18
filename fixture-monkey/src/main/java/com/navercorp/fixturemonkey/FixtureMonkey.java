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

package com.navercorp.fixturemonkey;

import static java.util.stream.Collectors.toList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Stream;

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;
import org.jspecify.annotations.Nullable;

import net.jqwik.api.Arbitrary;

import com.navercorp.fixturemonkey.api.context.MonkeyContext;
import com.navercorp.fixturemonkey.api.matcher.Matcher;
import com.navercorp.fixturemonkey.api.matcher.NamedMatcher;
import com.navercorp.fixturemonkey.api.matcher.PriorityMatcherOperator;
import com.navercorp.fixturemonkey.api.option.FixtureMonkeyOptions;
import com.navercorp.fixturemonkey.api.property.Property;
import com.navercorp.fixturemonkey.api.property.RootProperty;
import com.navercorp.fixturemonkey.api.property.TreeRootProperty;
import com.navercorp.fixturemonkey.api.property.TypeParameterProperty;
import com.navercorp.fixturemonkey.api.type.LazyAnnotatedType;
import com.navercorp.fixturemonkey.api.type.TypeReference;
import com.navercorp.fixturemonkey.api.type.Types;
import com.navercorp.fixturemonkey.builder.ArbitraryBuilderContext;
import com.navercorp.fixturemonkey.builder.ArbitraryBuilderContextProvider;
import com.navercorp.fixturemonkey.builder.DefaultArbitraryBuilder;
import com.navercorp.fixturemonkey.builder.JavaTypeDefaultTypeArbitraryBuilder;
import com.navercorp.fixturemonkey.customizer.MonkeyDirectiveFactory;
import com.navercorp.fixturemonkey.customizer.PathDirective;
import com.navercorp.fixturemonkey.customizer.Scope;
import com.navercorp.fixturemonkey.customizer.ScopeSelector;
import com.navercorp.fixturemonkey.experimental.ExperimentalArbitraryBuilder;
import com.navercorp.fixturemonkey.planner.AssemblyPlanner;
import com.navercorp.fixturemonkey.resolver.ArbitraryResolver;
import com.navercorp.fixturemonkey.resolver.ManipulatorOptimizer;
import com.navercorp.fixturemonkey.tracing.AssemblyTracer;
import com.navercorp.objectfarm.api.expression.PathExpression;
import com.navercorp.objectfarm.api.type.JvmType;

@API(since = "0.4.0", status = Status.MAINTAINED)
public final class FixtureMonkey {

	private final FixtureMonkeyOptions fixtureMonkeyOptions;
	private final ManipulatorOptimizer manipulatorOptimizer;
	private final MonkeyContext monkeyContext;
	private final MonkeyDirectiveFactory monkeyManipulatorFactory;

	private final AssemblyPlanner assemblyPlanner;

	private final AssemblyTracer tracer;
	private final Map<Class<?>, Set<Property>> inferredPropertiesCache = new ConcurrentHashMap<>();
	private final Map<JvmType, List<Scope>> definedScopesByRootType = new ConcurrentHashMap<>();
	private final Map<String, Integer> weightsByName;
	private volatile List<Scope> registeredScopes = Collections.emptyList();

	public FixtureMonkey(
		FixtureMonkeyOptions fixtureMonkeyOptions,
		ManipulatorOptimizer manipulatorOptimizer,
		List<PriorityMatcherOperator<Function<FixtureMonkey, ? extends ArbitraryBuilder<?>>>> registeredBuilders,
		MonkeyDirectiveFactory monkeyManipulatorFactory
	) {
		this(
			fixtureMonkeyOptions,
			manipulatorOptimizer,
			registeredBuilders,
			monkeyManipulatorFactory,
			null,
			AssemblyTracer.noOp()
		);
	}

	public FixtureMonkey(
		FixtureMonkeyOptions fixtureMonkeyOptions,
		ManipulatorOptimizer manipulatorOptimizer,
		List<PriorityMatcherOperator<Function<FixtureMonkey, ? extends ArbitraryBuilder<?>>>> registeredBuilders,
		MonkeyDirectiveFactory monkeyManipulatorFactory,
		@Nullable AssemblyPlanner assemblyPlanner
	) {
		this(
			fixtureMonkeyOptions,
			manipulatorOptimizer,
			registeredBuilders,
			monkeyManipulatorFactory,
			assemblyPlanner,
			AssemblyTracer.noOp()
		);
	}

	public FixtureMonkey(
		FixtureMonkeyOptions fixtureMonkeyOptions,
		ManipulatorOptimizer manipulatorOptimizer,
		List<PriorityMatcherOperator<Function<FixtureMonkey, ? extends ArbitraryBuilder<?>>>> registeredBuilders,
		MonkeyDirectiveFactory monkeyManipulatorFactory,
		@Nullable AssemblyPlanner assemblyPlanner,
		AssemblyTracer tracer
	) {
		this.fixtureMonkeyOptions = fixtureMonkeyOptions;
		this.manipulatorOptimizer = manipulatorOptimizer;
		this.monkeyContext = MonkeyContext.builder(fixtureMonkeyOptions).build();
		this.monkeyManipulatorFactory = monkeyManipulatorFactory;
		this.assemblyPlanner = assemblyPlanner != null
			? assemblyPlanner
			: new AssemblyPlanner();
		this.tracer = tracer;
		this.weightsByName = weightsByNameOf(registeredBuilders);
		this.registeredScopes = registeredScopesOf(registeredBuilders);
	}

	public static FixtureMonkeyBuilder builder() {
		return new FixtureMonkeyBuilder();
	}

	public static FixtureMonkey create() {
		return builder().build();
	}

	public <T> ArbitraryBuilder<T> giveMeBuilder(Class<T> type) {
		TypeReference<T> typeReference = new TypeReference<T>(type) {
		};
		return giveMeBuilder(typeReference);
	}

	public <T> ArbitraryBuilder<T> giveMeBuilder(TypeReference<T> type) {
		TreeRootProperty rootProperty = new RootProperty(
			new TypeParameterProperty(type.getJvmType())
		);

		ArbitraryBuilderContext newActiveBuilderContext = ArbitraryBuilderContext.newBuilderContext(
			monkeyContext,
			assemblyPlanner.newBuilderScope()
		);

		return new DefaultArbitraryBuilder<>(
			rootProperty,
			new ArbitraryResolver(
				monkeyContext,
				assemblyPlanner,
				tracer,
				inferredPropertiesCache,
				() -> registeredScopes,
				weightsByName,
				definedScopesByRootType
			),
			monkeyManipulatorFactory,
			newActiveBuilderContext,
			monkeyContext,
			fixtureMonkeyOptions.getInstantiatorProcessor()
		);
	}

	public <T> ArbitraryBuilder<T> giveMeBuilder(T value) {
		ArbitraryBuilderContext newActiveBuilderContext = ArbitraryBuilderContext.newBuilderContext(
			monkeyContext,
			assemblyPlanner.newBuilderScope()
		);

		PathDirective directive = monkeyManipulatorFactory.newDirective(
			PathExpression.root(),
			value
		);
		newActiveBuilderContext.addDirective(directive);

		return new DefaultArbitraryBuilder<>(
			new RootProperty(new TypeParameterProperty(
				Types.toJvmType(new LazyAnnotatedType<>(() -> value), Collections.emptyList())
			)),
			new ArbitraryResolver(
				monkeyContext,
				assemblyPlanner,
				tracer,
				inferredPropertiesCache,
				() -> registeredScopes,
				weightsByName,
				definedScopesByRootType
			),
			monkeyManipulatorFactory,
			newActiveBuilderContext,
			monkeyContext,
			fixtureMonkeyOptions.getInstantiatorProcessor()
		);
	}

	public <T> ExperimentalArbitraryBuilder<T> giveMeExperimentalBuilder(Class<T> type) {
		return (ExperimentalArbitraryBuilder<T>)giveMeBuilder(type);
	}

	public <T> ExperimentalArbitraryBuilder<T> giveMeExperimentalBuilder(TypeReference<T> type) {
		return (ExperimentalArbitraryBuilder<T>)giveMeBuilder(type);
	}

	public <T> JavaTypeArbitraryBuilder<T> giveMeJavaBuilder(T value) {
		return new JavaTypeDefaultTypeArbitraryBuilder<>(this.giveMeBuilder(value));
	}

	public <T> JavaTypeArbitraryBuilder<T> giveMeJavaBuilder(Class<T> type) {
		return new JavaTypeDefaultTypeArbitraryBuilder<>(this.giveMeBuilder(type));
	}

	public <T> JavaTypeArbitraryBuilder<T> giveMeJavaBuilder(TypeReference<T> type) {
		return new JavaTypeDefaultTypeArbitraryBuilder<>(this.giveMeBuilder(type));
	}

	public <T> Stream<T> giveMe(Class<T> type) {
		return Stream.generate(() -> this.giveMeBuilder(type).sample());
	}

	public <T> Stream<T> giveMe(TypeReference<T> typeReference) {
		return Stream.generate(() -> this.giveMeBuilder(typeReference).sample());
	}

	public <T> List<T> giveMe(Class<T> type, int size) {
		return this.giveMe(type).limit(size).collect(toList());
	}

	public <T> List<T> giveMe(TypeReference<T> typeReference, int size) {
		return this.giveMe(typeReference).limit(size).collect(toList());
	}

	public <T> @Nullable T giveMeOne(Class<T> type) {
		return this.giveMe(type, 1).get(0);
	}

	public <T> @Nullable T giveMeOne(TypeReference<T> typeReference) {
		return this.giveMe(typeReference, 1).get(0);
	}

	public <T> Arbitrary<T> giveMeArbitrary(Class<T> type) {
		return this.giveMeBuilder(type).build();
	}

	public <T> Arbitrary<T> giveMeArbitrary(TypeReference<T> typeReference) {
		return this.giveMeBuilder(typeReference).build();
	}

	private List<Scope> registeredScopesOf(
		List<PriorityMatcherOperator<Function<FixtureMonkey, ? extends ArbitraryBuilder<?>>>> registeredBuilders
	) {
		List<Scope> scopes = new ArrayList<>();
		for (PriorityMatcherOperator<Function<FixtureMonkey, ? extends ArbitraryBuilder<?>>> registered
			: registeredBuilders) {
			Matcher matcher = registered.getMatcher();
			String name = null;
			if (matcher instanceof NamedMatcher) {
				NamedMatcher namedMatcher = (NamedMatcher)matcher;
				name = namedMatcher.getRegisteredName();
				matcher = namedMatcher.getMatcher();
			}
			ArbitraryBuilderContext context =
				((ArbitraryBuilderContextProvider)registered.getOperator().apply(this)).getActiveContext();
			if (!context.getSelectedNames().isEmpty()) {
				throw new IllegalArgumentException(
					"selectName is not supported in a registered ArbitraryBuilder. names: "
						+ context.getSelectedNames()
				);
			}
			scopes.add(context.toScope(ScopeSelector.of(matcher), registered.getPriority(), name));
		}
		return Collections.unmodifiableList(scopes);
	}

	private static Map<String, Integer> weightsByNameOf(
		List<PriorityMatcherOperator<Function<FixtureMonkey, ? extends ArbitraryBuilder<?>>>> registeredBuilders
	) {
		Map<String, Integer> weightsByName = new HashMap<>();
		for (PriorityMatcherOperator<Function<FixtureMonkey, ? extends ArbitraryBuilder<?>>> registered
			: registeredBuilders) {
			if (!(registered.getMatcher() instanceof NamedMatcher)) {
				continue;
			}
			NamedMatcher namedMatcher = (NamedMatcher)registered.getMatcher();
			String name = namedMatcher.getRegisteredName();
			if (weightsByName.put(name, namedMatcher.getWeight()) != null) {
				throw new IllegalArgumentException("Duplicated ArbitraryBuilder name: " + name);
			}
		}
		return Collections.unmodifiableMap(weightsByName);
	}
}
