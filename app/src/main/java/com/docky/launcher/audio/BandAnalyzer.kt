package com.docky.launcher.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

const val VISUALIZER_BANDS = 40
internal const val HALF_BANDS = VISUALIZER_BANDS / 2

private const val BAND_MIN_HZ = 40f
private const val BAND_MAX_HZ = 14_000f

internal val BAND_EDGES: FloatArray = FloatArray(HALF_BANDS + 1) { index ->
    BAND_MIN_HZ * (BAND_MAX_HZ / BAND_MIN_HZ).pow(index / HALF_BANDS.toFloat())
}

private const val PCM_FLOOR_DB = -42f
private const val PCM_TOP_DB = -8f
private const val MAX_PLAUSIBLE_HZ = 400_000

internal object BandAnalyzer {

    private fun normalizeRate(rate: Int): Float = when {
        rate <= 0 -> 44_100f
        rate > MAX_PLAUSIBLE_HZ -> rate / 1000f
        else -> rate.toFloat()
    }

    private inline fun bandRms(
        f0: Float,
        f1: Float,
        binHz: Float,
        bins: Int,
        magAt: (Int) -> Float
    ): Float {
        if (f1 - f0 < binHz) {
            val pos = (sqrt(f0 * f1) / binHz).coerceIn(1f, bins - 2f)
            val i0 = pos.toInt()
            val t = pos - i0
            return magAt(i0) * (1f - t) + magAt(i0 + 1) * t
        }
        val low = (f0 / binHz).toInt().coerceIn(1, bins - 2)
        val high = (f1 / binHz).toInt().coerceIn(low, bins - 1)
        var sumSq = 0f
        for (bin in low..high) {
            val m = magAt(bin)
            sumSq += m * m
        }
        return sqrt(sumSq / (high - low + 1))
    }

    fun fromVisualizerFft(fft: ByteArray, sampleRate: Int, out: FloatArray): Boolean {
        val bins = fft.size / 2
        if (bins < 4) return false
        val rate = normalizeRate(sampleRate)
        val binHz = rate / fft.size
        val scratch = FloatArray(HALF_BANDS)

        for (band in 0 until HALF_BANDS) {
            val rms = bandRms(BAND_EDGES[band], BAND_EDGES[band + 1], binHz, bins) { bin ->
                hypot(fft[bin * 2].toFloat(), fft[bin * 2 + 1].toFloat())
            }
            scratch[band] = byteLevel(rms)
        }
        mirrorCenterOut(scratch, out)
        return true
    }

    fun fromPcmChannel(
        samples: FloatArray,
        sampleRate: Int,
        out: FloatArray,
        offset: Int,
        reversed: Boolean
    ): Boolean {
        val n = samples.size
        if (n < 64 || Integer.bitCount(n) != 1) return false
        val rate = normalizeRate(sampleRate)

        val real = FloatArray(n)
        val imaginary = FloatArray(n)
        for (i in 0 until n) {
            real[i] = samples[i] * (0.5f - 0.5f * cos(2.0 * PI * i / (n - 1)).toFloat())
        }
        fft(real, imaginary)

        val reference = n / 4f
        val bins = n / 2
        val binHz = rate / n

        for (band in 0 until HALF_BANDS) {
            val rms = bandRms(BAND_EDGES[band], BAND_EDGES[band + 1], binHz, bins) { bin ->
                hypot(real[bin], imaginary[bin])
            }
            val trebleBoostDb = 6f * (band / (HALF_BANDS - 1f))
            val raw = dbfsLevel(rms / reference, trebleBoostDb)
            val shaped = raw.pow(1.45f)
            out[offset + if (reversed) HALF_BANDS - 1 - band else band] = shaped.coerceIn(0f, 1f)
        }
        return true
    }

    fun mirrorCenterOut(bands: FloatArray, out: FloatArray) {
        for (i in 0 until HALF_BANDS) {
            out[i] = bands[HALF_BANDS - 1 - i]
            out[HALF_BANDS + i] = bands[i]
        }
    }

    private fun dbfsLevel(normalized: Float, boostDb: Float = 0f): Float {
        if (normalized <= 0.00005f) return 0f
        val db = 20f * log10(normalized) + boostDb
        return ((db - PCM_FLOOR_DB) / (PCM_TOP_DB - PCM_FLOOR_DB)).coerceIn(0f, 1f)
    }

    private fun byteLevel(magnitude: Float): Float {
        if (magnitude <= 0.5f) return 0f
        val db = 20f * log10(magnitude / 128f)
        return ((db + 36f) / 36f).coerceIn(0f, 1f).pow(1.45f)
    }

    private fun fft(real: FloatArray, imaginary: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j or bit
            if (i < j) {
                val tr = real[i]
                real[i] = real[j]
                real[j] = tr
                val ti = imaginary[i]
                imaginary[i] = imaginary[j]
                imaginary[j] = ti
            }
        }

        var length = 2
        while (length <= n) {
            val angle = -2.0 * PI / length
            val stepR = cos(angle).toFloat()
            val stepI = sin(angle).toFloat()
            val half = length / 2
            var base = 0
            while (base < n) {
                var curR = 1f
                var curI = 0f
                for (k in 0 until half) {
                    val upper = base + k
                    val lower = upper + half
                    val tr = real[lower] * curR - imaginary[lower] * curI
                    val ti = real[lower] * curI + imaginary[lower] * curR
                    real[lower] = real[upper] - tr
                    imaginary[lower] = imaginary[upper] - ti
                    real[upper] += tr
                    imaginary[upper] += ti
                    val nextR = curR * stepR - curI * stepI
                    curI = curR * stepI + curI * stepR
                    curR = nextR
                }
                base += length
            }
            length = length shl 1
        }
    }
}
