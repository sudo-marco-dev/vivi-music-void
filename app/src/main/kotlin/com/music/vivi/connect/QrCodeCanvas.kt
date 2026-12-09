/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.connect

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, ECC Level L, Versions 1–4 up to 78 UTF-8 bytes)
 * with GF(256) Reed-Solomon parity, BCH(15,5) format bits, and Mask 0..7 penalty selection.
 */
object QrCodeGenerator {
    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val maxBytes: Int,
        val dataCodewords: Int,
        val ecCodewords: Int,
        val alignCenter: Int?,
    )

    private val specs = listOf(
        VersionSpec(version = 1, size = 21, maxBytes = 17, dataCodewords = 19, ecCodewords = 7, alignCenter = null),
        VersionSpec(version = 2, size = 25, maxBytes = 32, dataCodewords = 34, ecCodewords = 10, alignCenter = 18),
        VersionSpec(version = 3, size = 29, maxBytes = 53, dataCodewords = 55, ecCodewords = 15, alignCenter = 22),
        VersionSpec(version = 4, size = 33, maxBytes = 78, dataCodewords = 80, ecCodewords = 20, alignCenter = 26),
    )

    private val gfExp = IntArray(512)
    private val gfLog = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            gfExp[i] = x
            gfLog[x] = i
            x = x shl 1
            if ((x and 0x100) != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            gfExp[i] = gfExp[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int =
        if (a == 0 || b == 0) 0 else gfExp[gfLog[a] + gfLog[b]]

    private fun generatorPoly(ecCount: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until ecCount) {
            val next = IntArray(poly.size + 1)
            val root = gfExp[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
        }
        return poly
    }

    private fun computeEc(data: IntArray, ecCount: Int): IntArray {
        val gen = generatorPoly(ecCount)
        val msg = IntArray(data.size + ecCount)
        data.copyInto(msg)
        for (i in data.indices) {
            val factor = msg[i]
            if (factor != 0) {
                for (j in 1 until gen.size) {
                    msg[i + j] = msg[i + j] xor gfMul(gen[j], factor)
                }
            }
        }
        return msg.copyOfRange(data.size, msg.size)
    }

    fun encode(text: String): Array<BooleanArray>? {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val spec = specs.firstOrNull { bytes.size <= it.maxBytes } ?: return null
        val n = spec.size

        // Build bitstream: mode(0100) + len(8 bits) + data bytes + terminator + padding
        val bits = ArrayList<Boolean>(spec.dataCodewords * 8)
        fun pushBits(value: Int, count: Int) {
            for (b in count - 1 downTo 0) {
                bits.add(((value shr b) and 1) != 0)
            }
        }
        pushBits(0b0100, 4)
        pushBits(bytes.size, 8)
        for (byte in bytes) pushBits(byte.toInt() and 0xFF, 8)

        val totalDataBits = spec.dataCodewords * 8
        val termLen = (totalDataBits - bits.size).coerceIn(0, 4)
        repeat(termLen) { bits.add(false) }
        while (bits.size % 8 != 0) bits.add(false)

        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (bits.size < totalDataBits) {
            pushBits(padBytes[padIdx % 2], 8)
            padIdx++
        }

        val dataCodewords = IntArray(spec.dataCodewords) { i ->
            var v = 0
            for (bit in 0 until 8) {
                if (bits[i * 8 + bit]) v = v or (1 shl (7 - bit))
            }
            v
        }
        val ecCodewords = computeEc(dataCodewords, spec.ecCodewords)
        val allCodewords = IntArray(dataCodewords.size + ecCodewords.size)
        dataCodewords.copyInto(allCodewords, 0)
        ecCodewords.copyInto(allCodewords, dataCodewords.size)

        val modules = Array(n) { BooleanArray(n) }
        val isFunction = Array(n) { BooleanArray(n) }

        fun setFn(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until n && c in 0 until n) {
                modules[r][c] = dark
                isFunction[r][c] = true
            }
        }

        fun drawFinder(top: Int, left: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = top + dr
                    val c = left + dc
                    if (r !in 0 until n || c !in 0 until n) continue
                    val dist = maxOf(kotlin.math.abs(dr - 3), kotlin.math.abs(dc - 3))
                    val dark = dist != 2 && dist <= 3
                    setFn(r, c, dark)
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(0, n - 7)
        drawFinder(n - 7, 0)

        spec.alignCenter?.let { center ->
            for (dr in -2..2) {
                for (dc in -2..2) {
                    val dark = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc)) != 1
                    setFn(center + dr, center + dc, dark)
                }
            }
        }

        for (i in 8 until n - 8) {
            val dark = (i % 2 == 0)
            if (!isFunction[6][i]) setFn(6, i, dark)
            if (!isFunction[i][6]) setFn(i, 6, dark)
        }

        // Dark module
        setFn(4 * spec.version + 9, 8, true)

        // Reserve format info strips
        for (i in 0..8) {
            if (i != 6) {
                isFunction[8][i] = true
                isFunction[i][8] = true
            }
        }
        for (i in 0 until 8) isFunction[8][n - 1 - i] = true
        for (i in 0 until 7) isFunction[n - 1 - i][8] = true

        // Place data bits in zig-zag columns
        var bitIndex = 0
        val totalCodeBits = allCodewords.size * 8
        var col = n - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            val rows = if (upward) (n - 1 downTo 0) else (0 until n)
            for (r in rows) {
                for (dc in 0..1) {
                    val cc = col - dc
                    if (!isFunction[r][cc]) {
                        val dark = if (bitIndex < totalCodeBits) {
                            val byteIdx = bitIndex / 8
                            val shift = 7 - (bitIndex % 8)
                            ((allCodewords[byteIdx] shr shift) and 1) != 0
                        } else false
                        modules[r][cc] = dark
                        bitIndex++
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        // Evaluate masks 0..7 and pick lowest penalty
        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestGrid = modules
        for (mask in 0..7) {
            val candidate = Array(n) { r -> modules[r].clone() }
            for (r in 0 until n) {
                for (c in 0 until n) {
                    if (!isFunction[r][c] && maskMatch(mask, r, c)) {
                        candidate[r][c] = !candidate[r][c]
                    }
                }
            }
            applyFormatBits(candidate, n, mask)
            val penalty = scorePenalty(candidate, n)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestGrid = candidate
            }
        }
        @Suppress("UNUSED_VARIABLE")
        val chosen = bestMask
        return bestGrid
    }

    private fun maskMatch(mask: Int, r: Int, c: Int): Boolean = when (mask) {
        0 -> (r + c) % 2 == 0
        1 -> r % 2 == 0
        2 -> c % 3 == 0
        3 -> (r + c) % 3 == 0
        4 -> (r / 2 + c / 3) % 2 == 0
        5 -> (r * c) % 2 + (r * c) % 3 == 0
        6 -> ((r * c) % 2 + (r * c) % 3) % 2 == 0
        else -> ((r + c) % 2 + (r * c) % 3) % 2 == 0
    }

    private fun applyFormatBits(grid: Array<BooleanArray>, n: Int, mask: Int) {
        val data5 = (0b01 shl 3) or mask // Error correction level L = 01
        var rem = data5 shl 10
        for (i in 4 downTo 0) {
            if (((rem shr (i + 10)) and 1) != 0) {
                rem = rem xor (0x537 shl i)
            }
        }
        val bits15 = ((data5 shl 10) or rem) xor 0x5412
        fun bit(pos: Int): Boolean = ((bits15 shr pos) and 1) != 0

        // First strip (around top-left)
        for (i in 0..5) grid[8][i] = bit(14 - i)
        grid[8][7] = bit(8)
        grid[8][8] = bit(7)
        grid[7][8] = bit(6)
        for (i in 0..5) grid[5 - i][8] = bit(5 - i)

        // Second strip (split bottom-left & top-right)
        for (i in 0..6) grid[n - 1 - i][8] = bit(14 - i)
        for (i in 0..7) grid[8][n - 8 + i] = bit(7 - i)
    }

    private fun scorePenalty(grid: Array<BooleanArray>, n: Int): Int {
        var penalty = 0
        for (r in 0 until n) {
            var runLen = 1
            for (c in 1 until n) {
                if (grid[r][c] == grid[r][c - 1]) {
                    runLen++
                    if (runLen == 5) penalty += 3 else if (runLen > 5) penalty += 1
                } else {
                    runLen = 1
                }
            }
        }
        for (c in 0 until n) {
            var runLen = 1
            for (r in 1 until n) {
                if (grid[r][c] == grid[r - 1][c]) {
                    runLen++
                    if (runLen == 5) penalty += 3 else if (runLen > 5) penalty += 1
                } else {
                    runLen = 1
                }
            }
        }
        for (r in 0 until n - 1) {
            for (c in 0 until n - 1) {
                val b = grid[r][c]
                if (grid[r][c + 1] == b && grid[r + 1][c] == b && grid[r + 1][c + 1] == b) {
                    penalty += 3
                }
            }
        }
        return penalty
    }
}

@Composable
fun QrCodeCanvas(
    content: String,
    modifier: Modifier = Modifier,
    size: Dp = 188.dp,
) {
    val matrix = remember(content) { QrCodeGenerator.encode(content) }
    if (matrix != null) {
        Canvas(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White)
                .padding(12.dp),
        ) {
            val modules = matrix.size
            val cellSize = this.size.width / modules
            for (r in 0 until modules) {
                for (c in 0 until modules) {
                    if (matrix[r][c]) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset(c * cellSize, r * cellSize),
                            size = Size(cellSize + 0.5f, cellSize + 0.5f),
                        )
                    }
                }
            }
        }
    }
}
