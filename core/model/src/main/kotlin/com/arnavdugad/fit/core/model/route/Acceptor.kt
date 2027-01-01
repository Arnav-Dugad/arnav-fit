package com.arnavdugad.fit.core.model.route

import com.arnavdugad.fit.core.model.Fix
import com.arnavdugad.fit.core.model.distanceM
import kotlin.math.hypot

/** Five standard deviations. Honest noise practically never gets there. */
private const val SURPRISING = 25.0

/** This many refusals that agree with each other mean that the old place was wrong, not the new ones. */
private const val CHANGE_OF_MIND = 6

/** A stretch in which every fix follows from the one before. */
internal class Run {
    val fixes = mutableListOf<Fix>()
    val estimates = mutableListOf<Estimate>()
}

/** Decides fix by fix what to believe. Works the same live and afterwards. */
internal class Acceptor(private val plane: Plane, private val smoother: Smoother, private val movement: Movement) {
    val runs = mutableListOf(Run())
    private val doubtful = mutableListOf<Fix>()

    /** True when [fix], or the doubted ones before it, became part of the route. */
    fun add(fix: Fix): Boolean {
        if (runs.last().fixes.isEmpty()) {
            begin(fix)
            return true
        }
        if (follow(fix)) {
            doubtful.clear()
            return true
        }
        doubtful += fix
        if (doubtful.size > CHANGE_OF_MIND) doubtful.removeAt(0)
        if (doubtful.size < CHANGE_OF_MIND || !doubtful.agree()) return false
        runs += Run()
        begin(doubtful.first())
        doubtful.drop(1).forEach(::follow)
        doubtful.clear()
        return true
    }

    private fun begin(fix: Fix) {
        runs.last().fixes += fix
        runs.last().estimates += smoother.start(fix.seconds, plane.x(fix), plane.y(fix), fix.accuracyM.toDouble())
    }

    private fun follow(fix: Fix): Boolean {
        val run = runs.last()
        val last = run.fixes.last()
        val here = run.estimates.last()
        val guess = smoother.predict(here, fix.seconds)
        val x = plane.x(fix)
        val y = plane.y(fix)
        val jump = hypot(x - here.x, y - here.y) - last.accuracyM - fix.accuracyM
        val tooFast = jump > movement.fastest * (fix.seconds - last.seconds)
        if (tooFast || smoother.surprise(guess, x, y, fix.accuracyM.toDouble()) > SURPRISING) return false
        run.fixes += fix
        run.estimates += smoother.correct(guess, x, y, fix.accuracyM.toDouble())
        return true
    }

    /** True when the doubted fixes make sense as a movement of their own. */
    private fun List<Fix>.agree(): Boolean = zipWithNext().all { (a, b) ->
        distanceM(a, b) - a.accuracyM / 2 - b.accuracyM / 2 <= movement.fastest * (b.seconds - a.seconds)
    }
}
