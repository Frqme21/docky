package com.docky.launcher.data

import android.app.WallpaperColors
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class MonetPalette(
    val containerRgb: Int,
    val accentRgb: Int,
    val onContainerRgb: Int
)

/**
 * Extracts a Matugen / Monet-style Material You icon palette (background,
 * foreground) directly from the active [WallpaperItem] using OKLCH tonal
 * mapping, falling back to Android's system dynamic palette if no wallpaper is
 * provided.
 */
fun themedIconColors(
    context: Context,
    wallpaper: WallpaperItem?,
    dark: Boolean
): Pair<Int, Int> {
    val seedRgb = extractSeedColor(context, wallpaper)
    return monetIconPair(seedRgb, dark)
}

/**
 * Extracts a Matugen / Monet palette suitable for widget cards and accents.
 */
fun monetWidgetPalette(
    context: Context,
    wallpaper: WallpaperItem?,
    dark: Boolean
): MonetPalette {
    val seedRgb = extractSeedColor(context, wallpaper)
    val (bg, fg) = monetIconPair(seedRgb, dark)
    val (_, accent) = monetIconPair(seedRgb, dark = true)
    return MonetPalette(
        containerRgb = bg,
        accentRgb = if (dark) accent else fg,
        onContainerRgb = fg
    )
}

private fun extractSeedColor(context: Context, wallpaper: WallpaperItem?): Int {
    val file = wallpaper?.file
    if (file != null) {
        val decoded = decodeSampled(file, 96)
        if (decoded != null) {
            val scaled = if (decoded.width > 64 || decoded.height > 64) {
                Bitmap.createScaledBitmap(decoded, 64, 64, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
            val seed = extractDominantChromaticColor(scaled)
                ?: WallpaperColors.fromBitmap(scaled).primaryColor.toArgb()
            scaled.recycle()
            return seed
        }
    }

    val gradient = wallpaper?.gradient
    if (!gradient.isNullOrEmpty()) {
        val hsv = FloatArray(3)
        return gradient.maxByOrNull { argb ->
            AndroidColor.colorToHSV(argb, hsv)
            hsv[1] * hsv[2]
        } ?: gradient.first()
    }

    return context.getColor(android.R.color.system_accent1_500)
}

/**
 * Finds the dominant chromatic hue family (smoothed over +/-15 degrees, like
 * Material Color Utilities' Score) and returns its weighted-average RGB.
 */
private fun extractDominantChromaticColor(bitmap: Bitmap): Int? {
    val width = bitmap.width
    val height = bitmap.height
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

    val binWeight = FloatArray(360)
    val binR = FloatArray(360)
    val binG = FloatArray(360)
    val binB = FloatArray(360)
    val hsv = FloatArray(3)

    for (argb in pixels) {
        if (AndroidColor.alpha(argb) < 128) continue
        AndroidColor.colorToHSV(argb, hsv)
        val sat = hsv[1]
        val value = hsv[2]
        if (sat < 0.14f || value < 0.12f) continue

        val hue = ((hsv[0].roundToInt() % 360) + 360) % 360
        val weight = sat * sat * (0.35f + 0.65f * value)
        binWeight[hue] += weight
        binR[hue] += AndroidColor.red(argb) * weight
        binG[hue] += AndroidColor.green(argb) * weight
        binB[hue] += AndroidColor.blue(argb) * weight
    }

    var bestHue = -1
    var bestWindowScore = 0f
    for (hue in 0 until 360) {
        var windowScore = 0f
        for (delta in -15..15) {
            windowScore += binWeight[(hue + delta + 360) % 360]
        }
        if (windowScore > bestWindowScore) {
            bestWindowScore = windowScore
            bestHue = hue
        }
    }

    if (bestHue < 0 || bestWindowScore <= 0f) return null

    var sumR = 0f
    var sumG = 0f
    var sumB = 0f
    var sumW = 0f
    for (delta in -15..15) {
        val idx = (bestHue + delta + 360) % 360
        sumR += binR[idx]
        sumG += binG[idx]
        sumB += binB[idx]
        sumW += binWeight[idx]
    }
    if (sumW <= 0f) return null

    return AndroidColor.rgb(
        (sumR / sumW).roundToInt().coerceIn(0, 255),
        (sumG / sumW).roundToInt().coerceIn(0, 255),
        (sumB / sumW).roundToInt().coerceIn(0, 255)
    )
}

private fun monetIconPair(seedRgb: Int, dark: Boolean): Pair<Int, Int> {
    val r = srgbToLinear(AndroidColor.red(seedRgb) / 255f)
    val g = srgbToLinear(AndroidColor.green(seedRgb) / 255f)
    val b = srgbToLinear(AndroidColor.blue(seedRgb) / 255f)

    val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
    val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
    val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)

    val a = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s
    val bLab = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s

    val seedC = hypot(a, bLab)
    val hRad = atan2(bLab, a)
    val isNeutral = seedC < 0.015f

    return if (dark) {
        val bgC = if (isNeutral) 0f else (seedC * 0.55f).coerceIn(0.032f, 0.055f)
        val fgC = if (isNeutral) 0f else (seedC * 1.05f).coerceIn(0.09f, 0.145f)
        oklchToRgb(L = 0.25f, C = bgC, hRad = hRad) to
            oklchToRgb(L = 0.83f, C = fgC, hRad = hRad)
    } else {
        val bgC = if (isNeutral) 0f else seedC.coerceIn(0.045f, 0.075f)
        val fgC = if (isNeutral) 0f else (seedC * 1.25f).coerceIn(0.095f, 0.16f)
        oklchToRgb(L = 0.90f, C = bgC, hRad = hRad) to
            oklchToRgb(L = 0.36f, C = fgC, hRad = hRad)
    }
}

private fun oklchToRgb(L: Float, C: Float, hRad: Float): Int {
    var r = 0f
    var g = 0f
    var b = 0f
    var low = 0f
    var high = C

    for (step in 0..8) {
        val testC = if (step == 0) C else (low + high) * 0.5f
        val a = testC * cos(hRad)
        val bLab = testC * sin(hRad)

        val l_ = L + 0.3963377774f * a + 0.2158037573f * bLab
        val m_ = L - 0.1055613458f * a - 0.0638541728f * bLab
        val s_ = L - 0.0894841775f * a - 1.2914855480f * bLab

        val l = l_ * l_ * l_
        val m = m_ * m_ * m_
        val s = s_ * s_ * s_

        val tr = +4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s
        val tg = -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s
        val tb = -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s

        val inGamut = tr in 0f..1f && tg in 0f..1f && tb in 0f..1f
        if (step == 0 && inGamut) {
            r = tr; g = tg; b = tb
            break
        }
        if (inGamut) {
            low = testC
            r = tr; g = tg; b = tb
        } else {
            high = testC
        }
        if (step == 8 && low == 0f) {
            r = tr.coerceIn(0f, 1f)
            g = tg.coerceIn(0f, 1f)
            b = tb.coerceIn(0f, 1f)
        }
    }

    return AndroidColor.rgb(
        (linearToSrgb(r) * 255f).roundToInt().coerceIn(0, 255),
        (linearToSrgb(g) * 255f).roundToInt().coerceIn(0, 255),
        (linearToSrgb(b) * 255f).roundToInt().coerceIn(0, 255)
    )
}

private fun srgbToLinear(c: Float): Float =
    if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

private fun linearToSrgb(c: Float): Float {
    val clamped = c.coerceIn(0f, 1f)
    return if (clamped <= 0.0031308f) {
        12.92f * clamped
    } else {
        1.055f * clamped.pow(1f / 2.4f) - 0.055f
    }
}
