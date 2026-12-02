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
import com.navercorp.fixturemonkey.kotlin.KotlinPlugin
import com.navercorp.fixturemonkey.kotlin.giveMeKotlinBuilder
import org.assertj.core.api.BDDAssertions.then
import org.junit.jupiter.api.Test

class SizeNotNullTest {
    @Test
    fun nullableContainerWithoutSizeIsNullInjected() {
        // when
        val actual = SUT.giveMeBuilder(School::class.java)
            .sample()

        // then
        then(actual.teachers).isNull()
    }

    @Test
    fun minSizeKeepsNullableContainerNotNull() {
        // when
        val actual = SUT.giveMeBuilder(School::class.java)
            .minSize("teachers", 1)
            .sample()

        // then
        then(actual.teachers).isNotEmpty
    }

    @Test
    fun minSizeThenSetNullKeepsNullableContainerNull() {
        // when
        val actual = SUT.giveMeKotlinBuilder<School>()
            .minSize("teachers", 1)
            .setNull("teachers")
            .sample()

        // then
        then(actual.teachers).isNull()
    }

    @Test
    fun registeredMinSizeKeepsNullableContainerNotNull() {
        // given
        val sut = FixtureMonkey.builder()
            .plugin(KotlinPlugin())
            .pushAssignableTypeNullInjectGenerator(List::class.java) { 1.0 }
            .register(School::class.java) {
                it.giveMeKotlinBuilder<School>().minSize("teachers", 1)
            }
            .build()

        // when
        val actual = sut.giveMeKotlinBuilder<School>()
            .sample()

        // then
        then(actual.teachers).isNotEmpty
    }

    @Test
    fun registeredMinSizeThenSetNullKeepsNullableContainerNull() {
        // given
        val sut = FixtureMonkey.builder()
            .plugin(KotlinPlugin())
            .pushAssignableTypeNullInjectGenerator(List::class.java) { 1.0 }
            .register(School::class.java) {
                it.giveMeKotlinBuilder<School>().minSize("teachers", 1).setNull("teachers")
            }
            .build()

        // when
        val actual = sut.giveMeKotlinBuilder<School>()
            .sample()

        // then
        then(actual.teachers).isNull()
    }

    @Test
    fun registeredSetNullThenMinSizeKeepsNullableContainerNotNull() {
        // given
        val sut = FixtureMonkey.builder()
            .plugin(KotlinPlugin())
            .pushAssignableTypeNullInjectGenerator(List::class.java) { 1.0 }
            .register(School::class.java) {
                it.giveMeKotlinBuilder<School>().setNull("teachers").minSize("teachers", 1)
            }
            .build()

        // when
        val actual = sut.giveMeKotlinBuilder<School>()
            .sample()

        // then
        then(actual.teachers).isNotEmpty
    }

    data class School(val name: String, val teachers: List<String>?)

    companion object {
        private val SUT: FixtureMonkey = FixtureMonkey.builder()
            .plugin(KotlinPlugin())
            .pushAssignableTypeNullInjectGenerator(List::class.java) { 1.0 }
            .build()
    }
}
