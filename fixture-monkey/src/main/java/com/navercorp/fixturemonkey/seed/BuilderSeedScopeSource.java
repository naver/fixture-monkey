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

import com.navercorp.fixturemonkey.seed.SeedScopeSequence.Label;
import com.navercorp.objectfarm.api.node.SeedScope;

/**
 * The source of the seed scopes nested in a builder's scope, handing them out one by one: of its samples, of the
 * builders derived from it and of fixing its container sizes. The n-th scope of each kind is always the same, so what
 * draws from it depends only on how many of the same kind came before it. Each kind nests under a label of a stable
 * name, so renaming a label does not change what is drawn.
 */
@API(since = "1.2.6", status = Status.INTERNAL)
public final class BuilderSeedScopeSource {
	private final SeedScopeSequence samples;
	private final SeedScopeSequence derivedBuilders;
	private final SeedScopeSequence fixes;

	public BuilderSeedScopeSource(SeedScope builderScope) {
		this.samples = new SeedScopeSequence(builderScope, Label.SAMPLE);
		this.derivedBuilders = new SeedScopeSequence(builderScope, Label.DERIVED);
		this.fixes = new SeedScopeSequence(builderScope, Label.FIX);
	}

	/**
	 * Returns the scope of the next sample of the builder.
	 *
	 * @return the next sample scope
	 */
	public SeedScope nextSample() {
		return samples.next();
	}

	/**
	 * Returns the scope of the next builder derived from the builder: a copy, the copy an arbitrary is built from, or a
	 * mapped or zipped builder.
	 *
	 * @return the next derived builder scope
	 */
	public SeedScope nextDerived() {
		return derivedBuilders.next();
	}

	/**
	 * Returns the scope the next fixing of the builder's container sizes draws from, as {@code fixed()} and
	 * {@code thenApply()} fix them when they are called.
	 *
	 * @return the next fix scope
	 */
	public SeedScope nextFix() {
		return fixes.next();
	}
}
