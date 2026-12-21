package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Hand-crafted 16x16 procedural pixel-art icons exclusively for Tiderelealms Launcher.
 * Rendered with FilterQuality.None for razor-sharp retro edges at every DPI.
 */
enum class PxIcon {
    PLAY,
    PROFILES,
    CONFIG,
    BELL,
    BELL_ALERT,
    SHIELD_WARN,
    SHIELD_OK,
    DOWNLOAD,
    INSTALL,
    ROCKET,
    BINARY,
    JSON_DOC,
    STUDIO,
    PIN,
    COPY,
    TRASH,
    REFRESH,
    GLOBE,
    PLUS,
    LOCK,
    SPARK,
    CLOCK,
    CHECK,
    CLOSE,
    SEARCH,
    WIFI_OFF
}

private object PixelIconCache {
    private val cache = HashMap<PxIcon, ImageBitmap>()

    private val PATTERNS: Map<PxIcon, List<String>> = mapOf(
        PxIcon.PLAY to listOf(
            "................",
            "...##...........",
            "...####.........",
            "...######.......",
            "...########.....",
            "...##########...",
            "...############.",
            "...############.",
            "...##########...",
            "...########.....",
            "...######.......",
            "...####.........",
            "...##...........",
            "................",
            "................",
            "................"
        ),
        PxIcon.PROFILES to listOf(
            "....######......",
            "...#AAAAAA#.....",
            "...#AAAAAA#.....",
            "...#AAAAAA#.....",
            "....######......",
            "................",
            "..##########....",
            ".#BBBBBBBBBB#...",
            ".#BBBB##BBBB#...",
            ".#BBBBBBBBBB#...",
            ".#BBBBBBBBBB#...",
            "..##########..#.",
            "...........####.",
            "............##..",
            "................",
            "................"
        ),
        PxIcon.CONFIG to listOf(
            "......####......",
            "....##AAAA##....",
            "..##AA####AA##..",
            "..#AA#....#AA#..",
            ".#AA#..##..#AA#.",
            ".#AA#.#BB#.#AA#.",
            "##AA#.#BB#.#AA##",
            "##AA#.#BB#.#AA##",
            ".#AA#.#BB#.#AA#.",
            ".#AA#..##..#AA#.",
            "..#AA#....#AA#..",
            "..##AA####AA##..",
            "....##AAAA##....",
            "......####......",
            "................",
            "................"
        ),
        PxIcon.BELL to listOf(
            ".......##.......",
            "......#AA#......",
            ".....#AAAA#.....",
            "....#AA##AA#....",
            "....#AAAAAA#....",
            "...#AAAAAAAA#...",
            "...#AAAAAAAA#...",
            "...#AAAAAAAA#...",
            "..#AAAAAAAAAA#..",
            ".#AAAAAAAAAAAA#.",
            ".##############.",
            "......####......",
            ".......##.......",
            "................",
            "................",
            "................"
        ),
        PxIcon.BELL_ALERT to listOf(
            ".......##..RRRR.",
            "......#AA#RRRRRR",
            ".....#AAAA#RRRR.",
            "....#AA##AA#RR..",
            "....#AAAAAA#....",
            "...#AAAAAAAA#...",
            "...#AAAAAAAA#...",
            "...#AAAAAAAA#...",
            "..#AAAAAAAAAA#..",
            ".#AAAAAAAAAAAA#.",
            ".##############.",
            "......####......",
            ".......##.......",
            "................",
            "................",
            "................"
        ),
        PxIcon.SHIELD_WARN to listOf(
            ".......##.......",
            "....###AA###....",
            "..##AAAAAAAA##..",
            "..#AAA####AAA#..",
            "..#AAA#RR#AAA#..",
            "..#AAA#RR#AAA#..",
            "..#AAA#RR#AAA#..",
            "..#AAAA##AAAA#..",
            "...#AAA##AAA#...",
            "...#AAA##AAA#...",
            "....#AAAAAA#....",
            ".....#AAAA#.....",
            "......#AA#......",
            ".......##.......",
            "................",
            "................"
        ),
        PxIcon.SHIELD_OK to listOf(
            ".......##.......",
            "....###AA###....",
            "..##AAAAAAAA##..",
            "..#AAAAAAAAAA#..",
            "..#AAAAAAA##A#..",
            "..#AAAAAA##AA#..",
            "..#AA##A##AAA#..",
            "..#AAA####AAA#..",
            "...#AAA##AAA#...",
            "...#AAAAAAAA#...",
            "....#AAAAAA#....",
            ".....#AAAA#.....",
            "......#AA#......",
            ".......##.......",
            "................",
            "................"
        ),
        PxIcon.DOWNLOAD to listOf(
            "......####......",
            "......#AA#......",
            "......#AA#......",
            "......#AA#......",
            "......#AA#......",
            "...####AA####...",
            "....#AAAAAA#....",
            ".....#AAAA#.....",
            "......#AA#......",
            ".......##.......",
            ".##..........##.",
            ".#BBBBBBBBBBBB#.",
            ".##############.",
            "................",
            "................",
            "................"
        ),
        PxIcon.INSTALL to listOf(
            "..############..",
            ".#BBBBBBBBBBBB#.",
            ".#BB###AA###BB#.",
            ".#BB#AAAAAA#BB#.",
            ".#BB###AA###BB#.",
            ".#BBBBBAA#BBBB#.",
            ".#BBBBBAA#BBBB#.",
            ".#BBBB####BBBB#.",
            ".#BBBBBBBBBBBB#.",
            "..############..",
            "....##....##....",
            "...#CCCCCCCC#...",
            "...##########...",
            "................",
            "................",
            "................"
        ),
        PxIcon.ROCKET to listOf(
            ".......##.......",
            "......#AA#......",
            ".....#AAAA#.....",
            ".....#A##A#.....",
            "....#AA##AA#....",
            "....#AAAAAA#....",
            "...#AAAAAAAA#...",
            "..#B#AAAAAA#B#..",
            ".#BB#AAAAAA#BB#.",
            ".#B##BBBBBB##B#.",
            ".....#RRRR#.....",
            "......#RR#......",
            "......#AA#......",
            ".......##.......",
            "................",
            "................"
        ),
        PxIcon.BINARY to listOf(
            "..#.#.#.#.#.#...",
            ".############...",
            "#BBBBBBBBBBBB#..",
            "#B##BB##B##BB#..",
            "#B##BB#B#B#BB#..",
            "#B##BB#B#B#BB#..",
            "#B##BB##B##BB#..",
            "#BBBBBBBBBBBB#..",
            "#B###BB#B###B#..",
            "#B#A#BB#B#A#B#..",
            "#B###BB#B###B#..",
            "#BBBBBBBBBBBB#..",
            ".############...",
            "..#.#.#.#.#.#...",
            "................",
            "................"
        ),
        PxIcon.JSON_DOC to listOf(
            "...#########....",
            "...#AAAAAAA##...",
            "...#A#AA#AA#A#..",
            "...#A#AA#AA####.",
            "...#AAAA#AAAA#..",
            "...#A###AA###A#.",
            "...#A#AAAAAA#A#.",
            "...#A###AA###A#.",
            "...#AAAA#AAAA#..",
            "...#A#AA#AA##A#.",
            "...#AAAAAAAAA#..",
            "...###########..",
            "................",
            "................",
            "................",
            "................"
        ),
        PxIcon.STUDIO to listOf(
            "..........###...",
            ".........#RRR#..",
            "........#RR#R#..",
            ".......#RR#.#...",
            "......#AA#......",
            ".....#AA#.......",
            "....#AA#........",
            "...#BB#.........",
            "..#BB#..........",
            "..#B#...........",
            ".#BB#..####.....",
            ".####.#CCCC#....",
            "......#C##C#....",
            ".......####.....",
            "................",
            "................"
        ),
        PxIcon.PIN to listOf(
            ".....######.....",
            "....#AAAAAA#....",
            ".....#AAAA#.....",
            ".....#AAAA#.....",
            "....#AAAAAA#....",
            "...#AAAAAAAA#...",
            "..############..",
            ".......##.......",
            ".......##.......",
            ".......##.......",
            ".......##.......",
            ".......##.......",
            "................",
            "................",
            "................",
            "................"
        ),
        PxIcon.COPY to listOf(
            ".....########...",
            ".....#BBBBBB#...",
            ".#####B####B#...",
            ".#AAAA#BBBB#B#..",
            ".#A##A#BBBB#B#..",
            ".#AAAA#BBBB#B#..",
            ".#A##A#BBBB#B#..",
            ".#AAAA######B#..",
            ".#A##AAAAAAAA#..",
            ".#AAAAAAAAAAA#..",
            ".#############..",
            "................",
            "................",
            "................",
            "................",
            "................"
        ),
        PxIcon.TRASH to listOf(
            ".....######.....",
            "..############..",
            "..#AAAAAAAAAA#..",
            "...##########...",
            "...#B##B##B#B...",
            "...#B##B##B#B...",
            "...#B##B##B#B...",
            "...#B##B##B#B...",
            "...#B##B##B#B...",
            "...#BBBBBBBB#...",
            "....########....",
            "................",
            "................",
            "................",
            "................",
            "................"
        ),
        PxIcon.REFRESH to listOf(
            ".....######.....",
            "...##AAAAAA##...",
            "..#AA######AA#..",
            ".#AA#......#AA#.",
            ".#AA#.......###.",
            ".#AA#.....##AA#.",
            ".#AA#......#AA#.",
            "...........#AA#.",
            ".#AA#......#AA#.",
            ".#AA##....##AA#.",
            "..#AA######AA#..",
            "...##AAAAAA##...",
            ".....######.....",
            "................",
            "................",
            "................"
        ),
        PxIcon.GLOBE to listOf(
            ".....######.....",
            "...##AA##AA##...",
            "..#AA#AAAA#AA#..",
            ".#AAA#AAAA#AAA#.",
            ".#AAAAAAAAAAAA#.",
            ".##############.",
            ".#AAA#AAAA#AAA#.",
            ".#AAA#AAAA#AAA#.",
            ".##############.",
            ".#AAAAAAAAAAAA#.",
            ".#AAA#AAAA#AAA#.",
            "..#AA#AAAA#AA#..",
            "...##AA##AA##...",
            ".....######.....",
            "................",
            "................"
        ),
        PxIcon.PLUS to listOf(
            "......####......",
            "......#AA#......",
            "......#AA#......",
            "......#AA#......",
            ".######AA######.",
            ".#AAAAAAAAAAAA#.",
            ".#AAAAAAAAAAAA#.",
            ".######AA######.",
            "......#AA#......",
            "......#AA#......",
            "......#AA#......",
            "......####......",
            "................",
            "................",
            "................",
            "................"
        ),
        PxIcon.LOCK to listOf(
            ".....######.....",
            "....#AA##AA#....",
            "....#A#..#A#....",
            "....#A#..#A#....",
            "..############..",
            ".#BBBBBBBBBBBB#.",
            ".#BBBB####BBBB#.",
            ".#BBBB#..#BBBB#.",
            ".#BBBB#..#BBBB#.",
            ".#BBBB####BBBB#.",
            ".#BBBBBBBBBBBB#.",
            "..############..",
            "................",
            "................",
            "................",
            "................"
        ),
        PxIcon.SPARK to listOf(
            ".......##.......",
            ".......##.......",
            "......#AA#......",
            "......#AA#......",
            ".....#AAAA#.....",
            "...##AAAAAA##...",
            ".##AAAAAAAAAA##.",
            "...##AAAAAA##...",
            ".....#AAAA#.....",
            "......#AA#......",
            "......#AA#......",
            ".......##.......",
            ".......##.......",
            "................",
            "................",
            "................"
        ),
        PxIcon.CLOCK to listOf(
            ".....######.....",
            "...##AAAAAA##...",
            "..#AA######AA#..",
            ".#AA###AA###AA#.",
            ".#AA###AA###AA#.",
            ".#AA###AA###AA#.",
            ".#AA###AAAAA#A#.",
            ".#AA########AA#.",
            ".#AA########AA#.",
            "..#AA######AA#..",
            "...##AAAAAA##...",
            ".....######.....",
            "................",
            "................",
            "................",
            "................"
        ),
        PxIcon.CHECK to listOf(
            "................",
            ".............##.",
            "............#AA#",
            "...........#AA#.",
            "..........#AA#..",
            ".........#AA#...",
            "..##....#AA#....",
            ".#AA#..#AA#.....",
            "..#AA##AA#......",
            "...#AAAA#.......",
            "....#AA#........",
            ".....##.........",
            "................",
            "................",
            "................",
            "................"
        ),
        PxIcon.CLOSE to listOf(
            "..##........##..",
            ".#AA#......#AA#.",
            "..#AA#....#AA#..",
            "...#AA#..#AA#...",
            "....#AA##AA#....",
            ".....#AAAA#.....",
            ".....#AAAA#.....",
            "....#AA##AA#....",
            "...#AA#..#AA#...",
            "..#AA#....#AA#..",
            ".#AA#......#AA#.",
            "..##........##..",
            "................",
            "................",
            "................",
            "................"
        ),
        PxIcon.SEARCH to listOf(
            "....######......",
            "..##AAAAAA##....",
            ".#AA#....#AA#...",
            ".#A#......#A#...",
            ".#A#......#A#...",
            ".#AA#....#AA#...",
            "..##AAAAAA##....",
            "....######.#B#..",
            "............#B#.",
            ".............#B#",
            "..............##",
            "................",
            "................",
            "................",
            "................",
            "................"
        ),
        PxIcon.WIFI_OFF to listOf(
            "R...######......",
            ".R##AAAAAA##....",
            "..R........#A#..",
            ".#AR.####...##..",
            "...#R#AA#R#.....",
            ".....R##..R#....",
            "......R#...R#...",
            ".......##...R...",
            ".......##....R..",
            "..............R.",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................"
        )
    )

    fun get(icon: PxIcon, tint: Color, secondary: Color, danger: Color): ImageBitmap {
        val ink = Color(0xFF05070F).toArgb()
        val key = icon
        val existing = cache[key]
        if (existing != null && tint == defaultTint(icon)) return existing
        val rows = PATTERNS[icon] ?: emptyList()
        val w = 16
        val h = 16
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val tArgb = tint.toArgb()
        val sArgb = secondary.toArgb()
        val rArgb = danger.toArgb()
        val cArgb = Color(0xFF67E8F9).toArgb()
        for (y in 0 until h) {
            val row = rows.getOrNull(y) ?: continue
            for (x in 0 until minOf(w, row.length)) {
                val color = when (row[x]) {
                    '#' -> ink
                    'A' -> tArgb
                    'B' -> sArgb
                    'R' -> rArgb
                    'C' -> cArgb
                    else -> 0
                }
                if (color != 0) bmp.setPixel(x, y, color)
            }
        }
        val img = bmp.asImageBitmap()
        if (tint == defaultTint(icon)) cache[key] = img
        return img
    }

    fun defaultTint(icon: PxIcon): Color = when (icon) {
        PxIcon.PLAY, PxIcon.ROCKET, PxIcon.BELL, PxIcon.BELL_ALERT, PxIcon.PIN, PxIcon.SPARK -> Color(0xFFFFD94D)
        PxIcon.PROFILES, PxIcon.DOWNLOAD, PxIcon.BINARY, PxIcon.GLOBE, PxIcon.REFRESH, PxIcon.JSON_DOC -> Color(0xFF67E8F9)
        PxIcon.SHIELD_OK, PxIcon.CHECK, PxIcon.INSTALL -> Color(0xFF7DFF9A)
        PxIcon.SHIELD_WARN, PxIcon.TRASH, PxIcon.WIFI_OFF -> Color(0xFFF87171)
        PxIcon.STUDIO -> Color(0xFFC9A8FF)
        PxIcon.CONFIG, PxIcon.LOCK, PxIcon.CLOCK, PxIcon.COPY, PxIcon.CLOSE, PxIcon.SEARCH, PxIcon.PLUS -> Color(0xFFE6EEFF)
    }
}

@Composable
fun PixelLauncherIcon(
    icon: PxIcon,
    size: Dp = 18.dp,
    tint: Color = PixelIconCache.defaultTint(icon),
    secondary: Color = Color(0xFF3F68A8),
    danger: Color = Color(0xFFF87171),
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val bmp = remember(icon, tint, secondary, danger) {
        PixelIconCache.get(icon, tint, secondary, danger)
    }
    Image(
        bitmap = bmp,
        contentDescription = contentDescription,
        filterQuality = FilterQuality.None,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}
