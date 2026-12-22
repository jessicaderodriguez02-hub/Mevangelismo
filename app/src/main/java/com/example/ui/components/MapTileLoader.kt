package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh

/**
 * Proyección Web Mercator (EPSG:3857) exacta para ubicar mosaicos y marcadores de mapa.
 */
object MapProjection {
    const val TILE_SIZE = 256.0
    const val MIN_ZOOM = 10
    const val MAX_ZOOM = 17

    fun lngToWorldX(lng: Double, zoom: Double): Double {
        return ((lng + 180.0) / 360.0) * TILE_SIZE * 2.0.pow(zoom)
    }

    fun latToWorldY(lat: Double, zoom: Double): Double {
        val clamped = lat.coerceIn(-85.0511, 85.0511)
        val rad = clamped * PI / 180.0
        val mercator = ln((1.0 + sin(rad)) / (1.0 - sin(rad))) / (4.0 * PI)
        return (0.5 - mercator) * TILE_SIZE * 2.0.pow(zoom)
    }

    fun worldXToLng(worldX: Double, zoom: Double): Double {
        val lng = (worldX / (TILE_SIZE * 2.0.pow(zoom))) * 360.0 - 180.0
        return lng.coerceIn(-180.0, 180.0)
    }

    fun worldYToLat(worldY: Double, zoom: Double): Double {
        val n = PI - 2.0 * PI * worldY / (TILE_SIZE * 2.0.pow(zoom))
        return (180.0 / PI * atan(sinh(n))).coerceIn(-85.0511, 85.0511)
    }
}

/**
 * Descarga y cachea (memoria + disco en cacheDir) mosaicos de mapa sin API key
 * con respaldo automático entre Esri World Street Map y OpenStreetMap.
 */
object MapTileLoader {
    private const val CACHE_DIR_NAME = "map_tiles_v2"
    private const val LEGACY_CACHE_DIR_NAME = "map_tiles"
    @Volatile
    private var clearedLegacyCache = false

    private val memoryCache = object : LruCache<String, Bitmap>(96) {}

    private fun tileProviders(z: Int, x: Int, y: Int): List<Pair<String, String>> = listOf(
        "esri" to "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/$z/$y/$x",
        "osm" to "https://tile.openstreetmap.org/$z/$x/$y.png"
    )

    fun getCachedBitmap(z: Int, x: Int, y: Int): Bitmap? {
        return memoryCache.get("$z/$x/$y")
    }

    suspend fun loadTile(context: Context, z: Int, x: Int, y: Int): Bitmap? {
        val key = "$z/$x/$y"
        memoryCache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            if (!clearedLegacyCache) {
                clearedLegacyCache = true
                runCatching {
                    val legacyDir = File(context.cacheDir, LEGACY_CACHE_DIR_NAME)
                    if (legacyDir.exists()) {
                        legacyDir.deleteRecursively()
                    }
                }
            }

            val cacheFile = File(context.cacheDir, "$CACHE_DIR_NAME/${z}_${x}_${y}.png")
            if (cacheFile.exists() && cacheFile.length() > 128L) {
                runCatching {
                    BitmapFactory.decodeFile(cacheFile.absolutePath)
                }.getOrNull()?.let { bmp ->
                    memoryCache.put(key, bmp)
                    return@withContext bmp
                }
            }

            for ((_, urlStr) in tileProviders(z, x, y)) {
                val bitmap = downloadBitmap(urlStr)
                if (bitmap != null) {
                    memoryCache.put(key, bitmap)
                    runCatching {
                        cacheFile.parentFile?.mkdirs()
                        cacheFile.outputStream().use { out ->
                            bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
                        }
                    }
                    return@withContext bitmap
                }
            }
            null
        }
    }

    private fun downloadBitmap(urlString: String): Bitmap? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 8000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "RedEvangelismo/1.0 (Android; support@redevangelismo.app)")
                setRequestProperty("Accept", "image/png,image/*;q=0.8")
            }
            val code = connection.responseCode
            if (code in 200..299) {
                connection.inputStream.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
