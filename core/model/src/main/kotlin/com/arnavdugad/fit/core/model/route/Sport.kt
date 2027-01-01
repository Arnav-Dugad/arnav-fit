package com.arnavdugad.fit.core.model.route

/** Everything that is measured with GPS. [id] is stored, so it never changes. */
enum class Sport(val id: String, val movement: Movement, val onFoot: Boolean = true) {
    Walk("walk", Movement.Walk),
    Run("run", Movement.Run),
    TrailRun("trail_run", Movement.Run),
    Hike("hike", Movement.Walk),
    Ride("ride", Movement.Ride, onFoot = false),
    ;

    companion object {
        /** An unknown name can only come from a newer version of the app. */
        fun of(id: String?): Sport = entries.find { it.id == id } ?: Walk
    }
}
