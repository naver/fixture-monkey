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

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;
import org.jspecify.annotations.Nullable;

import com.navercorp.fixturemonkey.seed.SeedScopeSequence.Label;
import com.navercorp.objectfarm.api.node.SeedScope;

/**
 * The seed scope of a lazy value being evaluated, such as a {@code setLazy} supplier or the value {@code thenApply}
 * applies, handing out the scopes of the builders created while it is evaluated one by one. Such a builder takes its
 * scope from the evaluation instead of from the builders created outside it, so it stays inside the sample being
 * generated: the n-th one is always the same, and creating it does not change any builder created afterwards.
 */
@API(since = "1.2.6", status = Status.INTERNAL)
public final class LazyEvaluationScope {
	private static final ThreadLocal<@Nullable LazyEvaluationScope> CURRENT = new ThreadLocal<>();

	private final SeedScopeSequence builders;

	private LazyEvaluationScope(SeedScope lazyScope) {
		this.builders = new SeedScopeSequence(lazyScope, Label.BUILDER);
	}

	/**
	 * Starts the evaluation of a lazy value on this thread until the returned activation is closed: the values drawn
	 * meanwhile come from {@code lazyScope}, as {@link SeedScope#activate()} makes them, and every builder created
	 * meanwhile takes a scope nested in {@code lazyScope}. Use try-with-resources to guarantee the evaluation ends.
	 *
	 * @param lazyScope the seed scope of the lazy value's evaluation
	 * @return the activation to close when the lazy value is evaluated
	 */
	public static Activation activate(SeedScope lazyScope) {
		LazyEvaluationScope outer = CURRENT.get();
		LazyEvaluationScope evaluation = new LazyEvaluationScope(lazyScope);
		CURRENT.set(evaluation);
		return new Activation(evaluation, outer, lazyScope.activate());
	}

	/**
	 * Returns the scope of the lazy value being evaluated on this thread by {@link #activate(SeedScope)}.
	 *
	 * @return the current scope, or null when no lazy value is being evaluated on this thread
	 */
	public static @Nullable LazyEvaluationScope current() {
		return CURRENT.get();
	}

	/**
	 * Returns the scope of the next builder created while the lazy value is evaluated.
	 *
	 * @return the next builder scope
	 */
	public SeedScope nextBuilder() {
		return builders.next();
	}

	/**
	 * The evaluation of a lazy value started on a thread by {@link #activate(SeedScope)}. Closing it ends the
	 * evaluation and restores the evaluation and the random that were current before, when it is still the current
	 * one. Safe to close multiple times.
	 */
	public static final class Activation implements AutoCloseable {
		private final LazyEvaluationScope evaluation;
		private final @Nullable LazyEvaluationScope outer;
		private final SeedScope.Activation seedScopeActivation;
		private boolean closed;

		private Activation(
			LazyEvaluationScope evaluation,
			@Nullable LazyEvaluationScope outer,
			SeedScope.Activation seedScopeActivation
		) {
			this.evaluation = evaluation;
			this.outer = outer;
			this.seedScopeActivation = seedScopeActivation;
		}

		@Override
		public void close() {
			if (closed) {
				return;
			}
			closed = true;
			seedScopeActivation.close();
			if (CURRENT.get() != evaluation) {
				return;
			}
			if (outer != null) {
				CURRENT.set(outer);
			} else {
				CURRENT.remove();
			}
		}
	}
}
