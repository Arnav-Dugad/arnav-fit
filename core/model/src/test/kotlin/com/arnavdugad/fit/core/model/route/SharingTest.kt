package com.arnavdugad.fit.core.model.route

import com.arnavdugad.fit.core.model.distanceM
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.random.Random

class SharingTest {
    private val line = (0..1_000).map { Place(48.0, 10.0 + it * 0.0001) } // About 7.4 m apart.
    private fun Place.to(other: Place) = distanceM(latitude, longitude, other.latitude, other.longitude)

    @Test
    fun `encoding matches the published example and survives a round trip`() {
        val example = listOf(Place(38.5, -120.2), Place(40.7, -120.95), Place(43.252, -126.453))
        assertEquals("_p~iF~ps|U_ulLnnqC_mqNvxq`@", encode(example))
        assertEquals(example, decode("_p~iF~ps|U_ulLnnqC_mqNvxq`@"))
        assertEquals(emptyList<Place>(), decode(""))
    }

    @Test
    fun `damaged text is refused`() {
        listOf("_p~iF", "_p~iF~ps|", "\u0001\u0002", "~~~~~~~~~~~~", "é").forEach { assertNull(it, decode(it)) }
    }

    @Test
    fun `simplifying keeps the shape and the ends`() {
        val corner = line + (1..500).map { Place(48.0 + it * 0.0001, line.last().longitude) }
        assertEquals(listOf(corner.first(), line.last(), corner.last()), simplify(corner, 2.0))
        assertEquals(100_000, List(100_000) { Place(48.0 + it * 1e-5, 10.0 + (it % 2) * 0.001) }.let { simplify(it, 1.0).size })
    }

    @Test
    fun `nothing inside a zone leaves the phone`() {
        val zone = PrivacyZone(line[500], 300.0)
        val parts = trim(line, listOf(zone))
        assertEquals(2, parts.size)
        assertTrue(parts.flatten().none { it in zone })
        assertEquals(line.first(), parts.first().first())
        assertTrue(trim(line, listOf(PrivacyZone(line[500], 9_000.0))).isEmpty())
        assertEquals(listOf(line), trim(line, emptyList()))
    }

    @Test
    fun `a zone between two distant points still cuts`() {
        val parts = trim(listOf(line[0], line[1], line[998], line[999]), listOf(PrivacyZone(line[500], 200.0)))
        assertEquals(listOf(listOf(line[0], line[1]), listOf(line[998], line[999])), parts)
    }

    @Test
    fun `home is always well inside its zone and never in the middle on purpose`() {
        val home = Place(48.0, 10.0)
        val zones = (1..500).map { PrivacyZone.around(home, 300.0, Random(it)) }
        assertTrue(zones.all { it.center.to(home) <= 200.5 })
        assertTrue("centres are spread out", zones.count { it.center.to(home) > 100 } > 300)
        assertEquals(PrivacyZone.SMALLEST_M, PrivacyZone.around(home, 5.0, Random(1)).radiusM, 0.0)
    }

    @Test
    fun `gpx survives a round trip`() {
        val time = Instant.parse("2027-01-01T10:00:00Z")
        val first = listOf(GpxPoint(48.1234567, 10.5, 312.4, time), GpxPoint(48.2, 10.6, null, null))
        val gpx = Gpx("Lake & \"hills\" <3", listOf(first, listOf(GpxPoint(-1.0, -2.0, 0.0, time))))
        assertEquals(gpx, readGpx(buildString { writeGpx(gpx, "Test", this) }.byteInputStream()))
    }

    @Test
    fun `strange files are refused and can never open another file`() {
        listOf("", "hello", "<gpx></gpx>", "<gpx><trk><trkseg><trkpt lat=\"1\"").forEach { assertNull(it, readGpx(it.byteInputStream())) }
        val secret = java.io.File.createTempFile("secret", ".txt").apply { writeText("SECRET"); deleteOnExit() }
        val attack = """<?xml version="1.0"?><!DOCTYPE gpx [<!ENTITY x SYSTEM "${secret.toURI()}">]>
            <gpx><trk><name>a&x;b</name><trkseg><trkpt lat="1" lon="2"/><trkpt lat="999" lon="2"/></trkseg></trk></gpx>"""
        val read = readGpx(attack.byteInputStream())!!
        assertEquals("ab", read.name)
        assertEquals(1, read.parts.single().size)
    }
}
