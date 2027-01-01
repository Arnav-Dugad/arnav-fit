package com.arnavdugad.fit.core.designsystem

import android.content.res.Resources
import com.arnavdugad.fit.core.model.Metric
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.floor

/** A value ready to be shown: "5.32" and "km". */
data class Amount(val number: String, val unit: String) {
    override fun toString() = "$number $unit"
}

private const val METRES_PER_KM = 1_000.0
private const val METRES_PER_MILE = 1_609.344

/** Where road signs count in miles. */
private val MilesCountries = setOf("US", "GB", "LR", "MM")

fun usesMiles(chosen: Boolean?, locale: Locale = Locale.getDefault()): Boolean = chosen ?: (locale.country in MilesCountries)

/** Android resources and formats for metrics, in one place for screens and widgets. */
class MetricText(private val resources: Resources, private val miles: Boolean) {
    private val whole = NumberFormat.getIntegerInstance()
    private val fine = NumberFormat.getNumberInstance().apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

    fun name(metric: Metric): String = resources.getString(
        when (metric) {
            Metric.Steps -> R.string.metric_steps
            Metric.Distance -> R.string.metric_distance
            Metric.Floors -> R.string.metric_floors
        },
    )

    /** Rounded down: a goal is not reached until it is. */
    fun amount(metric: Metric, value: Double): Amount {
        val count = floor(value).toLong()
        return when (metric) {
            Metric.Steps -> Amount(whole.format(count), resources.getQuantityString(R.plurals.unit_steps, count.toInt()))
            Metric.Floors -> Amount(whole.format(count), resources.getQuantityString(R.plurals.unit_floors, count.toInt()))
            Metric.Distance -> {
                val far = value / if (miles) METRES_PER_MILE else METRES_PER_KM
                Amount(fine.format(floor(far * 100) / 100), resources.getString(if (miles) R.string.unit_miles else R.string.unit_km))
            }
        }
    }
}
