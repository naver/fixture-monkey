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

package com.navercorp.fixturemonkey.builder;

import static com.navercorp.fixturemonkey.Constants.DEFAULT_ELEMENT_MAX_SIZE;
import static com.navercorp.fixturemonkey.Constants.HEAD_NAME;
import static com.navercorp.fixturemonkey.Constants.MAX_MANIPULATION_COUNT;
import static com.navercorp.fixturemonkey.customizer.Values.NOT_NULL;
import static java.util.stream.Collectors.toList;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;
import org.jspecify.annotations.Nullable;

import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators.F3;
import net.jqwik.api.Combinators.F4;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import com.navercorp.fixturemonkey.ArbitraryBuilder;
import com.navercorp.fixturemonkey.api.ObjectBuilder;
import com.navercorp.fixturemonkey.api.arbitrary.CombinableArbitrary;
import com.navercorp.fixturemonkey.api.context.MonkeyContext;
import com.navercorp.fixturemonkey.api.expression.ExpressionGenerator;
import com.navercorp.fixturemonkey.api.expression.TypedPropertySelector;
import com.navercorp.fixturemonkey.api.instantiator.Instantiator;
import com.navercorp.fixturemonkey.api.instantiator.InstantiatorProcessResult;
import com.navercorp.fixturemonkey.api.instantiator.InstantiatorProcessor;
import com.navercorp.fixturemonkey.api.lazy.LazyArbitrary;
import com.navercorp.fixturemonkey.api.property.Property;
import com.navercorp.fixturemonkey.api.property.PropertyNameResolver;
import com.navercorp.fixturemonkey.api.property.PropertySelector;
import com.navercorp.fixturemonkey.api.property.RootProperty;
import com.navercorp.fixturemonkey.api.property.TreeRootProperty;
import com.navercorp.fixturemonkey.api.type.LazyAnnotatedType;
import com.navercorp.fixturemonkey.api.type.TypeReference;
import com.navercorp.fixturemonkey.api.type.Types;
import com.navercorp.fixturemonkey.customizer.InnerSpec;
import com.navercorp.fixturemonkey.customizer.JustDirective;
import com.navercorp.fixturemonkey.customizer.LazyDirective;
import com.navercorp.fixturemonkey.customizer.MonkeyDirectiveFactory;
import com.navercorp.fixturemonkey.customizer.NullityDirective;
import com.navercorp.fixturemonkey.customizer.PathDirective;
import com.navercorp.fixturemonkey.customizer.SetDirective;
import com.navercorp.fixturemonkey.customizer.SizeDirective;
import com.navercorp.fixturemonkey.experimental.ExperimentalArbitraryBuilder;
import com.navercorp.fixturemonkey.resolver.ArbitraryResolver;
import com.navercorp.objectfarm.api.expression.PathExpression;
import com.navercorp.objectfarm.api.type.JvmType;

@SuppressFBWarnings("NM_SAME_SIMPLE_NAME_AS_SUPERCLASS")
@API(since = "0.4.0", status = Status.MAINTAINED)
public final class DefaultArbitraryBuilder<T> implements ArbitraryBuilder<T>, ExperimentalArbitraryBuilder<T>,
	ObjectBuilder<T>, ArbitraryBuilderContextProvider {
	private final TreeRootProperty rootProperty;
	private final ArbitraryResolver resolver;
	private final MonkeyDirectiveFactory directiveFactory;
	/**
	 * It is actual active context for the builder.
	 * It has the actual applied manipulators.
	 */
	private final ArbitraryBuilderContext activeContext;
	private final MonkeyContext monkeyContext;
	private final InstantiatorProcessor instantiatorProcessor;

	public DefaultArbitraryBuilder(
		TreeRootProperty rootProperty,
		ArbitraryResolver resolver,
		MonkeyDirectiveFactory directiveFactory,
		ArbitraryBuilderContext context,
		MonkeyContext monkeyContext,
		InstantiatorProcessor instantiatorProcessor
	) {
		this.rootProperty = rootProperty;
		this.resolver = resolver;
		this.activeContext = context;
		this.directiveFactory = directiveFactory;
		this.monkeyContext = monkeyContext;
		this.instantiatorProcessor = instantiatorProcessor;
	}

	@Override
	public ArbitraryBuilder<T> validOnly(boolean validOnly) {
		this.activeContext.setCustomizedValidOnly(validOnly);
		return this;
	}

	@Override
	public ArbitraryBuilder<T> set(
		String expression,
		@Nullable Object value,
		int limit
	) {
		return this.set(toExpressionGenerator(expression), value, limit);
	}

	@Override
	public ArbitraryBuilder<T> set(
		String expression,
		@Nullable Object value
	) {
		return this.set(expression, value, MAX_MANIPULATION_COUNT);
	}

	@Override
	public ArbitraryBuilder<T> set(@Nullable Object value) {
		return this.set(HEAD_NAME, value);
	}

	@Override
	public ArbitraryBuilder<T> set(PropertySelector propertySelector, @Nullable Object value, int limit) {
		PathExpression pathExpression = toPathExpression(propertySelector);
		if (value instanceof InnerSpec) {
			this.setInner((InnerSpec)value);
		} else {
			PathDirective directive =
				directiveFactory.newDirective(pathExpression, value, limit);
			this.activeContext.addDirective(directive);
		}
		return this;
	}

	@Override
	public ArbitraryBuilder<T> set(PropertySelector propertySelector, @Nullable Object value) {
		return this.set(propertySelector, value, MAX_MANIPULATION_COUNT);
	}

	@Override
	public ArbitraryBuilder<T> setLazy(String expression, @Nullable Supplier<?> supplier, int limit) {
		return this.setLazy(toExpressionGenerator(expression), supplier, limit);
	}

	@Override
	public ArbitraryBuilder<T> setLazy(String expression, @Nullable Supplier<?> supplier) {
		return this.setLazy(expression, supplier, MAX_MANIPULATION_COUNT);
	}

	@Override
	public ArbitraryBuilder<T> setLazy(PropertySelector propertySelector, @Nullable Supplier<?> supplier, int limit) {
		PathExpression pathExpression = toPathExpression(propertySelector);
		PathDirective directive =
			directiveFactory.newDirective(pathExpression, supplier, limit);
		this.activeContext.addDirective(directive);
		return this;
	}

	@Override
	public ArbitraryBuilder<T> setLazy(PropertySelector propertySelector, @Nullable Supplier<?> supplier) {
		return this.setLazy(propertySelector, supplier, MAX_MANIPULATION_COUNT);
	}

	@Override
	public ArbitraryBuilder<T> setInner(InnerSpec innerSpec) {
		this.activeContext.addDirectives(innerSpec.getDirectives(directiveFactory));
		return this;
	}

	@Override
	public ArbitraryBuilder<T> minSize(String expression, int minSize) {
		return this.size(expression, minSize, minSize + DEFAULT_ELEMENT_MAX_SIZE);
	}

	@Override
	public ArbitraryBuilder<T> minSize(PropertySelector propertySelector, int minSize) {
		return this.size(propertySelector, minSize, minSize + DEFAULT_ELEMENT_MAX_SIZE
		);
	}

	@Override
	public ArbitraryBuilder<T> maxSize(String expression, int maxSize) {
		return this.size(expression, Math.max(0, maxSize - DEFAULT_ELEMENT_MAX_SIZE), maxSize);
	}

	@Override
	public ArbitraryBuilder<T> maxSize(PropertySelector propertySelector, int maxSize) {
		return this.size(propertySelector, Math.max(0, maxSize - DEFAULT_ELEMENT_MAX_SIZE), maxSize);
	}

	@Override
	public ArbitraryBuilder<T> size(String expression, int size) {
		return this.size(expression, size, size);
	}

	@Override
	public ArbitraryBuilder<T> size(PropertySelector propertySelector, int size) {
		return this.size(propertySelector, size, size);
	}

	@Override
	public ArbitraryBuilder<T> size(String expression, int minSize, int maxSize) {
		return this.size(toExpressionGenerator(expression), minSize, maxSize);
	}

	@Override
	public ArbitraryBuilder<T> size(PropertySelector propertySelector, int minSize, int maxSize) {
		if (minSize > maxSize) {
			throw new IllegalArgumentException("should be min <= max, min : " + minSize + " max : " + maxSize);
		}

		PathExpression sizePath = toPathExpression(propertySelector);
		validateStrictModeSizePath(sizePath);
		SizeDirective sizeDirective = directiveFactory.newSizeDirective(sizePath, minSize, maxSize);
		this.activeContext.addDirective(sizeDirective);

		return this;
	}

	private void validateStrictModeSizePath(PathExpression path) {
		if (!directiveFactory.isExpressionStrictMode()) {
			return;
		}
		if (!StrictModeSizeValidator.validate(rootProperty.getJvmType(), path)) {
			throw new IllegalArgumentException(
				"No matching results for given container expression. Invalid path: " + path.toExpression()
			);
		}
	}

	@Override
	public ExperimentalArbitraryBuilder<T> selectName(String... names) {
		if (declaresWholeValue()) {
			throw new IllegalStateException(
				"selectName has no effect once a value is set to the whole object, "
					+ "such as by set(\"$\", value), a sampled fixed() or thenApply()"
			);
		}
		for (String name : names) {
			Objects.requireNonNull(name, "name must not be null");
		}
		this.activeContext.selectNames(Arrays.asList(names));
		return this;
	}

	private boolean declaresWholeValue() {
		boolean wholeValue = false;
		boolean wholeNull = false;
		for (PathDirective directive : activeContext.getDirectives()) {
			boolean toNull = directive instanceof NullityDirective && ((NullityDirective)directive).toNull();
			boolean value = directive instanceof SetDirective
				|| directive instanceof LazyDirective
				|| directive instanceof JustDirective;
			if (!directive.path().isRoot()) {
				wholeNull &= !value && !toNull;
			} else if (value) {
				wholeValue = true;
				wholeNull = false;
			} else if (directive instanceof NullityDirective) {
				wholeNull = toNull;
			}
		}
		return wholeValue || wholeNull;
	}

	@Override
	public ArbitraryBuilder<T> fixed() {
		this.activeContext.fixContainerSizes();

		this.activeContext.markFixed();
		return this;
	}

	@Override
	public ArbitraryBuilder<T> thenApply(BiConsumer<T, ArbitraryBuilder<T>> biConsumer) {
		this.activeContext.fixContainerSizes();

		ArbitraryBuilder<T> appliedBuilder = this.copy();

		LazyArbitrary<T> lazyArbitrary = LazyArbitrary.lazy(
			() -> {
				ArbitraryBuilder<T> lazyBuilder = appliedBuilder.copy();
				T sampled = lazyBuilder.fixed().sample();
				biConsumer.accept(sampled, lazyBuilder);
				return lazyBuilder.sample();
			}
		);

		PathExpression rootPathExpression = PathExpression.root();
		PathDirective directive =
			directiveFactory.newDirective(rootPathExpression, lazyArbitrary);
		this.activeContext.addDirective(directive);
		return this;
	}

	@Override
	public ArbitraryBuilder<T> acceptIf(
		Predicate<T> predicate,
		Consumer<ArbitraryBuilder<T>> consumer
	) {
		return thenApply((it, builder) -> {
			if (predicate.test(it)) {
				consumer.accept(builder);
			}
		});
	}

	@Override
	public ArbitraryBuilder<T> setNull(String expression) {
		return this.setNull(toExpressionGenerator(expression));
	}

	@Override
	public ArbitraryBuilder<T> setNull(PropertySelector propertySelector) {
		PathExpression pathExpression = toPathExpression(propertySelector);
		PathDirective directive =
			directiveFactory.newDirective(pathExpression, null);
		this.activeContext.addDirective(directive);
		return this;
	}

	@Override
	public ArbitraryBuilder<T> setNotNull(String expression) {
		return this.setNotNull(toExpressionGenerator(expression));
	}

	@Override
	public ArbitraryBuilder<T> setNotNull(PropertySelector propertySelector) {
		PathExpression pathExpression = toPathExpression(propertySelector);

		PathDirective directive =
			directiveFactory.newDirective(pathExpression, NOT_NULL);

		this.activeContext.addDirective(directive);
		return this;
	}

	@SuppressWarnings("unchecked")
	@Override
	public ArbitraryBuilder<T> setPostCondition(Predicate<T> predicate) {
		return this.setPostCondition(
			HEAD_NAME,
			(Class<T>)Types.normalizeRawType(rootProperty.getJvmType().getRawType()),
			predicate
		);
	}

	@Override
	public <U> ArbitraryBuilder<T> setPostCondition(
		String expression,
		Class<U> type,
		Predicate<U> predicate
	) {
		return this.setPostCondition(expression, type, predicate, MAX_MANIPULATION_COUNT);
	}

	@Override
	public <U> ArbitraryBuilder<T> setPostCondition(
		String expression,
		Class<U> type,
		Predicate<U> predicate,
		int limit
	) {
		return this.setPostCondition(toExpressionGenerator(expression), type, predicate, limit);
	}

	@Override
	public <U> ArbitraryBuilder<T> setPostCondition(
		PropertySelector propertySelector,
		Class<U> type,
		Predicate<U> predicate,
		int limit
	) {
		PathExpression pathExpression = toPathExpression(propertySelector);
		PathDirective directive =
			directiveFactory.newDirective(pathExpression, type, predicate, limit);
		this.activeContext.addDirective(directive);
		return this;
	}

	@Override
	public <U> ArbitraryBuilder<T> setPostCondition(
		PropertySelector propertySelector,
		Class<U> type,
		Predicate<U> predicate
	) {
		return this.setPostCondition(propertySelector, type, predicate, MAX_MANIPULATION_COUNT);
	}

	@Override
	public <U> ArbitraryBuilder<U> map(Function<T, U> mapper) {
		ArbitraryBuilder<T> source = snapshotOf(this);
		return deriveLazily(() -> mapper.apply(source.sample()));
	}

	@Override
	public <U, R> ArbitraryBuilder<R> zipWith(ArbitraryBuilder<U> other, BiFunction<T, U, R> combinator) {
		ArbitraryBuilder<T> source = snapshotOf(this);
		ArbitraryBuilder<U> otherSource = snapshotOf(other);
		return deriveLazily(() -> combinator.apply(source.sample(), otherSource.sample()));
	}

	@Override
	public <U, V, R> ArbitraryBuilder<R> zipWith(
		ArbitraryBuilder<U> other,
		ArbitraryBuilder<V> another,
		F3<T, U, V, R> combinator
	) {
		ArbitraryBuilder<T> source = snapshotOf(this);
		ArbitraryBuilder<U> otherSource = snapshotOf(other);
		ArbitraryBuilder<V> anotherSource = snapshotOf(another);
		return deriveLazily(
			() -> combinator.apply(source.sample(), otherSource.sample(), anotherSource.sample())
		);
	}

	@Override
	public <U, V, W, R> ArbitraryBuilder<R> zipWith(
		ArbitraryBuilder<U> other,
		ArbitraryBuilder<V> another,
		ArbitraryBuilder<W> theOther,
		F4<T, U, V, W, R> combinator
	) {
		ArbitraryBuilder<T> source = snapshotOf(this);
		ArbitraryBuilder<U> otherSource = snapshotOf(other);
		ArbitraryBuilder<V> anotherSource = snapshotOf(another);
		ArbitraryBuilder<W> theOtherSource = snapshotOf(theOther);
		return deriveLazily(
			() -> combinator.apply(
				source.sample(),
				otherSource.sample(),
				anotherSource.sample(),
				theOtherSource.sample()
			)
		);
	}

	@Override
	public <R> ArbitraryBuilder<R> zipWith(
		List<ArbitraryBuilder<?>> others,
		Function<List<?>, R> combinator
	) {
		List<ArbitraryBuilder<?>> sources = new ArrayList<>();
		sources.add(snapshotOf(this));
		for (ArbitraryBuilder<?> other : others) {
			sources.add(snapshotOf(other));
		}
		return deriveLazily(
			() -> {
				List<@Nullable Object> combinedList = new ArrayList<>();
				for (ArbitraryBuilder<?> source : sources) {
					combinedList.add(source.sample());
				}
				return combinator.apply(combinedList);
			}
		);
	}

	@Override
	public ArbitraryBuilder<T> instantiate(Instantiator instantiator) {
		return instantiate(
			new TypeReference<T>() {
				@Override
				public Type getType() {
					return Types.normalizeRawType(rootProperty.getJvmType().getRawType());
				}

				@Override
				public AnnotatedType getAnnotatedType() {
					return Types.toAnnotatedType(rootProperty.getJvmType());
				}
			},
			instantiator
		);
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	@Override
	public ArbitraryBuilder<T> instantiate(Class<?> type, Instantiator instantiator) {
		return instantiate(
			new TypeReference(type) {
			},
			instantiator
		);
	}

	@Override
	public ArbitraryBuilder<T> instantiate(
		TypeReference<?> typeReference,
		Instantiator instantiator
	) {
		InstantiatorProcessResult result = instantiatorProcessor.process(typeReference, instantiator);

		Class<?> type = Types.getActualType(typeReference.getType());
		activeContext.putInstantiator(type, result);
		return this;
	}

	@Override
	public <U> ArbitraryBuilder<T> customizeProperty(
		TypedPropertySelector<U> propertySelector,
		Function<CombinableArbitrary<? extends U>, CombinableArbitrary<? extends U>> combinableArbitraryCustomizer
	) {
		PathExpression pathExpression = toPathExpression(propertySelector);
		activeContext.addDirective(
			directiveFactory.newDirective(pathExpression, combinableArbitraryCustomizer)
		);
		return this;
	}

	@SuppressWarnings("unchecked")
	@Override
	public Arbitrary<T> build() {
		ArbitraryBuilderContext buildContext = activeContext.copy();

		return Arbitraries.ofSuppliers(() -> (T)resolveArbitrary(buildContext).combined());
	}

	@SuppressWarnings("unchecked")
	@Override
	public T sample() {
		return (T)resolveArbitrary(activeContext).combined();
	}

	@Override
	public Stream<T> sampleStream() {
		return this.build().sampleStream();
	}

	@Override
	public List<T> sampleList(int size) {
		return this.sampleStream().limit(size).collect(toList());
	}

	@Override
	public ArbitraryBuilder<T> copy() {
		return new DefaultArbitraryBuilder<>(
			rootProperty,
			resolver,
			directiveFactory,
			activeContext.copy(),
			monkeyContext,
			instantiatorProcessor
		);
	}

	@Override
	public ArbitraryBuilderContext getActiveContext() {
		return this.activeContext;
	}

	private CombinableArbitrary<?> resolveArbitrary(ArbitraryBuilderContext activeContext) {
		resolver.requireRegisteredNames(activeContext.getSelectedNames());
		if (activeContext.isFixed()) {
			if (activeContext.getFixedCombinableArbitrary() == null || activeContext.fixedExpired()) {
				Object fixed = resolver.resolve(rootProperty, activeContext).combined();

				PathExpression rootPathExpression = PathExpression.root();
				activeContext.addDirective(directiveFactory.newDirective(rootPathExpression, fixed));
				activeContext.renewFixed(CombinableArbitrary.from(fixed));
			}
			CombinableArbitrary<?> fixedArbitrary = activeContext.getFixedCombinableArbitrary();
			if (fixedArbitrary == null) {
				throw new IllegalStateException("Fixed arbitrary should not be null after renewal");
			}
			return fixedArbitrary;
		}

		return resolver.resolve(rootProperty, activeContext);
	}

	private static <S> ArbitraryBuilder<S> snapshotOf(ArbitraryBuilder<S> builder) {
		if (builder instanceof ArbitraryBuilderContextProvider
			&& ((ArbitraryBuilderContextProvider)builder).getActiveContext().isFixed()) {
			builder.sample();
		}
		return builder.copy();
	}

	private <R> DefaultArbitraryBuilder<R> deriveLazily(Supplier<R> derivation) {
		ArbitraryBuilderContext context =
			ArbitraryBuilderContext.newBuilderContext(monkeyContext, activeContext.nextDerivedScope());
		LazyArbitrary<R> lazyArbitrary = LazyArbitrary.lazy(derivation);

		PathExpression rootPathExpression = PathExpression.root();
		PathDirective directive =
			directiveFactory.newDirective(rootPathExpression, lazyArbitrary);
		context.addDirective(directive);

		return new DefaultArbitraryBuilder<>(
			new RootProperty(new LazyTypeProperty(
				() -> Types.toJvmType(new LazyAnnotatedType<>(lazyArbitrary::getValue), Collections.emptyList())
			)),
			resolver,
			directiveFactory,
			context,
			monkeyContext,
			instantiatorProcessor
		);
	}

	private static ExpressionGenerator toExpressionGenerator(String expression) {
		return propertyNameResolver -> expression;
	}

	private PathExpression toPathExpression(PropertySelector propertySelector) {
		if (propertySelector instanceof ExpressionGenerator) {
			String stringExpression = ((ExpressionGenerator)propertySelector).generate(property -> {
				PropertyNameResolver propertyNameResolver = monkeyContext.getFixtureMonkeyOptions()
					.getPropertyNameResolver(property);
				return propertyNameResolver.resolve(property);
			});

			return PathExpression.of(stringExpression);
		}

		throw new UnsupportedOperationException(
			"Given propertySelector is not supported. type of propertySelector: " + propertySelector.getClass()
		);
	}

	private static final class LazyTypeProperty implements Property {
		private final Supplier<JvmType> typeSupplier;
		private @Nullable JvmType type;

		private LazyTypeProperty(Supplier<JvmType> typeSupplier) {
			this.typeSupplier = typeSupplier;
		}

		@Override
		public JvmType getJvmType() {
			JvmType resolved = type;
			if (resolved == null) {
				resolved = typeSupplier.get();
				type = resolved;
			}
			return resolved;
		}

		@Override
		public @Nullable String getName() {
			return null;
		}

		@Override
		public List<Annotation> getAnnotations() {
			return getJvmType().getAnnotations();
		}
	}
}
