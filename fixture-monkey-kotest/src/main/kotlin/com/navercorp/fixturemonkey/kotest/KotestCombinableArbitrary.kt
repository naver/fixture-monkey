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

package com.navercorp.fixturemonkey.kotest

import com.navercorp.fixturemonkey.api.arbitrary.CombinableArbitrary
import io.kotest.property.Arb
import org.apiguardian.api.API
import org.apiguardian.api.API.Status

/**
 * A [CombinableArbitrary] that generates its values from a Kotest [Arb]. Every value is sampled from the random
 * [com.navercorp.fixturemonkey.api.random.SeedClaim.random] returns, so the implementations cannot sample
 * the [Arb] any other way.
 */
@API(since = "1.2.6", status = Status.INTERNAL)
sealed class KotestCombinableArbitrary<T>(protected val arb: Arb<T>) : CombinableArbitrary<T> {
    final override fun combined(): T = arb.sampleInScope()

    final override fun rawValue(): T = combined()

    final override fun clear() {
    }

    final override fun fixed(): Boolean = false
}
