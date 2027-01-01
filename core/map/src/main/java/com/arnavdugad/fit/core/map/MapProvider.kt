package com.arnavdugad.fit.core.map

/**
 * Where tiles and styles come from. Nothing else in the app names a map service, so a second
 * provider is one more value here and a configuration change.
 */
interface MapProvider {
    fun style(dark: Boolean): String
}

/** Free, no key, no uptime guarantee. Attribution comes with the tiles and must stay visible. */
object OpenFreeMap : MapProvider {
    override fun style(dark: Boolean) = "https://tiles.openfreemap.org/styles/" + if (dark) "dark" else "positron"
}
