package com.mareana.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Today's weather for the user's area from Open-Meteo (no API key). Only the approximate (2-decimal) location is sent.
 * Location comes from the last known coarse fix; the result is cached so the wallpaper shows instantly.
 */
object WeatherRepo {
    class Data(val temps: FloatArray, val cur: Float, val code: Int, val isDay: Boolean, val city: String, val day: String,
               val sunrise: Int = 360, val sunset: Int = 1080, val codes: IntArray = IntArray(0))   // sunrise/sunset in minutes after local midnight

    private const val PREFS = "weather_cache"
    @Volatile private var data: Data? = null
    @Volatile private var fetching = false
    @Volatile private var lastTry = 0L
    @Volatile private var place = ""          // real place name (reverse-geocoded), never the time-zone city

    private fun today(): String {
        val c = Calendar.getInstance()
        return "%04d-%02d-%02d".format(Locale.US, c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    /** Latest data for today, or null while nothing is available yet. Triggers a background refresh when stale. */
    fun get(ctx: Context): Data? {
        val app = ctx.applicationContext
        if (data == null) {
            val sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            place = sp.getString("place", "") ?: ""
            data = sp.getString("json", null)?.let { parse(it) }
        }
        val stale = data?.day != today()
        if (!fetching && (stale && System.currentTimeMillis() - lastTry > 60_000L || System.currentTimeMillis() - lastTry > 20 * 60_000L)) refresh(app)
        return data?.takeIf { it.day == today() }
    }

    private fun refresh(ctx: Context) {
        fetching = true; lastTry = System.currentTimeMillis()
        thread(name = "weather") {
            try {
                val (lat, lon) = location(ctx) ?: return@thread
                place = placeName(ctx, lat, lon)
                ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("place", place).apply()
                val url = "https://api.open-meteo.com/v1/forecast?latitude=${"%.2f".format(Locale.US, lat)}&longitude=${"%.2f".format(Locale.US, lon)}" +
                    "&current=temperature_2m,weather_code,is_day&hourly=temperature_2m,weather_code&daily=sunrise,sunset&forecast_days=1&timezone=auto"
                val con = URL(url).openConnection() as HttpURLConnection
                con.connectTimeout = 10_000; con.readTimeout = 10_000
                val body = con.inputStream.bufferedReader().use { it.readText() }
                parse(body)?.let {
                    data = it
                    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("json", body).apply()
                }
            } catch (_: Exception) {
            } finally {
                fetching = false
            }
        }
    }

    private fun parse(json: String): Data? = runCatching {
        val o = JSONObject(json)
        val cur = o.getJSONObject("current")
        val h = o.getJSONObject("hourly")
        val arr = h.getJSONArray("temperature_2m")
        val temps = FloatArray(arr.length()) { arr.getDouble(it).toFloat() }
        val tz = o.optString("timezone", "")
        // the time-zone city is misleading (all of India is "Kolkata"), so use the reverse-geocoded place instead
        val city = place.ifBlank { "Your area" }
        fun mins(key: String, def: Int): Int = runCatching {
            val v = o.getJSONObject("daily").getJSONArray(key).getString(0)     // "2026-12-18T06:15"
            v.substring(11, 13).toInt() * 60 + v.substring(14, 16).toInt()
        }.getOrDefault(def)
        Data(temps, cur.getDouble("temperature_2m").toFloat(), cur.getInt("weather_code"), cur.getInt("is_day") == 1, city,
            h.getJSONArray("time").getString(0).substring(0, 10), mins("sunrise", 360), mins("sunset", 1080),
            h.optJSONArray("weather_code")?.let { a -> IntArray(a.length()) { a.optInt(it, 0) } } ?: IntArray(0))
    }.getOrNull()?.takeIf { it.temps.size >= 24 }

    /** Town / city for the card, looked up on-device with the system Geocoder (coarse coordinates only). */
    private fun placeName(ctx: Context, lat: Double, lon: Double): String = runCatching {
        if (!Geocoder.isPresent()) return@runCatching ""
        @Suppress("DEPRECATION")
        val a = Geocoder(ctx, Locale.getDefault()).getFromLocation(Math.round(lat * 100) / 100.0, Math.round(lon * 100) / 100.0, 1)?.firstOrNull()
        a?.locality ?: a?.subLocality ?: a?.subAdminArea ?: a?.adminArea ?: ""
    }.getOrDefault("")

    /**
     * Where the phone is now. Uses a recent last-known fix when there is one; otherwise asks for one fresh
     * coarse fix (waits up to 15 s on this background thread). The last good position is remembered.
     */
    @SuppressLint("MissingPermission")
    private fun location(ctx: Context): Pair<Double, Double>? {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = lm.getProviders(true)
            var best: Location? = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
            if (best == null || System.currentTimeMillis() - best.time > 3 * 3600_000L) {
                val prov = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER).firstOrNull { it in providers }
                if (prov != null) {
                    val latch = CountDownLatch(1); var got: Location? = null
                    val l = object : LocationListener {
                        override fun onLocationChanged(loc: Location) { got = loc; latch.countDown() }
                        @Deprecated("old API") override fun onStatusChanged(p: String?, st: Int, e: Bundle?) {}
                        override fun onProviderEnabled(p: String) {}
                        override fun onProviderDisabled(p: String) {}
                    }
                    runCatching {
                        @Suppress("DEPRECATION") lm.requestSingleUpdate(prov, l, Looper.getMainLooper())
                        latch.await(15, TimeUnit.SECONDS)
                    }
                    runCatching { lm.removeUpdates(l) }
                    got?.let { best = it }
                }
            }
            best?.let {
                sp.edit().putFloat("lat", it.latitude.toFloat()).putFloat("lon", it.longitude.toFloat()).apply()
                return it.latitude to it.longitude
            }
        }
        return if (sp.contains("lat")) sp.getFloat("lat", 0f).toDouble() to sp.getFloat("lon", 0f).toDouble() else null
    }
}
