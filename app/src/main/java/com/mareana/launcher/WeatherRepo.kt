package com.mareana.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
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

    private fun today(): String {
        val c = Calendar.getInstance()
        return "%04d-%02d-%02d".format(Locale.US, c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    /** Latest data for today, or null while nothing is available yet. Triggers a background refresh when stale. */
    fun get(ctx: Context): Data? {
        val app = ctx.applicationContext
        if (data == null) data = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("json", null)?.let { parse(it) }
        val stale = data?.day != today()
        if (!fetching && (stale && System.currentTimeMillis() - lastTry > 60_000L || System.currentTimeMillis() - lastTry > 20 * 60_000L)) refresh(app)
        return data?.takeIf { it.day == today() }
    }

    private fun refresh(ctx: Context) {
        fetching = true; lastTry = System.currentTimeMillis()
        thread(name = "weather") {
            try {
                val (lat, lon) = location(ctx) ?: return@thread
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
        val city = if (tz.contains('/')) tz.substringAfterLast('/').replace('_', ' ') else "Today"
        fun mins(key: String, def: Int): Int = runCatching {
            val v = o.getJSONObject("daily").getJSONArray(key).getString(0)     // "2026-12-18T06:15"
            v.substring(11, 13).toInt() * 60 + v.substring(14, 16).toInt()
        }.getOrDefault(def)
        Data(temps, cur.getDouble("temperature_2m").toFloat(), cur.getInt("weather_code"), cur.getInt("is_day") == 1, city,
            h.getJSONArray("time").getString(0).substring(0, 10), mins("sunrise", 360), mins("sunset", 1080),
            h.optJSONArray("weather_code")?.let { a -> IntArray(a.length()) { a.optInt(it, 0) } } ?: IntArray(0))
    }.getOrNull()?.takeIf { it.temps.size >= 24 }

    @SuppressLint("MissingPermission")
    private fun location(ctx: Context): Pair<Double, Double>? {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val best = lm.getProviders(true).mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
            if (best != null) {
                sp.edit().putFloat("lat", best.latitude.toFloat()).putFloat("lon", best.longitude.toFloat()).apply()
                return best.latitude to best.longitude
            }
        }
        return if (sp.contains("lat")) sp.getFloat("lat", 0f).toDouble() to sp.getFloat("lon", 0f).toDouble() else null
    }
}
