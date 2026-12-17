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

package com.navercorp.fixturemonkey.tree;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;
import org.jspecify.annotations.Nullable;

import com.navercorp.fixturemonkey.api.generator.ArbitraryContainerInfo;
import com.navercorp.fixturemonkey.api.generator.ArbitraryContainerInfoGenerator;
import com.navercorp.fixturemonkey.api.generator.ContainerPropertyGeneratorContext;
import com.navercorp.fixturemonkey.api.option.FixtureMonkeyOptions;
import com.navercorp.fixturemonkey.api.property.Property;
import com.navercorp.fixturemonkey.property.JvmNodePropertyFactory;
import com.navercorp.fixturemonkey.seed.SeedPurpose;
import com.navercorp.objectfarm.api.node.ContainerSizeResolver;
import com.navercorp.objectfarm.api.node.SeedScope;
import com.navercorp.objectfarm.api.type.JvmType;

/**
 * Creates the {@link ContainerSizeResolver}s trees are sized with: from the options, for {@code fixed()} mode, and
 * for a declared size, drawing sizes from the seed. A {@code Set} of an enum or a {@code Map} keyed by an enum is
 * never sized beyond the constants of the enum.
 */
@API(since = "1.2.4", status = Status.EXPERIMENTAL)
public final class ContainerSizeResolverFactory {
	private static final ArbitraryContainerInfo DEFAULT_BOUNDS = new ArbitraryContainerInfo(0, 3);

	/**
	 * Creates a ContainerSizeResolver that sizes containers within the bounds of a declared size.
	 *
	 * @param containerInfo the declared size bounds
	 * @return a resolver drawing sizes within the bounds from the scope of the container's node
	 */
	public ContainerSizeResolver createContainerSizeResolver(ArbitraryContainerInfo containerInfo) {
		return new SeededContainerSizeResolver(containerInfo, null);
	}

	/**
	 * Creates a ContainerSizeResolver based on the given options.
	 *
	 * <p>Sizes are drawn from the scope of the container's node, so the same container in the same sample gets the
	 * same size however the tree was built.
	 */
	public ContainerSizeResolver createContainerSizeResolver(@Nullable FixtureMonkeyOptions options) {
		return new SeededContainerSizeResolver(DEFAULT_BOUNDS, options);
	}

	/**
	 * Creates a deterministic ContainerSizeResolver for fixed() mode: every container of a type gets the same size
	 * wherever it sits, drawn from the given scope instead of the scope a container is resolved with. Respects
	 * annotation-based size constraints (e.g., @Size) when options are available.
	 *
	 * @param options    the options the size constraints are read from, if any
	 * @param fixedScope the scope every container size is drawn from
	 * @return a resolver giving every container of a type the same size
	 */
	public ContainerSizeResolver createFixedContainerSizeResolver(
		@Nullable FixtureMonkeyOptions options,
		SeedScope fixedScope
	) {
		ContainerSizeResolver drawn = new SeededContainerSizeResolver(DEFAULT_BOUNDS, options);
		return (containerType, scope) -> drawn.resolveContainerSize(containerType, fixedScope);
	}

	private static final class SeededContainerSizeResolver implements ContainerSizeResolver {
		private final ArbitraryContainerInfo bounds;
		private final @Nullable FixtureMonkeyOptions options;

		private SeededContainerSizeResolver(ArbitraryContainerInfo bounds, @Nullable FixtureMonkeyOptions options) {
			this.bounds = bounds;
			this.options = options;
		}

		@Override
		public int resolveContainerSize(JvmType containerType, SeedScope scope) {
			ArbitraryContainerInfo sizeBounds = boundsOf(containerType);
			int minSize = sizeBounds.getElementMinSize();
			int maxSize = sizeBounds.getElementMaxSize();
			if (minSize == maxSize) {
				return minSize;
			}
			Random random = SeedPurpose.SIZE.scopeIn(scope).randomFor(stableTypeHash(containerType));
			return minSize + random.nextInt(maxSize - minSize + 1);
		}

		private ArbitraryContainerInfo boundsOf(JvmType containerType) {
			ArbitraryContainerInfo uncapped = options != null ? boundsFromOptions(options, containerType) : bounds;
			return capToEnumConstants(uncapped, containerType);
		}

		private static ArbitraryContainerInfo boundsFromOptions(FixtureMonkeyOptions options, JvmType containerType) {
			Property property = JvmNodePropertyFactory.fromType(containerType);
			ArbitraryContainerInfoGenerator generator = options.getArbitraryContainerInfoGenerator(property);
			return new ContainerPropertyGeneratorContext(property, null, generator).getContainerInfo();
		}

		private static ArbitraryContainerInfo capToEnumConstants(
			ArbitraryContainerInfo bounds,
			JvmType containerType
		) {
			Integer enumConstants = countEnumConstantsKeyedBy(containerType);
			if (enumConstants == null || bounds.getElementMaxSize() <= enumConstants) {
				return bounds;
			}
			return new ArbitraryContainerInfo(Math.min(bounds.getElementMinSize(), enumConstants), enumConstants);
		}

		// Only a Set and a Map are capped: the elements of a Set and the keys of a Map are distinct, so an enum
		// cannot fill them beyond its constants. A List, or the values of a Map, may repeat a constant.
		// The first type variable is the element type of a Set and the key type of a Map.
		private static @Nullable Integer countEnumConstantsKeyedBy(JvmType containerType) {
			Class<?> rawType = containerType.getRawType();
			if (!Map.class.isAssignableFrom(rawType) && !Set.class.isAssignableFrom(rawType)) {
				return null;
			}
			List<? extends JvmType> typeVariables = containerType.getTypeVariables();
			if (typeVariables == null || typeVariables.isEmpty()) {
				return null;
			}
			Class<?> keyType = typeVariables.get(0).getRawType();
			Object[] constants = keyType.getEnumConstants();
			if (!keyType.isEnum() || constants == null) {
				return null;
			}
			return constants.length;
		}

		private static int stableTypeHash(JvmType containerType) {
			return containerType.getRawType().getName().hashCode();
		}
	}
}
