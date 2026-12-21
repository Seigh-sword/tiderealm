package com.example.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap

data class SpriteDef(
    val width: Int,
    val height: Int,
    val palette: Map<Char, Int>,
    val pixels: CharArray
)

/**
 * Native Kotlin decoder for Tiderealms' custom binary sprite pack (TRLPACK1).
 * Keeps original palette keys so runtime palette swaps (enemies, bosses, outfits,
 * snow trees, crystal tiers) work identically to the JS PixelSprites engine.
 */
object SpritePack {
    private val defs = ConcurrentHashMap<String, SpriteDef>()
    private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()
    private val androidBitmapCache = ConcurrentHashMap<String, Bitmap>()

    @Volatile
    var loaded: Boolean = false
        private set

    fun ensureLoaded(context: Context) {
        if (loaded && defs.isNotEmpty()) return
        synchronized(this) {
            if (loaded && defs.isNotEmpty()) return
            runCatching {
                context.assets.open("sprites.trpack").use { stream ->
                    decode(stream.readBytes())
                }
                loaded = true
            }
        }
    }

    fun spriteNames(): Set<String> = defs.keys

    fun decode(bytes: ByteArray) {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = String(bytes, 0, 8, Charsets.US_ASCII)
        require(magic == "TRLPACK1") { "Invalid sprite pack magic: $magic" }
        var p = 8
        val palCount = buf.getInt(p); p += 4
        val globalPal = IntArray(palCount)
        for (i in 0 until palCount) {
            val r = bytes[p].toInt() and 0xFF
            val g = bytes[p + 1].toInt() and 0xFF
            val b = bytes[p + 2].toInt() and 0xFF
            globalPal[i] = Color.argb(255, r, g, b)
            p += 3
        }
        val spriteCount = buf.getInt(p); p += 4
        data class Entry(val name: String, val off: Int, val len: Int)
        val entries = ArrayList<Entry>(spriteCount)
        for (i in 0 until spriteCount) {
            val nl = bytes[p].toInt() and 0xFF; p++
            val name = String(bytes, p, nl, Charsets.US_ASCII); p += nl
            val off = buf.getInt(p); p += 4
            val len = buf.getInt(p); p += 4
            entries.add(Entry(name, off, len))
        }
        defs.clear()
        bitmapCache.clear()
        androidBitmapCache.clear()
        for (entry in entries) {
            var q = entry.off
            val charCount = bytes[q].toInt() and 0xFF; q++
            val chars = CharArray(charCount)
            for (i in 0 until charCount) {
                chars[i] = (bytes[q].toInt() and 0xFF).toChar(); q++
            }
            val localPal = HashMap<Char, Int>(charCount)
            for (i in 0 until charCount) {
                val gi = buf.getShort(q).toInt() and 0xFFFF; q += 2
                if (gi != 0xFFFF && gi < globalPal.size) {
                    localPal[chars[i]] = globalPal[gi]
                }
            }
            val w = buf.getShort(q).toInt() and 0xFFFF; q += 2
            val h = buf.getShort(q).toInt() and 0xFFFF; q += 2
            val runs = buf.getShort(q).toInt() and 0xFFFF; q += 2
            val grid = CharArray(w * h) { '.' }
            var cursor = 0
            for (r in 0 until runs) {
                val cnt = buf.getShort(q).toInt() and 0xFFFF; q += 2
                val chIdx = bytes[q].toInt() and 0xFF; q++
                val ch = if (chIdx < chars.size) chars[chIdx] else '.'
                val end = (cursor + cnt).coerceAtMost(grid.size)
                while (cursor < end) {
                    grid[cursor++] = ch
                }
            }
            defs[entry.name] = SpriteDef(w, h, localPal, grid)
        }
    }

    private fun cacheKey(name: String, pal: Map<Char, Int>?): String {
        if (pal.isNullOrEmpty()) return name
        val sb = StringBuilder(name).append('|')
        for ((k, v) in pal.entries.sortedBy { it.key }) {
            sb.append(k).append(v).append(',')
        }
        return sb.toString()
    }

    fun getImageBitmap(name: String, pal: Map<Char, Int>? = null): ImageBitmap? {
        val key = cacheKey(name, pal)
        bitmapCache[key]?.let { return it }
        val bmp = getAndroidBitmap(name, pal) ?: return null
        val ib = bmp.asImageBitmap()
        bitmapCache[key] = ib
        return ib
    }

    fun getAndroidBitmap(name: String, pal: Map<Char, Int>? = null): Bitmap? {
        val key = cacheKey(name, pal)
        androidBitmapCache[key]?.let { return it }
        val def = defs[name] ?: return null
        val merged = if (pal.isNullOrEmpty()) def.palette else HashMap(def.palette).apply { putAll(pal) }
        val argb = IntArray(def.width * def.height)
        for (i in def.pixels.indices) {
            val ch = def.pixels[i]
            argb[i] = merged[ch] ?: Color.TRANSPARENT
        }
        val bmp = Bitmap.createBitmap(argb, def.width, def.height, Bitmap.Config.ARGB_8888)
        androidBitmapCache[key] = bmp
        return bmp
    }

    fun clearCaches() {
        bitmapCache.clear()
        androidBitmapCache.clear()
    }
}
