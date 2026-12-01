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
 * What is decided at a node. Each purpose draws from its own scope nested in the node's, so the decisions of
 * different purposes at a node are independent of each other.
 * <p>
 * A purpose nests by its label rather than its name, so renaming a purpose does not change what is drawn.
 */
@API(since = "1.2.6", status = Status.INTERNAL)
public enum SeedPurpose {
	SIZE("SIZE");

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
}
