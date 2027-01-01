package com.arnavdugad.fit.core.designsystem

import android.content.Context
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import android.os.VibratorManager
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Our three springs, in the slots Material reads: fast is snappy, default is fluid, slow is playful. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object FitMotion : MotionScheme {
    /** Controls. */
    fun <T> snappy(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.72f, stiffness = 900f)

    /** Containers and screens. */
    fun <T> fluid(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.86f, stiffness = 300f)

    /** Celebrations and rank changes. */
    fun <T> playful(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.58f, stiffness = 240f)

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snappy()
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = fluid()
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = playful()
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 3_800f)
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 1_600f)
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 800f)
}

/** The app's whole vocabulary of touch. Each one means something; nothing buzzes for decoration. */
class Haptics internal constructor(context: Context) {
    private val vibrator = context.getSystemService(VibratorManager::class.java).defaultVibrator
    private val touch = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)

    private val ticking = make(VibrationEffect.EFFECT_TICK, Beat(Composition.PRIMITIVE_TICK, 0.45f))
    private val settling = make(VibrationEffect.EFFECT_CLICK, Beat(Composition.PRIMITIVE_CLICK, 0.6f))
    private val overtaking = make(
        VibrationEffect.EFFECT_HEAVY_CLICK,
        Beat(Composition.PRIMITIVE_QUICK_RISE, 0.7f), Beat(Composition.PRIMITIVE_CLICK, 1f, 20),
    )
    private val winning = make(
        VibrationEffect.EFFECT_DOUBLE_CLICK,
        Beat(Composition.PRIMITIVE_SLOW_RISE, 0.6f), Beat(Composition.PRIMITIVE_CLICK, 1f), Beat(Composition.PRIMITIVE_CLICK, 0.7f, 90),
        Beat(Composition.PRIMITIVE_CLICK, 1f, 90),
    )

    /** One step along a scale: a day on a chart, an hour on the track. */
    fun tick() = play(ticking)

    /** Something landed where it belongs. */
    fun settle() = play(settling)

    /** You passed someone, or someone passed you. */
    fun overtake() = play(overtaking)

    /** A duel, a record, a goal. */
    fun win() = play(winning)

    private fun play(effect: VibrationEffect) = vibrator.vibrate(effect, touch)

    private class Beat(val primitive: Int, val strength: Float, val waitMs: Int = 0)

    @Suppress("SpreadOperator") // Four effects, made once.
    private fun make(fallback: Int, vararg beats: Beat): VibrationEffect {
        val primitives = beats.map { it.primitive }.toIntArray()
        if (!vibrator.areAllPrimitivesSupported(*primitives)) return VibrationEffect.createPredefined(fallback)
        return VibrationEffect.startComposition().apply { beats.forEach { addPrimitive(it.primitive, it.strength, it.waitMs) } }.compose()
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val context = LocalContext.current.applicationContext
    return remember { Haptics(context) }
}
