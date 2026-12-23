package com.rafyvitto.phoneplus.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds

@Immutable
data class NearbyPlace(
    val id: String,
    val name: String,
    val phone: String,
    val category: String?,
    val address: String?,
    val lat: Double,
    val lon: Double,
    val distanceMeters: Float,
)

sealed interface NearbyResult {
    data class Places(val places: List<NearbyPlace>) : NearbyResult
    data object NoLocation : NearbyResult
    data object NoPermission : NearbyResult
    data class Error(val message: String) : NearbyResult
}

/** Pure helpers for the OpenStreetMap (Overpass) places search, JVM unit-testable. */
object NearbyPlacesMath {
    const val RADIUS_M = 4_000
    const val MIN_QUERY = 3
    /** Main public Overpass server, then community mirrors when it's busy or broken. */
    val OVERPASS_URLS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.private.coffee/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter",
    )
    const val ATTRIBUTION_URL = "https://www.openstreetmap.org/copyright"

    /**
     * Keeps letters, digits, spaces, apostrophes, hyphens and ampersands, so the text can go into an
     * Overpass regex without escaping. Returns null if fewer than [MIN_QUERY] characters are left.
     */
    fun cleanQuery(raw: String): String? {
        val kept = raw.filter { it.isLetterOrDigit() || it == ' ' || it == '\'' || it == '-' || it == '&' }
            .trim()
            .replace(Regex("\\s+"), " ")
        return kept.takeIf { it.length >= MIN_QUERY }
    }

    /** Rounds to 2 decimals (~1 km), so OpenStreetMap never gets your exact position. */
    fun roundCoordinate(value: Double): Double = (value * 100).roundToInt() / 100.0

    /**
     * Places with a phone number whose name, brand or type matches the query, around a point.
     * Collects everything with a phone number nearby once (set `.p`), then filters that small set by
     * regex. Running the regex scans over the whole area instead times out on busy servers.
     */
    fun buildQuery(query: String, lat: Double, lon: Double, radius: Int = RADIUS_M, limit: Int = 40): String {
        val around = "(around:$radius,${fmt(lat)},${fmt(lon)})"
        val keys = listOf("name", "brand", "amenity", "shop", "cuisine")
        return buildString {
            append("[out:json][timeout:20];\n(\n")
            append("  nwr[\"phone\"]$around;\n")
            append("  nwr[\"contact:phone\"]$around;\n")
            append(")->.p;\n(\n")
            keys.forEach { append("  nwr.p[\"$it\"~\"$query\",i];\n") }
            append(");\nout center tags $limit;")
        }
    }

    private fun fmt(v: Double) = String.format(Locale.US, "%.2f", v)

    /** First number from a tag that may hold several ("+1 555 0100; +1 555 0101"). */
    fun firstPhone(raw: String?): String? =
        raw?.split(';', ',', '/')?.map { it.trim() }?.firstOrNull { p -> p.count { it.isDigit() } >= 3 }

    fun address(tags: Map<String, String>): String? {
        val street = listOfNotNull(tags["addr:housenumber"], tags["addr:street"]).joinToString(" ").ifBlank { null }
        val place = tags["addr:city"] ?: tags["addr:suburb"] ?: tags["addr:place"]
        return listOfNotNull(street, place).joinToString(", ").ifBlank { null }
    }

    /** "fast_food" -> "Fast food", from the most descriptive tag present. */
    fun category(tags: Map<String, String>): String? {
        val raw = listOf("amenity", "shop", "healthcare", "office", "craft", "tourism", "leisure")
            .firstNotNullOfOrNull { tags[it] }
            ?.takeIf { it != "yes" }
            ?: return null
        return raw.substringBefore(';').replace('_', ' ').replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }

    fun formatDistance(meters: Float): String = when {
        meters < 950 -> "${((meters / 10).roundToInt() * 10).coerceAtLeast(10)} m"
        meters < 9_950 -> String.format(Locale.getDefault(), "%.1f km", meters / 1000)
        else -> "${(meters / 1000).roundToInt()} km"
    }
}

/**
 * Opt-in "nearby places" search on OpenStreetMap data (public Overpass API servers, free, no key).
 * Only the search text and a location rounded to ~1 km are sent; results are cached for the session.
 */
class NearbyPlacesRepository(private val context: Context) {

    private val cache = object : LinkedHashMap<String, List<NearbyPlace>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<NearbyPlace>>?) = size > 20
    }
    private var lastLocation: Location? = null

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    suspend fun search(rawQuery: String): NearbyResult {
        val query = NearbyPlacesMath.cleanQuery(rawQuery) ?: return NearbyResult.Places(emptyList())
        if (!hasLocationPermission()) return NearbyResult.NoPermission
        val here = currentLocation() ?: return NearbyResult.NoLocation
        val lat = NearbyPlacesMath.roundCoordinate(here.latitude)
        val lon = NearbyPlacesMath.roundCoordinate(here.longitude)
        val key = "${query.lowercase(Locale.ROOT)}|$lat|$lon"
        synchronized(cache) { cache[key] }?.let { return NearbyResult.Places(it) }

        return withContext(Dispatchers.IO) {
            runCatching {
                val json = postWithFallback(NearbyPlacesMath.buildQuery(query, lat, lon))
                parse(json, here).also { synchronized(cache) { cache[key] = it } }
            }.fold(
                onSuccess = { NearbyResult.Places(it) },
                onFailure = { NearbyResult.Error(it.message ?: "Couldn't reach OpenStreetMap") },
            )
        }
    }

    private class BusyException : Exception("OpenStreetMap is busy. Try again in a moment.")

    /** Tries each server in turn when one is busy or unreachable. */
    private fun postWithFallback(query: String): String {
        var last: Exception? = null
        for (url in NearbyPlacesMath.OVERPASS_URLS) {
            try {
                return post(url, query)
            } catch (e: BusyException) {
                last = e
            } catch (e: java.io.IOException) {
                last = e
            } catch (e: org.json.JSONException) {
                last = e
            }
        }
        throw last ?: BusyException()
    }

    private fun post(url: String, query: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
            setRequestProperty("User-Agent", "PhoneMaterialPlus (+https://github.com/rafyvitto/PhoneMaterialPlus)")
        }
        try {
            conn.outputStream.use { it.write(("data=" + URLEncoder.encode(query, "UTF-8")).toByteArray()) }
            when (val code = conn.responseCode) {
                in 200..299 -> {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    // Broken or overloaded servers answer 200 with an HTML error page, or JSON with a
                    // "runtime error" remark and no results: treat both as busy and try the next one.
                    if (!body.trimStart().startsWith("{")) throw BusyException()
                    val json = JSONObject(body)
                    val empty = (json.optJSONArray("elements")?.length() ?: 0) == 0
                    if (empty && json.optString("remark").contains("error", ignoreCase = true)) throw BusyException()
                    return body
                }
                429, 502, 503, 504 -> throw BusyException()
                else -> error("OpenStreetMap search failed ($code)")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(json: String, here: Location): List<NearbyPlace> {
        val elements = JSONObject(json).optJSONArray("elements") ?: return emptyList()
        val places = ArrayList<NearbyPlace>()
        for (i in 0 until elements.length()) {
            val e = elements.getJSONObject(i)
            val tagsJson = e.optJSONObject("tags") ?: continue
            val tags = tagsJson.keys().asSequence().associateWith { tagsJson.optString(it) }
            val name = tags["name"]?.takeIf { it.isNotBlank() } ?: continue
            val phone = NearbyPlacesMath.firstPhone(tags["phone"] ?: tags["contact:phone"]) ?: continue
            val center = e.optJSONObject("center")
            val lat = center?.optDouble("lat") ?: e.optDouble("lat")
            val lon = center?.optDouble("lon") ?: e.optDouble("lon")
            if (lat.isNaN() || lon.isNaN()) continue
            val dist = FloatArray(1)
            Location.distanceBetween(here.latitude, here.longitude, lat, lon, dist)
            places += NearbyPlace(
                id = "${e.optString("type")}/${e.optLong("id")}",
                name = name,
                phone = phone,
                category = NearbyPlacesMath.category(tags),
                address = NearbyPlacesMath.address(tags),
                lat = lat,
                lon = lon,
                distanceMeters = dist[0],
            )
        }
        return places
            .distinctBy { it.name.lowercase(Locale.ROOT) + "|" + it.phone.filter(Char::isDigit) }
            .sortedBy { it.distanceMeters }
            .take(20)
    }

    /** Last known position if it's recent, otherwise a fresh (approximate) fix. No Google services needed. */
    @SuppressLint("MissingPermission") // checked by hasLocationPermission() before every call
    private suspend fun currentLocation(): Location? {
        val now = System.currentTimeMillis()
        lastLocation?.takeIf { now - it.time < 10 * 60_000 }?.let { return it }
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }.filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

        val known = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        if (known != null && now - known.time < 30 * 60_000) return known.also { lastLocation = it }

        val provider = providers.firstOrNull { it != LocationManager.PASSIVE_PROVIDER } ?: return known
        val fresh = withTimeoutOrNull(8.seconds) {
            suspendCancellableCoroutine<Location?> { cont ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    lm.getCurrentLocation(provider, signal, context.mainExecutor) { cont.resume(it) }
                } else {
                    val listener = android.location.LocationListener { cont.resume(it) }
                    cont.invokeOnCancellation { lm.removeUpdates(listener) }
                    @Suppress("DEPRECATION")
                    lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                }
            }
        }
        return (fresh ?: known)?.also { lastLocation = it }
    }
}
