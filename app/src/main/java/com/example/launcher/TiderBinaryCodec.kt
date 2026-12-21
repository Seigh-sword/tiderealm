package com.example.launcher

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater

data class BinaryStats(
    val rawBytes: Int = 0,
    val compressedBytes: Int = 0,
    val charMapSize: Int = 0,
    val crc32Hex: String = "00000000",
    val version: Int = 1,
    val fileCount: Int = 0,
    val totalApkBytes: Long = 0L,
    val totalWorldBytes: Long = 0L
) {
    val savedPercent: Int
        get() = if (rawBytes > 0) (((rawBytes - compressedBytes).toDouble() / rawBytes.toDouble()) * 100.0).toInt().coerceIn(0, 99) else 0
}

/**
 * Custom compressed binary container format ("TDRB" v1) for Tiderelealms Launcher.
 *
 * Format layout:
 * - Magic: 4 bytes ("TDRB")
 * - Version: 1 byte (0x01)
 * - Flags: 1 byte (bit 0 = Deflate compressed, bit 1 = Char-map substitution active)
 * - ScrambleKey: 1 byte (derived XOR byte for character map entries)
 * - OriginalUtf8Size: 4 bytes (big-endian int)
 * - Crc32: 4 bytes (big-endian checksum over the final compressed payload)
 * - Payload: Deflate( [charMapCount:u16] [mappedChars:u16 * N (XOR key)] [codeCount:u32] [varint codes...] )
 *
 * Every unique character in the string gets its own compact frequency-ordered ID in the
 * embedded character map, then the symbol stream is compressed with Deflate (BEST_COMPRESSION).
 */
object TiderBinaryCodec {
    private val MAGIC = byteArrayOf('T'.code.toByte(), 'D'.code.toByte(), 'R'.code.toByte(), 'B'.code.toByte())
    private const val VERSION: Byte = 0x01
    private const val FLAG_DEFLATE: Int = 0x01
    private const val FLAG_CHAR_MAP: Int = 0x02
    private const val MAX_DECOMPRESSED_BYTES = 24 * 1024 * 1024 // 24 MB safety limit
    private const val HEADER_SIZE = 15

    data class EncodedResult(
        val bytes: ByteArray,
        val rawSize: Int,
        val charMapSize: Int,
        val crc32Hex: String
    )

    fun encodeString(text: String): EncodedResult {
        val rawBytes = text.toByteArray(Charsets.UTF_8)

        // 1. Build frequency-sorted bijective character -> symbol ID map
        val freq = HashMap<Char, Int>()
        for (ch in text) {
            freq[ch] = (freq[ch] ?: 0) + 1
        }
        val sortedChars = freq.entries
            .sortedWith(compareByDescending<Map.Entry<Char, Int>> { it.value }.thenBy { it.key.code })
            .map { it.key }
        val charToId = HashMap<Char, Int>(sortedChars.size * 2)
        sortedChars.forEachIndexed { idx, ch -> charToId[ch] = idx }

        // Deterministic scramble byte derived from text length and magic checksum
        val scrambleKey = ((rawBytes.size * 31 + 0x5A) and 0xFF).toByte()

        // 2. Write character map + varint-encoded character IDs into inner stream
        val mappedOut = ByteArrayOutputStream(rawBytes.size + 64)
        writeVarInt(mappedOut, sortedChars.size)
        for (ch in sortedChars) {
            val code = ch.code xor (scrambleKey.toInt() and 0xFF)
            mappedOut.write((code ushr 8) and 0xFF)
            mappedOut.write(code and 0xFF)
        }
        writeVarInt(mappedOut, text.length)
        for (ch in text) {
            val id = charToId[ch] ?: 0
            writeVarInt(mappedOut, id)
        }
        val mappedBytes = mappedOut.toByteArray()

        // 3. Compress the mapped binary stream with Deflate (BEST_COMPRESSION)
        val deflater = Deflater(Deflater.BEST_COMPRESSION, false)
        deflater.setInput(mappedBytes)
        deflater.finish()
        val compOut = ByteArrayOutputStream(mappedBytes.size)
        val buf = ByteArray(4096)
        while (!deflater.finished()) {
            val count = deflater.deflate(buf)
            if (count > 0) compOut.write(buf, 0, count)
        }
        deflater.end()
        val compressed = compOut.toByteArray()

        // 4. Integrity CRC32 over compressed payload
        val crc = CRC32().apply { update(compressed) }.value

        // 5. Assemble final TDRB container
        val bb = ByteBuffer.allocate(HEADER_SIZE + compressed.size).order(ByteOrder.BIG_ENDIAN)
        bb.put(MAGIC)
        bb.put(VERSION)
        bb.put((FLAG_DEFLATE or FLAG_CHAR_MAP).toByte())
        bb.put(scrambleKey)
        bb.putInt(rawBytes.size)
        bb.putInt(crc.toInt())
        bb.put(compressed)

        return EncodedResult(
            bytes = bb.array(),
            rawSize = rawBytes.size,
            charMapSize = sortedChars.size,
            crc32Hex = "%08X".format(crc and 0xFFFFFFFFL)
        )
    }

    fun decodeToString(data: ByteArray): String? {
        if (data.size < HEADER_SIZE) return null
        return runCatching {
            val bb = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)
            for (b in MAGIC) {
                if (bb.get() != b) return null
            }
            val ver = bb.get()
            if (ver != VERSION) return null
            val flags = bb.get().toInt() and 0xFF
            val scrambleKey = bb.get().toInt() and 0xFF
            val originalSize = bb.getInt()
            val expectedCrc = bb.getInt().toLong() and 0xFFFFFFFFL
            if (originalSize < 0 || originalSize > MAX_DECOMPRESSED_BYTES) return null

            val payload = ByteArray(bb.remaining())
            bb.get(payload)
            val actualCrc = CRC32().apply { update(payload) }.value and 0xFFFFFFFFL
            if (actualCrc != expectedCrc) return null

            val mappedBytes = if ((flags and FLAG_DEFLATE) != 0) {
                inflateSafely(payload) ?: return null
            } else {
                payload
            }

            if ((flags and FLAG_CHAR_MAP) == 0) {
                return String(mappedBytes, Charsets.UTF_8)
            }

            val reader = ByteReader(mappedBytes)
            val mapCount = reader.readVarInt() ?: return null
            if (mapCount < 0 || mapCount > 65536) return null
            val chars = CharArray(mapCount)
            for (i in 0 until mapCount) {
                val hi = reader.readByte() ?: return null
                val lo = reader.readByte() ?: return null
                val decodedCode = ((hi shl 8) or lo) xor scrambleKey
                chars[i] = decodedCode.toChar()
            }

            val textLen = reader.readVarInt() ?: return null
            if (textLen < 0 || textLen > MAX_DECOMPRESSED_BYTES) return null
            val sb = StringBuilder(textLen)
            for (i in 0 until textLen) {
                val id = reader.readVarInt() ?: return null
                if (id < 0 || id >= chars.size) return null
                sb.append(chars[id])
            }
            sb.toString()
        }.getOrNull()
    }

    fun inspectHeader(data: ByteArray): BinaryStats? {
        if (data.size < HEADER_SIZE) return null
        return runCatching {
            val bb = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)
            for (b in MAGIC) {
                if (bb.get() != b) return null
            }
            val ver = bb.get().toInt() and 0xFF
            bb.get() // flags
            bb.get() // scramble
            val rawSize = bb.getInt()
            val crc = bb.getInt().toLong() and 0xFFFFFFFFL
            BinaryStats(
                rawBytes = rawSize,
                compressedBytes = data.size,
                crc32Hex = "%08X".format(crc),
                version = ver
            )
        }.getOrNull()
    }

    private fun inflateSafely(payload: ByteArray): ByteArray? {
        val inflater = Inflater(false)
        return try {
            inflater.setInput(payload)
            val out = ByteArrayOutputStream(minOf(payload.size * 2, 65536))
            val buf = ByteArray(4096)
            var total = 0
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n > 0) {
                    total += n
                    if (total > MAX_DECOMPRESSED_BYTES) return null
                    out.write(buf, 0, n)
                } else if (inflater.needsInput() || inflater.needsDictionary()) {
                    break
                }
            }
            out.toByteArray()
        } catch (_: Exception) {
            null
        } finally {
            inflater.end()
        }
    }

    private fun writeVarInt(out: ByteArrayOutputStream, value: Int) {
        var v = value
        while ((v and 0x7F.inv()) != 0) {
            out.write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        out.write(v and 0x7F)
    }

    private class ByteReader(private val data: ByteArray) {
        private var pos = 0

        fun readByte(): Int? {
            if (pos >= data.size) return null
            return data[pos++].toInt() and 0xFF
        }

        fun readVarInt(): Int? {
            var result = 0
            var shift = 0
            while (shift < 35) {
                val b = readByte() ?: return null
                result = result or ((b and 0x7F) shl shift)
                if ((b and 0x80) == 0) return result
                shift += 7
            }
            return null
        }
    }
}
