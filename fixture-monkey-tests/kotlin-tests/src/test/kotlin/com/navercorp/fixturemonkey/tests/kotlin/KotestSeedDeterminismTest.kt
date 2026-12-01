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

import com.navercorp.fixturemonkey.ArbitraryBuilder
import com.navercorp.fixturemonkey.FixtureMonkey
import com.navercorp.fixturemonkey.kotest.KotestPlugin
import com.navercorp.fixturemonkey.kotest.setArb
import com.navercorp.fixturemonkey.kotlin.KotlinPlugin
import com.navercorp.fixturemonkey.kotlin.giveMeKotlinBuilder
import io.kotest.property.Arb
import io.kotest.property.arbitrary.string
import org.assertj.core.api.BDDAssertions.then
import org.junit.jupiter.api.Test

class KotestSeedDeterminismTest {
    @Test
    fun sameSeedGivesSameValuesAcrossInstances() {
        // given
        val first = newFixtureMonkey().giveMeKotlinBuilder<Profile>().sampleList(SAMPLE_SIZE)

        // when
        val second = newFixtureMonkey().giveMeKotlinBuilder<Profile>().sampleList(SAMPLE_SIZE)

        // then
        then(second).isEqualTo(first)
    }

    @Test
    fun setArbValuesAreSameForSameSeed() {
        // given
        val first = namesSetByArb(newFixtureMonkey().giveMeKotlinBuilder<Profile>())

        // when
        val second = namesSetByArb(newFixtureMonkey().giveMeKotlinBuilder<Profile>())

        // then
        then(second).isEqualTo(first)
    }

    private fun namesSetByArb(builder: ArbitraryBuilder<Profile>): List<String> = builder
        .setArb("name", Arb.string(5..10))
        .sampleList(SAMPLE_SIZE)
        .map { it.name }

    private fun newFixtureMonkey(): FixtureMonkey = FixtureMonkey.builder()
        .seed(SEED)
        .plugin(KotestPlugin())
        .plugin(KotlinPlugin())
        .build()

    data class Profile(
        val name: String,
        val count: Int,
        val amount: Long,
        val rate: Double,
        val tags: List<String>,
    )

    companion object {
        private const val SEED = 20260926L
        private const val SAMPLE_SIZE = 20
    }
}
