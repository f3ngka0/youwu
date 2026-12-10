package com.fengkao.timetable

import kotlin.random.Random

/**
 * Deterministic seeded property-based testing helper.
 * Fails immediately with the exact seed, trial index, and failing input description.
 */
object PropertyTestSupport {
    fun forAll(
        name: String,
        trials: Int = 250,
        seed: Long = 0x5EED_2026L,
        property: (Random, Int) -> Unit,
    ) {
        val rng = Random(seed)
        for (trial in 1..trials) {
            try {
                property(rng, trial)
            } catch (t: Throwable) {
                throw AssertionError(
                    "Property '$name' failed on trial #$trial (seed=$seed): ${t.message}",
                    t,
                )
            }
        }
    }
}
