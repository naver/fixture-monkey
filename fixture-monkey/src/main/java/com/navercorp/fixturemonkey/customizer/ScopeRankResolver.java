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

package com.navercorp.fixturemonkey.customizer;

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;

/**
 * Resolves where a defined scope of a sample ranks by one criterion: a scope with a lower key ranks higher by the
 * resolver, and scopes with the same key are equal by it. {@link ScopeSet} ranks its defined scopes by resolvers in
 * order, so a later resolver decides only between scopes equal by every earlier one.
 * <p>
 * A key depends only on the scope and on what the sample declared, never on the other scopes, so the scopes equal by
 * every resolver are picked among the same way whatever other scopes there are.
 */
@API(since = "1.2.6", status = Status.EXPERIMENTAL)
@FunctionalInterface
public interface ScopeRankResolver {
	/**
	 * Ranks scopes by the priority they are registered with: a lower number ranks higher.
	 */
	ScopeRankResolver PRIORITY = Scope::getPriority;

	/**
	 * Returns the key of {@code scope} by this resolver; a lower key ranks higher.
	 *
	 * @param scope a defined scope of the sample
	 * @return the key
	 */
	int resolve(Scope scope);
}
