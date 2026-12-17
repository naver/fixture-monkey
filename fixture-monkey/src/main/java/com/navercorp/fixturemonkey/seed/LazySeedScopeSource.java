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
 * The source of the seed scopes of the builders created while a lazy value is being evaluated, handing them out one by
 * one. Such a builder takes its scope from the evaluation instead of from the builders created outside it, so it stays
 * inside the sample being generated: the n-th one is always the same, and creating it does not change any builder
 * created afterwards.
 */
@API(since = "1.2.6", status = Status.INTERNAL)
public final class LazySeedScopeSource {
	private final SeedScopeSequence builders;

	LazySeedScopeSource(SeedScope lazyScope) {
		this.builders = new SeedScopeSequence(lazyScope, Label.BUILDER);
	}

	/**
	 * Returns the scope of the next builder created while the lazy value is evaluated.
	 *
	 * @return the next builder scope
	 */
	public SeedScope nextBuilder() {
		return builders.next();
	}
}
