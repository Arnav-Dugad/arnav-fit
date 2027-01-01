package com.arnavdugad.fit.core.designsystem

import android.graphics.RuntimeShader
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import org.intellij.lang.annotations.Language

/**
 * The Ribbon's surface: its two colours along the way, with soft bands of light sliding over them.
 * [phase] moves the light. Tie it to a movement, so a Ribbon at rest costs nothing to draw.
 */
internal class RibbonLight(dark: Boolean) {
    // White text sits on light-theme Ribbons, so less light may fall on them.
    private val shader = RuntimeShader(SOURCE).apply { setFloatUniform("strength", if (dark) 1f else 0.4f) }

    /** The colours run from [from] to [to], both in pixels. */
    fun brush(colors: RibbonColors, size: Size, phase: Float, fromX: Float, fromY: Float, toX: Float, toY: Float): Brush {
        shader.setFloatUniform("size", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
        shader.setFloatUniform("phase", phase)
        shader.setFloatUniform("from", fromX, fromY)
        shader.setFloatUniform("to", toX, toY)
        shader.setColorUniform("start", colors.start.toArgb())
        shader.setColorUniform("end", colors.end.toArgb())
        return ShaderBrush(shader)
    }

    private companion object {
        @Language("AGSL")
        const val SOURCE = """
            uniform float2 size;
            uniform float2 from;
            uniform float2 to;
            uniform float phase;
            uniform float strength;
            layout(color) uniform half4 start;
            layout(color) uniform half4 end;

            half4 main(float2 at) {
                float2 way = to - from;
                float t = clamp(dot(at - from, way) / max(dot(way, way), 1.0), 0.0, 1.0);
                half3 base = mix(start.rgb, end.rgb, half(smoothstep(0.0, 1.0, t)));
                float wave = sin(at.x / size.x * 5.0 + at.y / size.y * 7.0 - phase * 6.2832);
                float soft = sin(at.x / size.x * 3.0 - at.y / size.y * 4.0 + phase * 4.0);
                half shine = half(smoothstep(0.55, 1.0, wave) * 0.30 + smoothstep(0.4, 1.0, soft) * 0.10) * half(strength);
                return half4(mix(base, half3(1.0), shine), 1.0);
            }
        """
    }
}

/** Text that stays readable on top of a Ribbon in either theme. */
internal fun onRibbon(dark: Boolean): Color = if (dark) Dark.background else Color.White
