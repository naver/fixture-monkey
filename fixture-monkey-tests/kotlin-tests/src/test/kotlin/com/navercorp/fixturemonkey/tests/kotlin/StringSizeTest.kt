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

package com.navercorp.fixturemonkey.tests.kotlin

import com.navercorp.fixturemonkey.FixtureMonkey
import com.navercorp.fixturemonkey.kotest.KotestPlugin
import com.navercorp.fixturemonkey.kotlin.KotlinPlugin
import com.navercorp.fixturemonkey.kotlin.giveMeKotlinBuilder
import org.assertj.core.api.BDDAssertions.then
import org.junit.jupiter.api.RepeatedTest

class StringSizeTest {
    @RepeatedTest(30)
    fun sizeStringByProperty() {
        // when
        val actual = SUT.giveMeKotlinBuilder<StringObject>()
            .size(StringObject::str, 10)
            .sample()

        // then
        then(actual.str).hasSize(10)
    }

    @RepeatedTest(30)
    fun sizeStringByPropertyWithRange() {
        // when
        val actual = SUT.giveMeKotlinBuilder<StringObject>()
            .size(StringObject::str, 2, 4)
            .sample()

        // then
        then(actual.str.length).isBetween(2, 4)
    }

    @RepeatedTest(30)
    fun sizeStringElements() {
        // when
        val actual = SUT.giveMeKotlinBuilder<StringObject>()
            .size("strs", 2)
            .size("strs[*]", 3)
            .sample()

        // then
        then(actual.strs).hasSize(2)
        then(actual.strs).allSatisfy { then(it).hasSize(3) }
    }

    @RepeatedTest(30)
    fun sizeStringWithKotestPlugin() {
        // when
        val actual = KOTEST_SUT.giveMeKotlinBuilder<StringObject>()
            .size(StringObject::str, 7)
            .sample()

        // then
        then(actual.str).hasSize(7)
    }

    data class StringObject(
        val str: String,
        val strs: List<String>,
    )

    companion object {
        private val SUT: FixtureMonkey = FixtureMonkey.builder()
            .plugin(KotlinPlugin())
            .build()

        private val KOTEST_SUT: FixtureMonkey = FixtureMonkey.builder()
            .plugin(KotestPlugin())
            .plugin(KotlinPlugin())
            .build()
    }
}
