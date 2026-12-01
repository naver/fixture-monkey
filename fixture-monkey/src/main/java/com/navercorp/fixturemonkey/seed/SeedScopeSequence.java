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

import java.util.concurrent.atomic.AtomicInteger;

import com.navercorp.objectfarm.api.node.SeedScope;

final class SeedScopeSequence {
	private final SeedScope parent;
	private final Label label;
	private final AtomicInteger count = new AtomicInteger();

	SeedScopeSequence(SeedScope parent, Label label) {
		this.parent = parent;
		this.label = label;
	}

	SeedScope next() {
		return parent.nested(label.key).nested(count.getAndIncrement());
	}

	enum Label {
		SAMPLE("sample"),
		// Kept as "child", the name it had before being renamed to DERIVED. build(), and so sampleStream() and
		// sampleList(), sample a derived copy, so changing this key would change what they draw for the same seed.
		DERIVED("child"),
		FIX("fix"),
		BUILDER("builder");

		private final long key;

		Label(String seedKey) {
			this.key = seedKey.hashCode();
		}
	}
}
