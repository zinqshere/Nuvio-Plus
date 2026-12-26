package com.nuvio.app.features.player

/**
 * Android-only player volume state.
 *
 * 0f..1f is handled by Android's STREAM_MUSIC volume. Values above 1f keep
 * the system stream at its maximum and enable additional player-side gain.
 */
internal const val MAX_VOLUME_BOOST_FRACTION = 2f

internal object AndroidPlayerVolumeBoost {
    @Volatile
    var fraction: Float = 1f
        private set

    @Volatile
    var isPassthroughAudioActive: Boolean = false

    private val listeners = LinkedHashSet<(Float) -> Unit>()

    @Synchronized
    fun setFraction(value: Float) {
        val next = if (value.isFinite()) value.coerceIn(0f, MAX_VOLUME_BOOST_FRACTION) else 1f
        if (next == fraction) return
        fraction = next
        listeners.toList().forEach { it(fraction) }
    }

    @Synchronized
    fun reset() {
        isPassthroughAudioActive = false
        if (fraction == 1f) return
        fraction = 1f
        listeners.toList().forEach { it(fraction) }
    }

    @Synchronized
    fun addListener(listener: (Float) -> Unit): () -> Unit {
        listeners += listener
        listener(fraction)
        return { removeListener(listener) }
    }

    @Synchronized
    private fun removeListener(listener: (Float) -> Unit) {
        listeners -= listener
    }
}
