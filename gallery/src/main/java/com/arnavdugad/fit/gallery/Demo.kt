package com.arnavdugad.fit.gallery

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import com.arnavdugad.fit.core.designsystem.FitMotion
import com.arnavdugad.fit.core.designsystem.RibbonKind
import com.arnavdugad.fit.core.model.RaceDay
import java.text.NumberFormat
import kotlin.math.exp
import kotlin.math.roundToInt

/** Steps at the finish line of the course. */
private const val FINISH = 10_000f

/** The demo day stops at 17:40. */
private const val NOW_HOURS = 17.667f
private const val MOMENTS = 107

const val ME = 0

/** When a walk was, in hours, and how many steps it had. */
private class Walk(val hour: Float, val steps: Int)

private class Person(val name: String, val longName: String, val ribbon: RibbonKind, vararg val walks: Walk)

// Nobody real. The data exists only in this gallery.
private val People = listOf(
    Person("You", "You", RibbonKind.Mint, Walk(8.2f, 2_600), Walk(12.6f, 2_100), Walk(16.4f, 3_712)),
    Person("Mia Berg", "Maximiliane Bergengruen-Hohenfeld", RibbonKind.Sun, Walk(9f, 3_000), Walk(11f, 3_500), Walk(15f, 2_700)),
    Person("Ravi Kumar", "Raviprakash Kumaraswamy Venkataraman", RibbonKind.Coral, Walk(7f, 4_200), Walk(13f, 1_800), Walk(16.5f, 1_900)),
    Person("Zoë Laurent", "Zoë Laurent", RibbonKind.Violet, Walk(10f, 1_500), Walk(14f, 4_300), Walk(16f, 900)),
    Person("Tom Adeyemi", "Oluwatomisin Adeyemi-Ogunleye", RibbonKind.Cobalt, Walk(8.8f, 2_400), Walk(12f, 900), Walk(15f, 1_800)),
    Person("Lina Haddad", "Lina Haddad", RibbonKind.Ember, Walk(7.5f, 1_200), Walk(16.8f, 2_700)),
)

private fun day(): RaceDay = RaceDay(
    People.map { person ->
        fun total(hour: Float) = person.walks.sumOf { (it.steps / (1f + exp((it.hour - hour) / 0.14f))).toDouble() }.toFloat()
        val scale = person.walks.sumOf { it.steps } / total(NOW_HOURS)
        FloatArray(MOMENTS) { total(NOW_HOURS * it / (MOMENTS - 1)) * scale / FINISH }.also { it[0] = 0f }
    },
)

/** Everything the gallery plays with, kept above the pages so the frame check can drive it too. */
@Stable
class Demo {
    val day = day()

    /** 0 is midnight and 1 is now. */
    val time = Animatable(0f)
    private val passes = day.overtakes(ME)

    fun name(person: Int, long: Boolean) = People[person].let { if (long) it.longName else it.name }
    fun ribbon(person: Int) = People[person].ribbon

    /** Steps at the nearest ten minutes, so lists change a few times a second and not every frame. */
    fun steps(person: Int, time: Float): Int = (day.place(person, snap(time)) * FINISH).roundToInt()
    fun snap(time: Float): Float = (time.coerceIn(0f, 1f) * (MOMENTS - 1)).roundToInt() / (MOMENTS - 1f)

    fun clock(time: Float): String {
        val minutes = (snap(time) * NOW_HOURS * 60).roundToInt()
        return "%d:%02d".format(minutes / 60, minutes % 60)
    }

    suspend fun playDay() {
        time.snapTo(0f)
        time.animateTo(1f, tween(DAY_MS, easing = LinearEasing))
    }

    suspend fun nextOvertake() {
        val next = passes.firstOrNull { it.time > time.value + 0.005f && time.value < 0.995f } ?: passes.first()
        time.animateTo((next.time - 0.03f).coerceAtLeast(0f), FitMotion.fluid())
        time.animateTo((next.time + 0.02f).coerceAtMost(1f), tween(PASS_MS, easing = LinearOutSlowInEasing))
    }

    suspend fun toNow() {
        time.animateTo(1f, FitMotion.fluid())
    }

    private companion object {
        const val DAY_MS = 8_000
        const val PASS_MS = 1_500
    }
}

fun Int.grouped(): String = NumberFormat.getIntegerInstance().format(this)
