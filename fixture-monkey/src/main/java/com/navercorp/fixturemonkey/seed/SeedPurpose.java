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

import com.navercorp.objectfarm.api.node.SeedScope;

/**
 * What is decided at a node. Each purpose draws from its own scope nested in the node's, so the size, the
 * implementation, the value and the scope picked among tied scopes at a node are independent of each other.
 * <p>
 * What lazy suppliers, introspectors and resolvers draw for a purpose comes from scopes nested in the purpose's own,
 * so it does not repeat what Fixture Monkey draws for the purpose.
 * <p>
 * A purpose nests by its label rather than its name, so renaming a purpose does not change what is drawn.
 */
@API(since = "1.2.6", status = Status.INTERNAL)
public enum SeedPurpose {
	SIZE("SIZE"),
	IMPLEMENTATION("IMPLEMENTATION"),
	VALUE("VALUE"),
	TIED_SCOPE("TIED_SCOPE"),
	NAMED_SCOPE("NAMED_SCOPE");

	private static final long LAZY_KEY = "lazy".hashCode();
	private static final long INTROSPECTION_KEY = "introspection".hashCode();
	private static final long RESOLVER_KEY = "resolver".hashCode();

	private final long key;

	SeedPurpose(String label) {
		this.key = label.hashCode();
	}

	/**
	 * Returns the scope a node draws from for this purpose.
	 *
	 * @param nodeScope the seed scope of the node
	 * @return the scope of this purpose at the node
	 */
	public SeedScope scopeIn(SeedScope nodeScope) {
		return nodeScope.nested(key);
	}

	/**
	 * Returns the scope the lazy suppliers evaluated for this purpose at a node draw from.
	 *
	 * @param nodeScope the seed scope of the node
	 * @return the scope of the lazy evaluations of this purpose at the node
	 */
	public SeedScope lazyScopeIn(SeedScope nodeScope) {
		return scopeIn(nodeScope).nested(LAZY_KEY);
	}

	/**
	 * Returns the scope the introspectors run for this purpose at a node draw from.
	 *
	 * @param nodeScope the seed scope of the node
	 * @return the scope of the introspections of this purpose at the node
	 */
	public SeedScope introspectionScopeIn(SeedScope nodeScope) {
		return scopeIn(nodeScope).nested(INTROSPECTION_KEY);
	}

	/**
	 * Returns the scope what a resolver or a plugin draws at a node for this purpose comes from, made current with
	 * {@link SeedScope#activate()}.
	 *
	 * @param nodeScope the seed scope of the node
	 * @param typeHash  the hash of the type drawn for
	 * @return the scope to run the resolver in
	 */
	public SeedScope resolverScopeIn(SeedScope nodeScope, int typeHash) {
		return scopeIn(nodeScope).nested(RESOLVER_KEY).nested(typeHash);
	}
}
