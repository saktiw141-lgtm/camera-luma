package com.luma.camera.filters

import android.graphics.ColorMatrix

/**
 * The seven LUMA colour looks. Every look is a single 4x5 colour matrix, which keeps
 * preview (GPU layer paint) and saved output (Canvas + ColorMatrixColorFilter) identical.
 *
 * Intensity is applied by interpolating between the identity matrix and the look's matrix.
 * Because a colour matrix is affine in its output, this is the same as blending the filtered
 * and original pixels.
 */
enum class FilterPreset(val label: String, val description: String) {
    ORIGINAL("Original", "Natural"),
    CINEMA("Cinema", "Warm contrast"),
    PORTRA("Portra", "Soft warmth"),
    CHROME("Chrome", "Crisp color"),
    VINTAGE("Vintage", "Analog tone"),
    MONO("Mono", "Black & white"),
    FADE("Fade", "Soft fade");

    val isIdentity: Boolean get() = this == ORIGINAL

    private fun fullMatrix(): ColorMatrix = when (this) {
        ORIGINAL -> ColorMatrix()
        CINEMA -> chain(contrast(1.18f), saturation(0.88f), gain(1.05f, 1.0f, 0.93f), lift(4f))
        PORTRA -> chain(saturation(0.92f), gain(1.06f, 1.01f, 0.94f), contrast(0.96f), lift(8f))
        CHROME -> chain(saturation(1.25f), contrast(1.12f), gain(0.96f, 1.0f, 1.06f))
        VINTAGE -> chain(saturation(0.70f), gain(1.10f, 1.0f, 0.80f), contrast(0.92f), lift(14f))
        MONO -> chain(saturation(0f), contrast(1.12f))
        FADE -> chain(saturation(0.80f), contrast(0.90f), lift(28f))
    }

    /** Colour matrix for [intensity] in 0..1 (0 = original, 1 = full look). */
    fun matrix(intensity: Float): ColorMatrix {
        val t = intensity.coerceIn(0f, 1f)
        if (isIdentity || t <= 0f) return ColorMatrix()
        val id = ColorMatrix().array
        val full = fullMatrix().array
        return ColorMatrix(FloatArray(20) { i -> id[i] + (full[i] - id[i]) * t })
    }

    companion object {
        fun fromName(name: String?): FilterPreset =
            entries.firstOrNull { it.name == name } ?: ORIGINAL
    }
}

private fun chain(vararg steps: ColorMatrix): ColorMatrix {
    val result = ColorMatrix()
    steps.forEach { result.postConcat(it) }
    return result
}

private fun saturation(s: Float) = ColorMatrix().apply { setSaturation(s) }

private fun gain(r: Float, g: Float, b: Float) = ColorMatrix().apply { setScale(r, g, b, 1f) }

private fun contrast(c: Float): ColorMatrix {
    val t = 128f * (1f - c)
    return ColorMatrix(
        floatArrayOf(
            c, 0f, 0f, 0f, t,
            0f, c, 0f, 0f, t,
            0f, 0f, c, 0f, t,
            0f, 0f, 0f, 1f, 0f
        )
    )
}

/** Raises the black point by [amount] (0..255 scale) — the "faded" look. */
private fun lift(amount: Float): ColorMatrix {
    val s = (255f - amount) / 255f
    return ColorMatrix(
        floatArrayOf(
            s, 0f, 0f, 0f, amount,
            0f, s, 0f, 0f, amount,
            0f, 0f, s, 0f, amount,
            0f, 0f, 0f, 1f, 0f
        )
    )
}
