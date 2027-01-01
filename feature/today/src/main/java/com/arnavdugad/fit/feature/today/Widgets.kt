package com.arnavdugad.fit.feature.today

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.os.BundleCompat
import com.arnavdugad.fit.core.data.Choices
import com.arnavdugad.fit.core.data.DayRepository
import com.arnavdugad.fit.core.data.Settings
import com.arnavdugad.fit.core.data.TodayRepository
import com.arnavdugad.fit.core.designsystem.Pictures
import com.arnavdugad.fit.core.model.Metric
import com.arnavdugad.fit.core.model.Today
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

internal enum class Widget(val provider: Class<out FitWidget>, val title: Int, val hint: Int, val preview: DpSize) {
    Race(RaceWidget::class.java, R.string.widget_race, R.string.widget_race_hint, DpSize(340.dp, 170.dp)),
    Streak(StreakWidget::class.java, R.string.widget_streak, R.string.widget_streak_hint, DpSize(340.dp, 96.dp)),
}

/**
 * The widgets on the home screen. Each is one picture in the app's own look, in a light and a dark
 * copy, so the phone can change between them by itself.
 */
@Singleton
class Widgets @Inject constructor(
    @ApplicationContext private val context: Context,
    private val today: TodayRepository,
    private val days: DayRepository,
    private val settings: Settings,
) {
    private val manager = AppWidgetManager.getInstance(context)
    private val oneAtATime = Mutex()

    private fun ids(widget: Widget) = manager.getAppWidgetIds(ComponentName(context, widget.provider))

    private val isUsed get() = Widget.entries.any { ids(it).isNotEmpty() }

    internal val canPin get() = manager.isRequestPinAppWidgetSupported

    internal fun pin(widget: Widget) = manager.requestPinAppWidget(ComponentName(context, widget.provider), null, null)

    /** Keeps them in step while the app is open, and once more when it closes. */
    suspend fun follow() {
        try {
            combine(today.today(), settings.choices, ::Pair).conflate().collect {
                draw()
                delay(PAUSE_MS)
            }
        } finally {
            withContext(NonCancellable) { draw() }
        }
    }

    /** Reads new steps first. Without access in the background the old ones stay, with their time. */
    internal suspend fun refresh() {
        if (days.isAllowedInBackground()) days.refresh(Metric.Steps, Instant.now(), ZoneId.systemDefault())
        draw()
    }

    internal suspend fun draw(): Unit = oneAtATime.withLock {
        if (!isUsed) return
        withContext(Dispatchers.Default) {
            val now = today.lastRead()
            val choices = settings.choices.first()
            for (widget in Widget.entries) for (id in ids(widget)) manager.updateAppWidget(id, views(widget, sizes(id, widget), now, choices))
        }
    }

    private fun sizes(id: Int, widget: Widget): List<SizeF> =
        BundleCompat.getParcelableArrayList(manager.getAppWidgetOptions(id), AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
            ?.distinct()?.take(MOST_SIZES)?.takeIf { it.isNotEmpty() } ?: listOf(SizeF(widget.preview.width.value, widget.preview.height.value))

    private fun views(widget: Widget, sizes: List<SizeF>, now: Today?, choices: Choices): RemoteViews {
        val art = WidgetArt(context, now, choices)
        return RemoteViews(
            sizes.associateWith { size ->
                RemoteViews(context.packageName, R.layout.widget).apply {
                    fun picture(dark: Boolean) = Icon.createWithBitmap(art.picture(widget, DpSize(size.width.dp, size.height.dp), dark))
                    setIcon(R.id.widget_picture, "setImageIcon", picture(dark = false), picture(dark = true))
                    setContentDescription(android.R.id.background, art.words(widget))
                    setOnClickPendingIntent(android.R.id.background, open())
                }
            },
        )
    }

    /** How a widget looks right now, for the page where it can be added. */
    internal suspend fun preview(widget: Widget, dark: Boolean): Bitmap = withContext(Dispatchers.Default) {
        WidgetArt(context, today.lastRead(), settings.choices.first()).picture(widget, widget.preview, dark)
    }

    /** What Android shows in its own list of widgets: the real thing instead of a drawing. Android allows this only now and then. */
    internal suspend fun offer() = withContext(Dispatchers.Default) {
        val now = today.lastRead() ?: return@withContext
        val choices = settings.choices.first()
        for (widget in Widget.entries) {
            val size = SizeF(widget.preview.width.value, widget.preview.height.value)
            val views = views(widget, listOf(size), now, choices)
            manager.setWidgetPreview(ComponentName(context, widget.provider), AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN, views)
        }
    }

    private fun open(): PendingIntent {
        val app = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName))
        return PendingIntent.getActivity(context, 0, app, PendingIntent.FLAG_IMMUTABLE)
    }

    private companion object {
        const val PAUSE_MS = 15_000L

        /** Upright and sideways. A foldable has two more. */
        const val MOST_SIZES = 4
    }
}

/** Android calls these every half hour, and when a widget is added or changes its size. */
@AndroidEntryPoint
abstract class FitWidget : AppWidgetProvider() {
    @Inject lateinit var widgets: Widgets

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = work { widgets.refresh() }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = work { widgets.draw() }

    private fun work(block: suspend () -> Unit) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                // Android stops a receiver after ten seconds.
                withTimeoutOrNull(MOST_MS) { block() }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val MOST_MS = 8_000L
    }
}

@AndroidEntryPoint
class RaceWidget : FitWidget()

@AndroidEntryPoint
class StreakWidget : FitWidget()
