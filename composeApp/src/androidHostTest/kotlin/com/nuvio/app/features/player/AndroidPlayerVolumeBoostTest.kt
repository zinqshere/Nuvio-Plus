package com.nuvio.app.features.player

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AndroidPlayerVolumeBoostTest {

    @AfterTest
    fun tearDown() {
        AndroidPlayerVolumeBoost.reset()
    }

    @Test
    fun setFractionClampsAndIgnoresNonFiniteValues() {
        AndroidPlayerVolumeBoost.setFraction(3.5f)
        assertEquals(2f, AndroidPlayerVolumeBoost.fraction)

        AndroidPlayerVolumeBoost.setFraction(-0.5f)
        assertEquals(0f, AndroidPlayerVolumeBoost.fraction)

        AndroidPlayerVolumeBoost.setFraction(Float.NaN)
        assertEquals(1f, AndroidPlayerVolumeBoost.fraction)

        AndroidPlayerVolumeBoost.setFraction(Float.POSITIVE_INFINITY)
        assertEquals(1f, AndroidPlayerVolumeBoost.fraction)
    }

    @Test
    fun listenerReceivesCurrentValueUpdatesAndUnsubscribesCleanly() {
        AndroidPlayerVolumeBoost.setFraction(1.4f)
        val seen = mutableListOf<Float>()
        val remove = AndroidPlayerVolumeBoost.addListener { seen += it }

        AndroidPlayerVolumeBoost.setFraction(1.8f)
        // Duplicate value should not emit redundant notifications.
        AndroidPlayerVolumeBoost.setFraction(1.8f)
        remove()
        AndroidPlayerVolumeBoost.setFraction(1.2f)

        assertEquals(listOf(1.4f, 1.8f), seen)
    }

    @Test
    fun resetRestoresUnityAndNotifiesOnlyWhenChanged() {
        AndroidPlayerVolumeBoost.setFraction(1.75f)
        val seen = mutableListOf<Float>()
        val remove = AndroidPlayerVolumeBoost.addListener { seen += it }

        AndroidPlayerVolumeBoost.reset()
        AndroidPlayerVolumeBoost.reset()
        remove()

        assertEquals(1f, AndroidPlayerVolumeBoost.fraction)
        assertEquals(listOf(1.75f, 1f), seen)
    }
}
