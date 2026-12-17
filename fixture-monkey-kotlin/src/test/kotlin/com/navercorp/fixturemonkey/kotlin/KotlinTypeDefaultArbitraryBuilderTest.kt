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

package com.navercorp.fixturemonkey.kotlin

import com.navercorp.fixturemonkey.ArbitraryBuilder
import com.navercorp.fixturemonkey.FixtureMonkey
import org.assertj.core.api.BDDAssertions.then
import org.junit.jupiter.api.Test
import java.util.function.BiConsumer
import java.util.function.Consumer
import java.util.function.Predicate

class KotlinTypeDefaultArbitraryBuilderTest {
    @Test
    fun thenApplyProvidesKotlinTypeDefaultArbitraryBuilder() {
        // when
        val actual = SUT.giveMeKotlinBuilder<StringObject>()
            .thenApply { _, builder ->
                val kotlinBuilder: KotlinTypeDefaultArbitraryBuilder<StringObject> = builder
                kotlinBuilder.set(StringObject::value, "expected")
            }
            .sample()

        // then
        then(actual.value).isEqualTo("expected")
    }

    @Test
    fun thenApplyUsesSampledObject() {
        // when
        val actual = SUT.giveMeKotlinBuilder<TwoStringObject>()
            .thenApply { obj, builder -> builder.set(TwoStringObject::second, obj.first) }
            .sample()

        // then
        then(actual.second).isEqualTo(actual.first)
    }

    @Test
    fun thenApplyWithBiConsumer() {
        // given
        val biConsumer = BiConsumer<StringObject, ArbitraryBuilder<StringObject>> { _, builder ->
            builder.set("value", "expected")
        }

        // when
        val actual = SUT.giveMeKotlinBuilder<StringObject>()
            .thenApply(biConsumer)
            .sample()

        // then
        then(actual.value).isEqualTo("expected")
    }

    @Test
    fun acceptIfProvidesKotlinTypeDefaultArbitraryBuilder() {
        // when
        val actual = SUT.giveMeKotlinBuilder<StringObject>()
            .acceptIf({ true }) { builder ->
                val kotlinBuilder: KotlinTypeDefaultArbitraryBuilder<StringObject> = builder
                kotlinBuilder.set(StringObject::value, "expected")
            }
            .sample()

        // then
        then(actual.value).isEqualTo("expected")
    }

    @Test
    fun acceptIfNotAccepted() {
        // when
        val actual = SUT.giveMeKotlinBuilder<StringObject>()
            .set(StringObject::value, "notExpected")
            .acceptIf({ it.value == "expected" }) { builder -> builder.set(StringObject::value, "accepted") }
            .sample()

        // then
        then(actual.value).isEqualTo("notExpected")
    }

    @Test
    fun acceptIfWithPredicateAndConsumer() {
        // given
        val predicate = Predicate<StringObject> { true }
        val consumer = Consumer<ArbitraryBuilder<StringObject>> { it.set("value", "expected") }

        // when
        val actual = SUT.giveMeKotlinBuilder<StringObject>()
            .acceptIf(predicate, consumer)
            .sample()

        // then
        then(actual.value).isEqualTo("expected")
    }

    data class StringObject(val value: String)

    data class TwoStringObject(val first: String, val second: String)

    companion object {
        val SUT: FixtureMonkey = FixtureMonkey.builder()
            .plugin(KotlinPlugin())
            .defaultNotNull(true)
            .build()
    }
}
