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

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;
import org.jspecify.annotations.Nullable;

import com.navercorp.fixturemonkey.annotation.Order;
import com.navercorp.fixturemonkey.api.constraint.JavaConstraintGenerator;
import com.navercorp.fixturemonkey.api.container.DecomposedContainerValueFactory;
import com.navercorp.fixturemonkey.api.generator.ArbitraryContainerInfoGenerator;
import com.navercorp.fixturemonkey.api.generator.ArbitraryGenerator;
import com.navercorp.fixturemonkey.api.generator.ContainerPropertyGenerator;
import com.navercorp.fixturemonkey.api.generator.NullInjectGenerator;
import com.navercorp.fixturemonkey.api.generator.ObjectPropertyGenerator;
import com.navercorp.fixturemonkey.api.introspector.ArbitraryIntrospector;
import com.navercorp.fixturemonkey.api.introspector.MatchArbitraryIntrospector;
import com.navercorp.fixturemonkey.api.introspector.NullArbitraryIntrospector;
import com.navercorp.fixturemonkey.api.matcher.AssignableTypeMatcher;
import com.navercorp.fixturemonkey.api.matcher.Matcher;
import com.navercorp.fixturemonkey.api.matcher.MatcherOperator;
import com.navercorp.fixturemonkey.api.matcher.NamedMatcher;
import com.navercorp.fixturemonkey.api.matcher.PriorityMatcherOperator;
import com.navercorp.fixturemonkey.api.matcher.TreeMatcher;
import com.navercorp.fixturemonkey.api.matcher.TreeMatcherOperator;
import com.navercorp.fixturemonkey.api.option.BuilderContextInitializer;
import com.navercorp.fixturemonkey.api.option.FixtureMonkeyOptions;
import com.navercorp.fixturemonkey.api.option.FixtureMonkeyOptionsBuilder;
import com.navercorp.fixturemonkey.api.plugin.Plugin;
import com.navercorp.fixturemonkey.api.property.PropertyGenerator;
import com.navercorp.fixturemonkey.api.property.PropertyNameResolver;
import com.navercorp.fixturemonkey.api.random.SeedClaim;
import com.navercorp.fixturemonkey.api.type.Types;
import com.navercorp.fixturemonkey.api.validator.ArbitraryValidator;
import com.navercorp.fixturemonkey.buildergroup.ArbitraryBuilderCandidate;
import com.navercorp.fixturemonkey.buildergroup.ArbitraryBuilderGroup;
import com.navercorp.fixturemonkey.customizer.MonkeyDirectiveFactory;
import com.navercorp.fixturemonkey.experimental.ExperimentalFixtureMonkeyOptions;
import com.navercorp.fixturemonkey.planner.AssemblyPlanner;
import com.navercorp.fixturemonkey.plugin.JvmTypeSystem;
import com.navercorp.fixturemonkey.plugin.JvmTypeSystemPlugin;
import com.navercorp.fixturemonkey.resolver.ManipulatorOptimizer;
import com.navercorp.fixturemonkey.resolver.NoneManipulatorOptimizer;
import com.navercorp.fixturemonkey.seed.MonkeySeedScopeSource;
import com.navercorp.fixturemonkey.seed.SeedFileLoader;
import com.navercorp.fixturemonkey.tracing.AssemblyTracer;
import com.navercorp.objectfarm.api.input.InlinedValueResolver;
import com.navercorp.objectfarm.api.node.JvmNodePromoter;
import com.navercorp.objectfarm.api.node.LeafTypeResolver;
import com.navercorp.objectfarm.api.nodecandidate.JvmNodeCandidateGenerator;

@SuppressWarnings("unused")
@API(since = "0.4.0", status = Status.MAINTAINED)
public final class FixtureMonkeyBuilder {
	private static final int DEFAULT_PRIORITY = Integer.MAX_VALUE;

	private final FixtureMonkeyOptionsBuilder fixtureMonkeyOptionsBuilder = FixtureMonkeyOptions.builder();
	private boolean expressionStrictMode = false;
	private PropertyNameResolver defaultPropertyNameResolver;
	private final List<MatcherOperator<PropertyNameResolver>> propertyNameResolvers = new ArrayList<>();
	private final List<PriorityMatcherOperator<Function<FixtureMonkey, ? extends ArbitraryBuilder<?>>>>
		registeredArbitraryBuildersWithPriority = new ArrayList<>();
	private ManipulatorOptimizer manipulatorOptimizer = new NoneManipulatorOptimizer();
	private boolean experimentalFileSeedEnabled = false;
	private @Nullable Long seed = null;
	private final List<JvmNodePromoter> jvmNodePromoters = new ArrayList<>();
	private final List<LeafTypeResolver> leafTypeResolvers = new ArrayList<>();
	private @Nullable UnaryOperator<JvmNodeCandidateGenerator> candidateGeneratorWrapper;
	private @Nullable InlinedValueResolver inlinedValueResolver;
	private @Nullable AssemblyTracer tracer;

	public FixtureMonkeyBuilder pushPropertyGenerator(MatcherOperator<PropertyGenerator> propertyGenerator) {
		fixtureMonkeyOptionsBuilder.insertFirstPropertyGenerator(propertyGenerator);
		return this;
	}

	public FixtureMonkeyBuilder pushAssignableTypePropertyGenerator(
		Class<?> type,
		PropertyGenerator propertyGenerator
	) {
		fixtureMonkeyOptionsBuilder.insertFirstPropertyGenerator(type, propertyGenerator);
		return this;
	}

	public FixtureMonkeyBuilder pushExactTypePropertyGenerator(Class<?> type, PropertyGenerator propertyGenerator) {
		fixtureMonkeyOptionsBuilder.insertFirstPropertyGenerator(
			MatcherOperator.assignableTypeMatchOperator(type, propertyGenerator)
		);
		return this;
	}

	public FixtureMonkeyBuilder manipulatorOptimizer(ManipulatorOptimizer manipulatorOptimizer) {
		this.manipulatorOptimizer = manipulatorOptimizer;
		return this;
	}

	public FixtureMonkeyBuilder defaultObjectPropertyGenerator(
		ObjectPropertyGenerator objectPropertyGenerator
	) {
		fixtureMonkeyOptionsBuilder.defaultObjectPropertyGenerator(objectPropertyGenerator);
		return this;
	}

	public FixtureMonkeyBuilder pushAssignableTypeObjectPropertyGenerator(
		Class<?> type,
		ObjectPropertyGenerator objectPropertyGenerator
	) {
		fixtureMonkeyOptionsBuilder.insertFirstArbitraryObjectPropertyGenerator(type, objectPropertyGenerator);
		return this;
	}

	public FixtureMonkeyBuilder pushExactTypeObjectPropertyGenerator(
		Class<?> type,
		ObjectPropertyGenerator objectPropertyGenerator
	) {
		fixtureMonkeyOptionsBuilder.insertFirstArbitraryObjectPropertyGenerator(
			MatcherOperator.exactTypeMatchOperator(type, objectPropertyGenerator)
		);
		return this;
	}

	public FixtureMonkeyBuilder pushObjectPropertyGenerator(
		MatcherOperator<ObjectPropertyGenerator> objectPropertyGenerator
	) {
		fixtureMonkeyOptionsBuilder.insertFirstArbitraryObjectPropertyGenerator(objectPropertyGenerator);
		return this;
	}

	public FixtureMonkeyBuilder pushAssignableTypeContainerPropertyGenerator(
		Class<?> type,
		ContainerPropertyGenerator containerPropertyGenerator
	) {
		fixtureMonkeyOptionsBuilder.insertFirstArbitraryContainerPropertyGenerator(type, containerPropertyGenerator);
		return this;
	}

	public FixtureMonkeyBuilder pushExactTypeContainerPropertyGenerator(
		Class<?> type,
		ContainerPropertyGenerator containerPropertyGenerator
	) {
		fixtureMonkeyOptionsBuilder.insertFirstArbitraryContainerPropertyGenerator(
			MatcherOperator.exactTypeMatchOperator(type, containerPropertyGenerator)
		);
		return this;
	}

	public FixtureMonkeyBuilder pushContainerPropertyGenerator(
		MatcherOperator<ContainerPropertyGenerator> containerPropertyGenerator
	) {
		fixtureMonkeyOptionsBuilder.insertFirstArbitraryContainerPropertyGenerator(containerPropertyGenerator);
		return this;
	}

	public FixtureMonkeyBuilder pushAssignableTypePropertyNameResolver(
		Class<?> type,
		PropertyNameResolver propertyNameResolver
	) {
		this.propertyNameResolvers.add(MatcherOperator.assignableTypeMatchOperator(type, propertyNameResolver));
		return this;
	}

	public FixtureMonkeyBuilder pushExactTypePropertyNameResolver(
		Class<?> type,
		PropertyNameResolver propertyNameResolver
	) {
		this.propertyNameResolvers.add(MatcherOperator.exactTypeMatchOperator(type, propertyNameResolver));
		return this;
	}

	public FixtureMonkeyBuilder pushPropertyNameResolver(
		MatcherOperator<PropertyNameResolver> propertyNameResolver
	) {
		this.propertyNameResolvers.add(propertyNameResolver);
		return this;
	}

	public FixtureMonkeyBuilder defaultPropertyNameResolver(PropertyNameResolver propertyNameResolver) {
		this.defaultPropertyNameResolver = propertyNameResolver;
		return this;
	}

	public FixtureMonkeyBuilder pushExactTypeNullInjectGenerator(
		Class<?> type,
		NullInjectGenerator nullInjectGenerator
	) {
		fixtureMonkeyOptionsBuilder.insertFirstNullInjectGenerators(
			MatcherOperator.exactTypeMatchOperator(type, nullInjectGenerator)
		);
		return this;
	}

	public FixtureMonkeyBuilder pushAssignableTypeNullInjectGenerator(
		Class<?> type,
		NullInjectGenerator nullInjectGenerator
	) {
		fixtureMonkeyOptionsBuilder.insertFirstNullInjectGenerators(type, nullInjectGenerator);
		return this;
	}

	public FixtureMonkeyBuilder pushNullInjectGenerator(MatcherOperator<NullInjectGenerator> nullInjectGenerator) {
		fixtureMonkeyOptionsBuilder.insertFirstNullInjectGenerators(nullInjectGenerator);
		return this;
	}

	public FixtureMonkeyBuilder defaultNullInjectGenerator(NullInjectGenerator nullInjectGenerator) {
		fixtureMonkeyOptionsBuilder.defaultNullInjectGenerator(nullInjectGenerator);
		return this;
	}

	public FixtureMonkeyBuilder pushArbitraryContainerInfoGenerator(
		MatcherOperator<ArbitraryContainerInfoGenerator> arbitraryContainerInfoGenerator
	) {
		fixtureMonkeyOptionsBuilder.insertFirstArbitraryContainerInfoGenerator(arbitraryContainerInfoGenerator);
		return this;
	}

	public FixtureMonkeyBuilder defaultArbitraryContainerInfoGenerator(
		ArbitraryContainerInfoGenerator defaultArbitraryContainerInfoGenerator) {
		fixtureMonkeyOptionsBuilder.defaultArbitraryContainerInfoGenerator(defaultArbitraryContainerInfoGenerator);
		return this;
	}

	public FixtureMonkeyBuilder pushAssignableTypeArbitraryIntrospector(
		Class<?> type,
		ArbitraryIntrospector arbitraryIntrospector
	) {
		fixtureMonkeyOptionsBuilder.insertFirstArbitraryIntrospector(type, arbitraryIntrospector);
		return this;
	}

	public FixtureMonkeyBuilder pushExactTypeArbitraryIntrospector(
		Class<?> type,
		ArbitraryIntrospector arbitraryIntrospector
	) {
		fixtureMonkeyOptionsBuilder.insertFirstArbitraryIntrospector(
			MatcherOperator.exactTypeMatchOperator(type, arbitraryIntrospector)
		);
		return this;
	}

	public FixtureMonkeyBuilder pushArbitraryIntrospector(
		MatcherOperator<ArbitraryIntrospector> arbitraryIntrospector
	) {
		fixtureMonkeyOptionsBuilder.insertFirstArbitraryIntrospector(arbitraryIntrospector);
		return this;
	}

	public FixtureMonkeyBuilder objectIntrospector(ArbitraryIntrospector objectIntrospector) {
		this.fixtureMonkeyOptionsBuilder.objectIntrospector(it -> objectIntrospector);
		return this;
	}

	public FixtureMonkeyBuilder arbitraryValidator(ArbitraryValidator arbitraryValidator) {
		this.fixtureMonkeyOptionsBuilder.defaultArbitraryValidator(arbitraryValidator);
		return this;
	}

	public FixtureMonkeyBuilder pushExceptGenerateType(Matcher matcher) {
		fixtureMonkeyOptionsBuilder.insertFirstArbitraryIntrospector(
			new MatcherOperator<>(
				matcher,
				NullArbitraryIntrospector.INSTANCE
			)
		);
		return this;
	}

	public FixtureMonkeyBuilder addExceptGenerateClass(Class<?> type) {
		return pushExceptGenerateType(new AssignableTypeMatcher(type));
	}

	public FixtureMonkeyBuilder addExceptGenerateClasses(Class<?>... types) {
		for (Class<?> type : types) {
			addExceptGenerateClass(type);
		}
		return this;
	}

	public FixtureMonkeyBuilder addExceptGeneratePackage(String exceptGeneratePackage) {
		return pushExceptGenerateType(
			property -> {
				Package pkg = Types.primitiveToWrapper(Types.normalizeRawType(property.getJvmType().getRawType()))
					.getPackage();
				return pkg != null && pkg.getName().startsWith(exceptGeneratePackage);
			}
		);
	}

	public FixtureMonkeyBuilder addExceptGeneratePackages(String... exceptGeneratePackages) {
		for (String exceptGeneratePackage : exceptGeneratePackages) {
			addExceptGeneratePackage(exceptGeneratePackage);
		}
		return this;
	}

	/**
	 * Registers an ArbitraryBuilder with the DEFAULT priority (Integer.MAX_VALUE).
	 *
	 * @param type                       the type the ArbitraryBuilder is registered for, including its subtypes
	 * @param registeredArbitraryBuilder the function creating the ArbitraryBuilder to be registered
	 * @return the current instance of FixtureMonkeyBuilder for method chaining
	 */
	public FixtureMonkeyBuilder register(
		Class<?> type,
		Function<FixtureMonkey, ? extends ArbitraryBuilder<?>> registeredArbitraryBuilder
	) {
		return this.register(type, registeredArbitraryBuilder, DEFAULT_PRIORITY);
	}

	/**
	 * Registers an ArbitraryBuilder with a specified priority.
	 * <p>
	 * Where registered ArbitraryBuilders direct the same property, the one with the lower priority number wins,
	 * wherever the node it is registered for sits. Among the same priority, the one registered for the outer node
	 * wins, except for a container size, where the one registered for the inner node wins. If multiple
	 * ArbitraryBuilders with the same priority apply to the same node, one of them is picked at random for that node,
	 * so the same seed picks the same one. What the sampled builder itself declares always wins.
	 *
	 * @param type                       the type the ArbitraryBuilder is registered for, including its subtypes
	 * @param registeredArbitraryBuilder the function creating the ArbitraryBuilder to be registered
	 * @param priority                   the priority of the ArbitraryBuilder; higher values indicate lower priority
	 * @return the current instance of FixtureMonkeyBuilder for method chaining
	 */
	public FixtureMonkeyBuilder register(
		Class<?> type,
		Function<FixtureMonkey, ? extends ArbitraryBuilder<?>> registeredArbitraryBuilder,
		int priority
	) {
		return this.register(MatcherOperator.assignableTypeMatchOperator(type, registeredArbitraryBuilder), priority);
	}

	public FixtureMonkeyBuilder registerExactType(
		Class<?> type,
		Function<FixtureMonkey, ? extends ArbitraryBuilder<?>> registeredArbitraryBuilder
	) {
		return this.register(MatcherOperator.exactTypeMatchOperator(type, registeredArbitraryBuilder));
	}

	public FixtureMonkeyBuilder registerAssignableType(
		Class<?> type,
		Function<FixtureMonkey, ? extends ArbitraryBuilder<?>> registeredArbitraryBuilder
	) {
		return this.register(MatcherOperator.assignableTypeMatchOperator(type, registeredArbitraryBuilder));
	}

	public FixtureMonkeyBuilder register(
		MatcherOperator<Function<FixtureMonkey, ? extends ArbitraryBuilder<?>>> registeredArbitraryBuilder
	) {
		return this.register(registeredArbitraryBuilder, DEFAULT_PRIORITY);
	}

	public FixtureMonkeyBuilder register(
		MatcherOperator<Function<FixtureMonkey, ? extends ArbitraryBuilder<?>>> registeredArbitraryBuilder,
		int priority
	) {
		this.registeredArbitraryBuildersWithPriority.add(
			new PriorityMatcherOperator<>(
				registeredArbitraryBuilder.getMatcher(), registeredArbitraryBuilder.getOperator(), priority
			)
		);
		return this;
	}

	/**
	 * Registers an ArbitraryBuilder by name with the DEFAULT priority (Integer.MAX_VALUE) and the default weight.
	 *
	 * @see #registerByName(String, Class, Function, int, int)
	 */
	@API(since = "1.2.6", status = Status.EXPERIMENTAL)
	public FixtureMonkeyBuilder registerByName(
		String registeredName,
		Class<?> type,
		Function<FixtureMonkey, ? extends ArbitraryBuilder<?>> registeredArbitraryBuilder
	) {
		return this.registerByName(registeredName, type, registeredArbitraryBuilder, DEFAULT_PRIORITY);
	}

	/**
	 * Registers an ArbitraryBuilder by name with a specified priority and the default weight.
	 *
	 * @see #registerByName(String, Class, Function, int, int)
	 */
	@API(since = "1.2.6", status = Status.EXPERIMENTAL)
	public FixtureMonkeyBuilder registerByName(
		String registeredName,
		Class<?> type,
		Function<FixtureMonkey, ? extends ArbitraryBuilder<?>> registeredArbitraryBuilder,
		int priority
	) {
		return this.registerByName(
			registeredName,
			type,
			registeredArbitraryBuilder,
			priority,
			NamedMatcher.DEFAULT_WEIGHT
		);
	}

	/**
	 * Registers an ArbitraryBuilder by name with a specified priority and weight.
	 * <p>
	 * ArbitraryBuilders registered by name for the same type are alternatives. A sample applies the ones its builder
	 * selects with {@code ExperimentalArbitraryBuilder#selectName}. When it selects none of them, the ones with the
	 * lowest priority number apply like ArbitraryBuilders registered by {@link #register(Class, Function, int)}: at
	 * each node where ArbitraryBuilders of the same priority apply, one of them is picked for that node, each with a
	 * chance of its weight over the sum of their weights. An ArbitraryBuilder registered without a name weighs
	 * {@link NamedMatcher#DEFAULT_WEIGHT}.
	 *
	 * @param registeredName             the name to select the ArbitraryBuilder with, unique across registrations
	 * @param type                       the type the ArbitraryBuilder is registered for, including its subtypes
	 * @param registeredArbitraryBuilder the function creating the ArbitraryBuilder to be registered
	 * @param priority                   the priority of the ArbitraryBuilder; higher values indicate lower priority
	 * @param weight                     how likely the ArbitraryBuilder is picked at a node among the ones of the
	 *                                   same priority, a positive number; {@link NamedMatcher#DEFAULT_WEIGHT} by
	 *                                   default
	 * @return the current instance of FixtureMonkeyBuilder for method chaining
	 * @throws IllegalArgumentException when the weight is not positive, or from {@link #build()} when the name is
	 *                                  registered more than once
	 */
	@API(since = "1.2.6", status = Status.EXPERIMENTAL)
	public FixtureMonkeyBuilder registerByName(
		String registeredName,
		Class<?> type,
		Function<FixtureMonkey, ? extends ArbitraryBuilder<?>> registeredArbitraryBuilder,
		int priority,
		int weight
	) {
		return this.register(
			new MatcherOperator<>(
				new NamedMatcher(new AssignableTypeMatcher(type), registeredName, weight),
				registeredArbitraryBuilder
			),
			priority
		);
	}

	/**
	 * Registers the ArbitraryBuilders that the public methods of each class return: a method taking a
	 * {@link FixtureMonkey} and returning an {@link ArbitraryBuilder} registers it for the type it builds. The
	 * {@link Order} of a class is the priority of its ArbitraryBuilders.
	 *
	 * @param arbitraryBuilderGroups the classes with a constructor taking no arguments
	 * @return the current instance of FixtureMonkeyBuilder for method chaining
	 */
	public FixtureMonkeyBuilder registerGroup(Class<?>... arbitraryBuilderGroups) {
		for (Class<?> arbitraryBuilderGroup : arbitraryBuilderGroups) {
			Method[] methods = arbitraryBuilderGroup.getMethods();
			for (Method method : methods) {
				int paramCount = method.getParameterCount();
				Class<?> returnType = method.getReturnType();
				if (paramCount != 1 || !ArbitraryBuilder.class.isAssignableFrom(returnType)) {
					continue;
				}
				try {
					Class<?> actualType = Types.getActualType(
						Types.getGenericsTypes(method.getAnnotatedReturnType()).get(0)
					);
					Object noArgsInstance = arbitraryBuilderGroup.getDeclaredConstructor().newInstance();
					Function<FixtureMonkey, ? extends ArbitraryBuilder<?>> registerArbitraryBuilder =
						(fixtureMonkey) -> {
							try {
								Object result = method.invoke(noArgsInstance, fixtureMonkey);
								if (result == null) {
									throw new IllegalStateException(
										"registerGroup method returned null: " + method
									);
								}
								return (ArbitraryBuilder<?>)result;
							} catch (IllegalAccessException | InvocationTargetException ex) {
								ex.printStackTrace();
								throw new RuntimeException(ex);
							}
						};

					this.register(actualType, registerArbitraryBuilder, priorityOf(arbitraryBuilderGroup));
				} catch (Exception ex) {
					// ignored
				}
			}
		}
		return this;
	}

	/**
	 * Registers the ArbitraryBuilders each group generates. The {@link Order} of a group's class is the priority of its
	 * ArbitraryBuilders.
	 *
	 * @param arbitraryBuilderGroups the groups
	 * @return the current instance of FixtureMonkeyBuilder for method chaining
	 */
	public FixtureMonkeyBuilder registerGroup(ArbitraryBuilderGroup... arbitraryBuilderGroups) {
		for (ArbitraryBuilderGroup arbitraryBuilderGroup : arbitraryBuilderGroups) {
			List<ArbitraryBuilderCandidate<?>> candidates = arbitraryBuilderGroup.generateCandidateList()
				.getCandidates();
			int priority = priorityOf(arbitraryBuilderGroup.getClass());

			for (ArbitraryBuilderCandidate<?> candidate : candidates) {
				this.register(
					candidate.getClassType(),
					candidate.getArbitraryBuilderRegisterer(),
					priority
				);
			}
		}
		return this;
	}

	private static int priorityOf(Class<?> arbitraryBuilderGroup) {
		Order order = arbitraryBuilderGroup.getAnnotation(Order.class);
		return order != null ? order.value() : DEFAULT_PRIORITY;
	}

	public FixtureMonkeyBuilder plugin(Plugin plugin) {
		fixtureMonkeyOptionsBuilder.plugin(plugin);
		if (plugin instanceof JvmTypeSystemPlugin) {
			((JvmTypeSystemPlugin)plugin).configure(new JvmTypeSystem() {
				@Override
				public void nodePromoters(List<JvmNodePromoter> nodePromoters) {
					FixtureMonkeyBuilder.this.jvmNodePromoters.addAll(nodePromoters);
				}

				@Override
				public void leafTypeResolvers(List<LeafTypeResolver> leafTypeResolvers) {
					FixtureMonkeyBuilder.this.leafTypeResolvers.addAll(leafTypeResolvers);
				}

				@Override
				public void candidateGeneratorWrapper(UnaryOperator<JvmNodeCandidateGenerator> wrapper) {
					UnaryOperator<JvmNodeCandidateGenerator> registered =
						FixtureMonkeyBuilder.this.candidateGeneratorWrapper;
					FixtureMonkeyBuilder.this.candidateGeneratorWrapper = registered == null
						? wrapper
						: generator -> wrapper.apply(registered.apply(generator));
				}

				@Override
				public void inlinedValueResolver(InlinedValueResolver resolver) {
					InlinedValueResolver registered = FixtureMonkeyBuilder.this.inlinedValueResolver;
					FixtureMonkeyBuilder.this.inlinedValueResolver = registered == null
						? resolver
						: (owner, memberName, extracted) ->
						resolver.resolve(owner, memberName, registered.resolve(owner, memberName, extracted));
				}
			});
		}
		return this;
	}

	public FixtureMonkeyBuilder defaultDecomposedContainerValueFactory(
		DecomposedContainerValueFactory defaultDecomposedContainerValueFactory
	) {
		fixtureMonkeyOptionsBuilder.decomposedContainerValueFactory(defaultDecomposedContainerValueFactory);
		return this;
	}

	public FixtureMonkeyBuilder addDecomposedContainerValueFactory(
		Class<?> type,
		DecomposedContainerValueFactory additionalDecomposedContainerValueFactory
	) {
		fixtureMonkeyOptionsBuilder.addDecomposedContainerValueFactory(type, additionalDecomposedContainerValueFactory);
		return this;
	}

	public FixtureMonkeyBuilder pushContainerIntrospector(ArbitraryIntrospector containerIntrospector) {
		this.fixtureMonkeyOptionsBuilder.containerIntrospector(it ->
			new MatchArbitraryIntrospector(
				Arrays.asList(
					containerIntrospector,
					it
				)
			)
		);
		return this;
	}

	public FixtureMonkeyBuilder addContainerType(
		Class<?> type,
		ContainerPropertyGenerator containerObjectPropertyGenerator,
		ArbitraryIntrospector containerArbitraryIntrospector,
		DecomposedContainerValueFactory decomposedContainerValueFactory
	) {
		this.pushAssignableTypeContainerPropertyGenerator(type, containerObjectPropertyGenerator);
		this.pushContainerIntrospector(containerArbitraryIntrospector);
		this.fixtureMonkeyOptionsBuilder.addDecomposedContainerValueFactory(type, decomposedContainerValueFactory);
		return this;
	}

	public FixtureMonkeyBuilder defaultPropertyGenerator(PropertyGenerator propertyGenerator) {
		this.fixtureMonkeyOptionsBuilder.defaultPropertyGenerator(propertyGenerator);
		return this;
	}

	public FixtureMonkeyBuilder defaultNotNull(boolean defaultNotNull) {
		this.fixtureMonkeyOptionsBuilder.defaultNotNull(defaultNotNull);
		return this;
	}

	public FixtureMonkeyBuilder nullableContainer(boolean nullableContainer) {
		this.fixtureMonkeyOptionsBuilder.nullableContainer(nullableContainer);
		return this;
	}

	public FixtureMonkeyBuilder nullableElement(boolean nullableElement) {
		this.fixtureMonkeyOptionsBuilder.nullableElement(nullableElement);
		return this;
	}

	public FixtureMonkeyBuilder enableLoggingFail(boolean enableLoggingFail) {
		this.fixtureMonkeyOptionsBuilder.enableLoggingFail(enableLoggingFail);
		return this;
	}

	public FixtureMonkeyBuilder useExpressionStrictMode() {
		this.expressionStrictMode = true;
		return this;
	}

	public FixtureMonkeyBuilder defaultArbitraryGenerator(
		UnaryOperator<ArbitraryGenerator> arbitraryGeneratorUnaryOperator
	) {
		this.fixtureMonkeyOptionsBuilder.defaultArbitraryGenerator(arbitraryGeneratorUnaryOperator);
		return this;
	}

	public FixtureMonkeyBuilder generateMaxTries(int generateMaxTries) {
		fixtureMonkeyOptionsBuilder.generateMaxTries(generateMaxTries);
		return this;
	}

	public FixtureMonkeyBuilder generateUniqueMaxTries(int generateUniqueMaxTries) {
		fixtureMonkeyOptionsBuilder.generateUniqueMaxTries(generateUniqueMaxTries);
		return this;
	}

	public FixtureMonkeyBuilder javaConstraintGenerator(JavaConstraintGenerator javaConstraintGenerator) {
		fixtureMonkeyOptionsBuilder.javaConstraintGenerator(javaConstraintGenerator);
		return this;
	}

	public FixtureMonkeyBuilder pushJavaConstraintGeneratorCustomizer(
		UnaryOperator<JavaConstraintGenerator> javaConstraintGeneratorCustomizer
	) {
		fixtureMonkeyOptionsBuilder.insertFirstJavaConstraintGeneratorCustomizer(javaConstraintGeneratorCustomizer);
		return this;
	}

	public FixtureMonkeyBuilder pushCustomizeValidOnly(TreeMatcher matcher, boolean validOnly) {
		fixtureMonkeyOptionsBuilder.insertFirstBuilderContextInitializer(
			new TreeMatcherOperator<>(
				matcher,
				BuilderContextInitializer.validOnly(validOnly)
			)
		);
		return this;
	}

	public FixtureMonkeyBuilder useExperimental(
		UnaryOperator<ExperimentalFixtureMonkeyOptions> experimentalOptionsConfigurator
	) {
		ExperimentalFixtureMonkeyOptions options = experimentalOptionsConfigurator.apply(
			new ExperimentalFixtureMonkeyOptions()
		);

		if (options.isFileSeedEnabled()) {
			this.experimentalFileSeedEnabled = true;
			this.seed = new SeedFileLoader().loadSeedFromFile();
		}
		return this;
	}

	/**
	 * sets the seed for generating random numbers.
	 * <p>
	 * The {@code FixtureMonkey} generates from this seed on whichever thread it is used, regardless of the other
	 * {@code FixtureMonkey}s built.
	 * If you use the {@code fixture-monkey-junit-jupiter} module, the seed of the {@code Seed} annotation takes
	 * priority, and this seed is nested in it so that {@code FixtureMonkey}s given different seeds still differ.
	 *
	 * @param seed seed value for generating random numbers.
	 * @return FixtureMonkeyBuilder
	 */
	public FixtureMonkeyBuilder seed(long seed) {
		this.experimentalFileSeedEnabled = false;
		this.seed = seed;
		return this;
	}

	/**
	 * Sets a tracer that captures adapter resolution events for debugging.
	 * Replace by passing {@link AssemblyTracer#noOp()} (the default) when not debugging.
	 *
	 * @param tracer tracer to use
	 * @return this builder
	 */
	public FixtureMonkeyBuilder tracer(AssemblyTracer tracer) {
		this.tracer = tracer;
		return this;
	}

	public FixtureMonkey build() {
		if (defaultPropertyNameResolver != null) {
			fixtureMonkeyOptionsBuilder.defaultPropertyNameResolver(defaultPropertyNameResolver);
		}

		for (MatcherOperator<PropertyNameResolver> propertyNameResolver : propertyNameResolvers) {
			fixtureMonkeyOptionsBuilder.insertFirstPropertyNameResolver(propertyNameResolver);
		}

		FixtureMonkeyOptions fixtureMonkeyOptions = fixtureMonkeyOptionsBuilder.build();
		MonkeyDirectiveFactory monkeyManipulatorFactory = new MonkeyDirectiveFactory(
			new AtomicInteger(),
			fixtureMonkeyOptions.getDecomposedContainerValueFactory(),
			fixtureMonkeyOptions.getContainerPropertyGenerators(),
			expressionStrictMode
		);

		Long givenSeed = seed;
		SeedClaim.applyBuilderSeed(givenSeed != null ? givenSeed : System.nanoTime());

		AssemblyTracer resolvedTracer = this.tracer != null ? this.tracer : AssemblyTracer.noOp();

		AssemblyPlanner resolvedPlanner = new AssemblyPlanner(
			jvmNodePromoters,
			leafTypeResolvers,
			candidateGeneratorWrapper,
			this.inlinedValueResolver != null ? this.inlinedValueResolver : InlinedValueResolver.noOp(),
			givenSeed != null ? MonkeySeedScopeSource.of(givenSeed) : MonkeySeedScopeSource.ofThread()
		);

		return new FixtureMonkey(
			fixtureMonkeyOptions,
			manipulatorOptimizer,
			registeredArbitraryBuildersWithPriority,
			monkeyManipulatorFactory,
			resolvedPlanner,
			resolvedTracer
		);
	}

}
