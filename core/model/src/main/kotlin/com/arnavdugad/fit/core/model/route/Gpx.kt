package com.arnavdugad.fit.core.model.route

import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import java.io.InputStream
import java.io.StringReader
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import java.util.Locale
import javax.xml.parsers.SAXParserFactory

data class GpxPoint(val latitude: Double, val longitude: Double, val altitudeM: Double?, val time: Instant?)

/** A track from another app. [parts] are kept apart, because a pause may lie between them. */
data class Gpx(val name: String?, val parts: List<List<GpxPoint>>)

private const val MOST_POINTS = 500_000

/** Null if the file is not GPX or has no track in it. The file comes from outside, so nothing in it is trusted. */
fun readGpx(file: InputStream): Gpx? {
    val reader = GpxReader()
    try {
        SAXParserFactory.newInstance().newSAXParser().parse(file, reader)
    } catch (_: SAXException) {
        return null
    }
    val parts = reader.parts.filter { it.isNotEmpty() }
    return if (parts.isEmpty()) null else Gpx(reader.name?.trim()?.takeIf { it.isNotEmpty() }, parts)
}

private class GpxReader : DefaultHandler() {
    var name: String? = null
    val parts = mutableListOf<MutableList<GpxPoint>>()
    private val text = StringBuilder()
    private var place: Place? = null
    private var altitude: Double? = null
    private var time: Instant? = null
    private var inTrack = false
    private var count = 0

    /** A file must not be able to make the phone open other files or addresses. */
    override fun resolveEntity(publicId: String?, systemId: String?) = InputSource(StringReader(""))

    override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
        text.clear()
        when (qName.tag) {
            "trk", "rte" -> {
                inTrack = true
                if (qName.tag == "rte") parts += mutableListOf<GpxPoint>()
            }
            "trkseg" -> parts += mutableListOf<GpxPoint>()
            "trkpt", "rtept" -> {
                val latitude = attributes.getValue("lat")?.toDoubleOrNull()
                val longitude = attributes.getValue("lon")?.toDoubleOrNull()
                place = if (latitude != null && longitude != null) Place(latitude, longitude).takeIf(Place::isOnEarth) else null
                altitude = null
                time = null
            }
        }
    }

    override fun characters(chars: CharArray, start: Int, length: Int) {
        if (text.length < 1_000) text.append(chars, start, length)
    }

    override fun endElement(uri: String?, localName: String?, qName: String) {
        when (qName.tag) {
            "name" -> if (inTrack && place == null && name == null) name = text.toString()
            "ele" -> altitude = text.toString().trim().toDoubleOrNull()?.takeIf { it.isFinite() }
            "time" -> time = parseTime(text.toString().trim())
            "trkpt", "rtept" -> {
                place?.let { parts.lastOrNull()?.add(GpxPoint(it.latitude, it.longitude, altitude, time)) }
                place = null
                if (++count > MOST_POINTS) throw SAXException("Too many points")
            }
        }
    }

    private fun parseTime(text: String): Instant? = try {
        OffsetDateTime.parse(text).toInstant()
    } catch (_: DateTimeParseException) {
        null
    }

    private val String.tag get() = substringAfter(':')
}

/** Written by hand, because the format is ten lines and a library would be larger than this file. */
fun writeGpx(gpx: Gpx, creator: String, out: Appendable) {
    out.append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
    out.append("""<gpx version="1.1" creator="${creator.escaped}" xmlns="http://www.topografix.com/GPX/1/1">""").append("\n<trk>")
    gpx.name?.let { out.append("<name>${it.escaped}</name>") }
    out.append('\n')
    for (part in gpx.parts) {
        out.append("<trkseg>\n")
        for (point in part) {
            out.append(String.format(Locale.ROOT, "<trkpt lat=\"%.7f\" lon=\"%.7f\">", point.latitude, point.longitude))
            point.altitudeM?.let { out.append(String.format(Locale.ROOT, "<ele>%.1f</ele>", it)) }
            point.time?.let { out.append("<time>$it</time>") }
            out.append("</trkpt>\n")
        }
        out.append("</trkseg>\n")
    }
    out.append("</trk>\n</gpx>\n")
}

/** Also drops control characters, which XML does not allow at all. */
private val String.escaped: String
    get() = buildString {
        for (char in this@escaped) {
            when {
                char == '&' -> append("&amp;")
                char == '<' -> append("&lt;")
                char == '>' -> append("&gt;")
                char == '"' -> append("&quot;")
                char >= ' ' || char == '\n' || char == '\t' -> append(char)
            }
        }
    }
