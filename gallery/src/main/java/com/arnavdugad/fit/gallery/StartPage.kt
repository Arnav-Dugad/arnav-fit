package com.arnavdugad.fit.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arnavdugad.fit.core.designsystem.LocalDark
import com.arnavdugad.fit.core.designsystem.LocalRibbon
import com.arnavdugad.fit.core.designsystem.MainButton
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.RollingNumber
import com.arnavdugad.fit.core.designsystem.Squircle
import com.arnavdugad.fit.core.designsystem.StartRun
import com.arnavdugad.fit.core.designsystem.StartState
import com.arnavdugad.fit.core.designsystem.glass
import com.arnavdugad.fit.core.map.MapPoint
import com.arnavdugad.fit.core.map.RouteMap
import com.arnavdugad.fit.core.map.rememberRouteMapState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay

// A public landmark, and nobody's home.
private val Centre = MapPoint(51.5033, -0.1196)
private val Route = listOf(
    Centre, MapPoint(51.5010, -0.1188), MapPoint(51.5007, -0.1246), MapPoint(51.5052, -0.1228),
    MapPoint(51.5079, -0.1215), MapPoint(51.5104, -0.1170), MapPoint(51.5111, -0.1085), MapPoint(51.5080, -0.1072), MapPoint(51.5066, -0.1160),
)
private const val METRES_PER_SECOND = 2.9f

@Composable
fun StartPage(run: StartState) {
    val behind = rememberHazeState()
    Box(Modifier.fillMaxSize()) {
        GalleryPage("Start", "Tap the button. Go back at any point and it folds up again.", rememberScrollState()) {
            Text(
                "The button, the countdown and the map are one shape that never cuts. A tap outside calls the countdown off.",
                Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyLarge,
            )
            Quiet("This is a demo. It does not use your location, and nothing is recorded.", Modifier.padding(horizontal = 4.dp))
        }
        StartRun(
            "Start a run", lift = 168.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            map = { DemoMap(behind) }, panel = { stop -> RunPanel(behind, stop) }, state = run,
        )
    }
}

@Composable
private fun DemoMap(behind: HazeState) {
    val ribbon = LocalRibbon.current
    val map = rememberRouteMapState(Centre, Route, listOf(ribbon.start, ribbon.end), LocalDark.current)
    RouteMap(map, sampleable = true, Modifier.fillMaxSize().hazeSource(behind), PaddingValues(bottom = 260.dp))
}

@Composable
private fun BoxScope.RunPanel(behind: HazeState, stop: () -> Unit) {
    var seconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            seconds++
        }
    }
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(12.dp)
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .glass(behind, Squircle(40.dp))
            .padding(22.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            RollingNumber("%d:%02d".format(seconds / 60, seconds % 60), Modifier.alignByBaseline(), color = colors.onSurface)
            Row(Modifier.alignByBaseline(), Arrangement.spacedBy(4.dp)) {
                RollingNumber("%.2f".format(seconds * METRES_PER_SECOND / 1000), Modifier.alignByBaseline(), MaterialTheme.typography.titleLarge, colors.onSurface)
                Text("km", Modifier.alignByBaseline(), colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
        MainButton("Finish", stop)
    }
}
