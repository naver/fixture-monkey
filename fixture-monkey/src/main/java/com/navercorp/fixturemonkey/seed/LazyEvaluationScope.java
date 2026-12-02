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

package com.navercorp.fixturemonkey.seed;

import java.util.function.Supplier;

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;
import org.jspecify.annotations.Nullable;

import com.navercorp.objectfarm.api.node.SeedScope;

/**
 * The evaluation of a lazy value, such as a {@code setLazy} supplier or the value {@code thenApply} applies: what it
 * draws comes from the lazy value's seed scope, and the builders it creates take their scopes from a
 * {@link LazySeedScopeSource} of that scope instead of from the builders created outside it.
 */
@API(since = "1.2.6", status = Status.INTERNAL)
public final class LazyEvaluationScope {
	private static final ThreadLocal<@Nullable LazySeedScopeSource> CURRENT = new ThreadLocal<>();

	private LazyEvaluationScope() {
	}

	/**
	 * Runs {@code action} as the evaluation of a lazy value: the values it draws come from {@code lazyScope}, as
	 * {@link SeedScope#runIn} does, and every builder it creates takes a scope nested in {@code lazyScope}.
	 *
	 * @param lazyScope the seed scope of the lazy value's evaluation
	 * @param action    the evaluation, drawing values and creating builders
	 * @param <T>       the result type
	 * @return the action's result
	 */
	public static <T> T runIn(SeedScope lazyScope, Supplier<T> action) {
		LazySeedScopeSource outer = CURRENT.get();
		CURRENT.set(new LazySeedScopeSource(lazyScope));
		try {
			return SeedScope.runIn(lazyScope, action);
		} finally {
			if (outer != null) {
				CURRENT.set(outer);
			} else {
				CURRENT.remove();
			}
		}
	}

	/**
	 * Returns the source of the builder scopes of the lazy value being evaluated on this thread by {@link #runIn}.
	 *
	 * @return the current source, or null when no lazy value is being evaluated on this thread
	 */
	public static @Nullable LazySeedScopeSource currentSource() {
		return CURRENT.get();
	}
}
