package org.matrix.vector.ui.theme

import androidx.compose.ui.graphics.Color
import com.itos.coui.theme.CouiColorScheme
import com.itos.coui.theme.CouiPresets
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

object SeedScheme {

    /**
     * The Winged Victory's patina — the deepest of the eight tones in `ic_winged_victory.xml` — and
     * the app's identity colour when nothing else is chosen.
     */
    const val DEFAULT_SEED: Int = 0xFF6ABFCF.toInt()

    /**
     * Presets worth offering before someone reaches for the wheel.
     *
     * Chosen to be far apart in hue and all viable as an accent at both ends of the tone scale —
     * a palette of near-neighbours would look like a bug.
     */
    val PRESETS: List<Int> =
        listOf(
            DEFAULT_SEED,
            0xFF4C6FFF.toInt(),
            0xFF7C4DFF.toInt(),
            0xFFD4467A.toInt(),
            0xFFE0603A.toInt(),
            0xFFD9A227.toInt(),
            0xFF3F9B54.toInt(),
            0xFF5B6570.toInt(),
        )

    fun of(seed: Int, dark: Boolean): CouiColorScheme {
        val (_, chroma, hue) = Color(seed).toLch()
        val accentChroma = chroma.coerceAtLeast(48f)
        return withAccent(dark, lchToColor(if (dark) 80f else 40f, accentChroma, hue),
            lchToColor(if (dark) 20f else 100f, accentChroma, hue))
    }

    fun withAccent(dark: Boolean, accent: Color, onAccent: Color): CouiColorScheme =
        (if (dark) CouiPresets.Dark else CouiPresets.Light).copy(
            accent = accent,
            accentOnSurface = accent,
            onAccent = onAccent,
            checkboxAccent = accent,
            menuCheckboxAccent = accent,
        )

    /** A colour built directly from a point on the wheel, for the picker's own display. */
    fun wheelColor(hue: Float, chroma: Float, tone: Float = 60f): Color = lchToColor(tone, chroma, hue)

    /** The wheel position a colour occupies: chroma as radius, hue as angle. */
    fun Color.toWheel(): Pair<Float, Float> {
        val (_, c, h) = toLch()
        return c to h
    }

    // ---- colour space conversions -------------------------------------------------------------
    //
    // sRGB <-> linear RGB <-> CIE XYZ (D65) <-> CIE Lab <-> LCh. Standard formulae; the constants
    // are the sRGB primaries and the D65 white point.

    private const val WHITE_X = 95.047f
    private const val WHITE_Y = 100.0f
    private const val WHITE_Z = 108.883f

    private fun Color.toLch(): Triple<Float, Float, Float> {
        val r = linearize(red)
        val g = linearize(green)
        val b = linearize(blue)

        val x = (0.4124f * r + 0.3576f * g + 0.1805f * b) * 100f
        val y = (0.2126f * r + 0.7152f * g + 0.0722f * b) * 100f
        val z = (0.0193f * r + 0.1192f * g + 0.9505f * b) * 100f

        val fx = labF(x / WHITE_X)
        val fy = labF(y / WHITE_Y)
        val fz = labF(z / WHITE_Z)

        val l = 116f * fy - 16f
        val a = 500f * (fx - fy)
        val bb = 200f * (fy - fz)

        val chroma = hypot(a, bb)
        var hue = Math.toDegrees(atan2(bb, a).toDouble()).toFloat()
        if (hue < 0f) hue += 360f
        return Triple(l, chroma, hue)
    }

    /**
     * The most saturated colour of this hue that sRGB can actually show at this lightness.
     *
     * Binary search rather than arithmetic because the sRGB gamut is not a nice shape in LCh — its
     * boundary depends on all three coordinates at once. Twelve iterations lands well within a
     * quarter-unit of chroma, below what an eye resolves. A scheme asks for a few dozen of these
     * per theme change; the only caller that wants them in bulk is the colour wheel, which renders
     * off the main thread and caches the result.
     */
    private fun lchToColor(lightness: Float, chroma: Float, hueDegrees: Float): Color {
        val l = lightness.coerceIn(0f, 100f)
        if (chroma <= 0.01f) return labToColor(l, 0f, 0f)

        val hue = Math.toRadians(hueDegrees.toDouble())
        val cosH = cos(hue).toFloat()
        val sinH = sin(hue).toFloat()

        fun fits(c: Float): Boolean = inGamut(l, c * cosH, c * sinH)

        if (fits(chroma)) return labToColor(l, chroma * cosH, chroma * sinH)

        var low = 0f
        var high = chroma
        repeat(12) {
            val mid = (low + high) / 2f
            if (fits(mid)) low = mid else high = mid
        }
        return labToColor(l, low * cosH, low * sinH)
    }

    private fun inGamut(l: Float, a: Float, b: Float): Boolean {
        val (r, g, bl) = labToLinear(l, a, b)
        // A hair of tolerance: the round trip is float maths, and rejecting a colour that is out
        // of gamut by one part in ten thousand costs visible chroma for nothing.
        return r >= -0.0001f && r <= 1.0001f &&
            g >= -0.0001f && g <= 1.0001f &&
            bl >= -0.0001f && bl <= 1.0001f
    }

    private fun labToColor(l: Float, a: Float, b: Float): Color {
        val (r, g, bl) = labToLinear(l, a, b)
        return Color(
            red = delinearize(r),
            green = delinearize(g),
            blue = delinearize(bl),
        )
    }

    private fun labToLinear(l: Float, a: Float, b: Float): Triple<Float, Float, Float> {
        val fy = (l + 16f) / 116f
        val fx = fy + a / 500f
        val fz = fy - b / 200f

        val x = labInverseF(fx) * WHITE_X / 100f
        val y = labInverseF(fy) * WHITE_Y / 100f
        val z = labInverseF(fz) * WHITE_Z / 100f

        val r = 3.2406f * x - 1.5372f * y - 0.4986f * z
        val g = -0.9689f * x + 1.8758f * y + 0.0415f * z
        val bl = 0.0557f * x - 0.2040f * y + 1.0570f * z
        return Triple(r, g, bl)
    }

    private fun labF(t: Float): Float =
        if (t > 0.008856f) cbrt(t.toDouble()).toFloat() else (7.787f * t + 16f / 116f)

    private fun labInverseF(t: Float): Float {
        val cubed = t * t * t
        return if (cubed > 0.008856f) cubed else (t - 16f / 116f) / 7.787f
    }

    private fun linearize(channel: Float): Float =
        if (channel <= 0.04045f) channel / 12.92f
        else ((channel + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()

    private fun delinearize(channel: Float): Float {
        val c = channel.coerceIn(0f, 1f)
        return if (c <= 0.0031308f) c * 12.92f
        else (1.055f * c.toDouble().pow(1.0 / 2.4) - 0.055f).toFloat()
    }

    /** `#RRGGBB`, for showing the seed as something a user can write down or type back in. */
    fun Color.toHex(): String =
        "#%02X%02X%02X"
            .format((red * 255).roundToInt(), (green * 255).roundToInt(), (blue * 255).roundToInt())
}
