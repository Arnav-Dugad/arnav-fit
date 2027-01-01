package com.arnavdugad.fit.core.map

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.UiComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.expression.dsl.Feature
import org.maplibre.compose.expression.dsl.const
import org.maplibre.compose.expression.dsl.interpolate
import org.maplibre.compose.expression.dsl.linear
import org.maplibre.compose.expression.value.LineCap
import org.maplibre.compose.expression.value.LineJoin
import org.maplibre.compose.layer.LineLayer
import org.maplibre.compose.map.AndroidRenderMode
import org.maplibre.compose.map.MapState
import org.maplibre.compose.map.MapUiOptions
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.source.GeoJsonData
import org.maplibre.compose.source.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.spatialk.geojson.Position

data class MapPoint(val latitude: Double, val longitude: Double)

@Composable
@UiComposable
fun rememberRouteMapState(
    center: MapPoint,
    route: List<MapPoint>,
    colors: List<Color>,
    dark: Boolean,
    provider: MapProvider = OpenFreeMap,
): MapState = rememberMapState(
    baseStyle = BaseStyle.Uri(provider.style(dark)),
    initialCameraPosition = CameraPosition(Position(center.longitude, center.latitude), zoom = 15.2, pitch = 50.0),
) {
    // A line inside the map itself, so it can never lag behind the camera.
    val source = rememberGeoJsonSource(GeoJsonData.JsonString(lineJson(route))) { lineMetrics = true }
    LineLayer("route", source) {
        cap = const(LineCap.Round)
        join = const(LineJoin.Round)
        width = const(7.dp)
        gradient = interpolate(linear(), Feature.lineProgress(), 0f to const(colors.first()), 1f to const(colors.last()))
    }
}

/**
 * [sampleable] draws the map through a TextureView, which is the only way blur can read it. The
 * alternative, a SurfaceView, is faster but invisible to effects above it.
 */
@Composable
fun RouteMap(state: MapState, sampleable: Boolean, modifier: Modifier = Modifier, insets: PaddingValues = PaddingValues(0.dp)) {
    MaplibreMap(
        modifier = modifier,
        state = state,
        viewportInsets = insets,
        uiOptions = MapUiOptions(MapUiOptions.Standard) {
            renderMode = if (sampleable) AndroidRenderMode.Texture else AndroidRenderMode.Surface
        },
    )
}

internal fun lineJson(route: List<MapPoint>): String = route.joinToString(
    separator = ",",
    prefix = """{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[""",
    postfix = "]}}",
) { "[${it.longitude},${it.latitude}]" }
