package com.dlocker.app

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.ceil
import kotlin.math.roundToInt

class OcriaNanoOnnxVerificationTest {

    private fun resolveAssetDir(): File {
        val candidates = listOf(
            File("src/main/assets/ocria_nano"),
            File("app/src/main/assets/ocria_nano")
        )
        return candidates.first { File(it, "det.onnx").exists() }
    }

    // Minimal 5x7 pixel font for crisp synthetic test document rendering (zero java.awt dependency)
    private val font5x7: Map<Char, List<String>> = mapOf(
        ' ' to listOf(".....", ".....", ".....", ".....", ".....", ".....", "....."),
        ':' to listOf(".....", "..#..", ".....", ".....", ".....", "..#..", "....."),
        '-' to listOf(".....", ".....", ".....", "#####", ".....", ".....", "....."),
        '/' to listOf("....#", "...#.", "...#.", "..#..", ".#...", ".#...", "#...."),
        '0' to listOf(".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###."),
        '1' to listOf("..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."),
        '2' to listOf(".###.", "#...#", "....#", "..##.", ".#...", "#....", "#####"),
        '3' to listOf(".###.", "#...#", "....#", "..##.", "....#", "#...#", ".###."),
        '4' to listOf("...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."),
        '5' to listOf("#####", "#....", "####.", "....#", "....#", "#...#", ".###."),
        '6' to listOf(".###.", "#....", "####.", "#...#", "#...#", "#...#", ".###."),
        '7' to listOf("#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."),
        '8' to listOf(".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."),
        '9' to listOf(".###.", "#...#", "#...#", ".####", "....#", "...#.", ".##.."),
        'A' to listOf(".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"),
        'B' to listOf("####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."),
        'C' to listOf(".###.", "#...#", "#....", "#....", "#....", "#...#", ".###."),
        'D' to listOf("####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."),
        'E' to listOf("#####", "#....", "#....", "####.", "#....", "#....", "#####"),
        'G' to listOf(".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".###."),
        'H' to listOf("#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"),
        'I' to listOf(".###.", "..#..", "..#..", "..#..", "..#..", "..#..", ".###."),
        'K' to listOf("#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"),
        'L' to listOf("#....", "#....", "#....", "#....", "#....", "#....", "#####"),
        'M' to listOf("#...#", "##.##", "#.#.#", "#...#", "#...#", "#...#", "#...#"),
        'N' to listOf("#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"),
        'O' to listOf(".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."),
        'P' to listOf("####.", "#...#", "#...#", "####.", "#....", "#....", "#...."),
        'R' to listOf("####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"),
        'T' to listOf("#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."),
        'U' to listOf("#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."),
        'V' to listOf("#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#.."),
        'Y' to listOf("#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#..")
    )

    private class GrayImg(val w: Int, val h: Int, val px: FloatArray) // 0f = black, 1f = white

    private fun renderSampleDocument(): GrayImg {
        val w = 768
        val h = 384
        val px = FloatArray(w * h) { 1f }
        val lines = listOf(
            "REG NO: MH-46-AB-1234",
            "POLICY NO: POL987654",
            "NAME: RONAK PATRA",
            "VALID UPTO: 31/12/2027"
        )
        val scale = 4
        lines.forEachIndexed { lineIdx, text ->
            val y0 = 36 + lineIdx * 84
            var x0 = 36
            for (ch in text.uppercase()) {
                val glyph = font5x7[ch] ?: font5x7[' ']!!
                for (gy in 0 until 7) {
                    for (gx in 0 until 5) {
                        if (glyph[gy][gx] == '#') {
                            for (sy in 0 until scale) {
                                for (sx in 0 until scale) {
                                    val py = y0 + gy * scale + sy
                                    val pxCoord = x0 + gx * scale + sx
                                    if (pxCoord in 0 until w && py in 0 until h) {
                                        px[py * w + pxCoord] = 0.05f
                                    }
                                }
                            }
                        }
                    }
                }
                x0 += 6 * scale
            }
        }
        return GrayImg(w, h, px)
    }

    private fun runDet(
        env: OrtEnvironment,
        detSession: OrtSession,
        img: GrayImg,
        mode: String
    ): Pair<Int, List<IntArray>> {
        val padW = (ceil(img.w / 32.0).toInt() * 32)
        val padH = (ceil(img.h / 32.0).toInt() * 32)
        val plane = padW * padH
        val data = FloatArray(3 * plane)
        val bg = when (mode) {
            "0_1" -> 1f
            "-1_1" -> 1f
            else -> (1f - 0.485f) / 0.229f
        }
        data.fill(bg)
        for (y in 0 until img.h) {
            for (x in 0 until img.w) {
                val v = img.px[y * img.w + x]
                val idx = y * padW + x
                when (mode) {
                    "0_1" -> {
                        data[idx] = v; data[plane + idx] = v; data[2 * plane + idx] = v
                    }
                    "-1_1" -> {
                        val n = v * 2f - 1f
                        data[idx] = n; data[plane + idx] = n; data[2 * plane + idx] = n
                    }
                    else -> {
                        data[idx] = (v - 0.485f) / 0.229f
                        data[plane + idx] = (v - 0.456f) / 0.224f
                        data[2 * plane + idx] = (v - 0.406f) / 0.225f
                    }
                }
            }
        }
        val tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(data), longArrayOf(1, 3, padH.toLong(), padW.toLong()))
        return tensor.use { t ->
            detSession.run(mapOf(detSession.inputNames.first() to t)).use { res ->
                val out = res[0] as OnnxTensor
                val shape = out.info.shape
                val outH = shape[2].toInt()
                val outW = shape[3].toInt()
                val probs = FloatArray(outH * outW)
                out.floatBuffer.get(probs)
                val above = probs.count { it >= 0.55f }
                val boxes = extractBoxes(probs, outW, outH, padW, padH, img.w, img.h)
                above to boxes
            }
        }
    }

    private fun extractBoxes(
        probs: FloatArray,
        mapW: Int,
        mapH: Int,
        padW: Int,
        padH: Int,
        origW: Int,
        origH: Int
    ): List<IntArray> {
        val visited = BooleanArray(mapW * mapH)
        val boxes = mutableListOf<IntArray>()
        val sx = padW.toFloat() / mapW.toFloat()
        val sy = padH.toFloat() / mapH.toFloat()
        val queue = ArrayDeque<Int>()
        for (y in 0 until mapH) {
            for (x in 0 until mapW) {
                val start = y * mapW + x
                if (visited[start] || probs[start] < 0.55f) continue
                var minX = x; var maxX = x; var minY = y; var maxY = y; var area = 0
                visited[start] = true
                queue.addLast(start)
                while (queue.isNotEmpty()) {
                    val cur = queue.removeFirst()
                    val cy = cur / mapW; val cx = cur % mapW
                    area++
                    if (cx < minX) minX = cx; if (cx > maxX) maxX = cx
                    if (cy < minY) minY = cy; if (cy > maxY) maxY = cy
                    for (n in intArrayOf(cur - 1, cur + 1, cur - mapW, cur + mapW)) {
                        if (n < 0 || n >= probs.size || visited[n]) continue
                        val ny = n / mapW; val nx = n % mapW
                        if (kotlin.math.abs(nx - cx) + kotlin.math.abs(ny - cy) != 1) continue
                        if (probs[n] >= 0.55f) {
                            visited[n] = true
                            queue.addLast(n)
                        }
                    }
                }
                if (area >= 6) {
                    val boxH = (maxY - minY + 1) * sy
                    val padY = (boxH * 0.28f).roundToInt().coerceAtLeast(4)
                    val padX = (boxH * 0.35f).roundToInt().coerceAtLeast(6)
                    val l = ((minX * sx).roundToInt() - padX).coerceIn(0, origW - 1)
                    val t = ((minY * sy).roundToInt() - padY).coerceIn(0, origH - 1)
                    val r = (((maxX + 1) * sx).roundToInt() + padX).coerceIn(l + 1, origW)
                    val b = (((maxY + 1) * sy).roundToInt() + padY).coerceIn(t + 1, origH)
                    boxes.add(intArrayOf(l, t, r, b))
                }
            }
        }
        return boxes.sortedWith(compareBy<IntArray> { it[1] / 24 }.thenBy { it[0] })
    }

    private fun runRec(
        env: OrtEnvironment,
        recSession: OrtSession,
        img: GrayImg,
        box: IntArray,
        charset: List<String>
    ): String {
        val cw = (box[2] - box[0]).coerceAtLeast(4)
        val ch = (box[3] - box[1]).coerceAtLeast(4)
        val h = 48
        val targetW = (h * (cw.toFloat() / ch.toFloat())).roundToInt().coerceIn(32, 1280)
        val data = FloatArray(targetW * h)
        for (y in 0 until h) {
            val sy = box[1] + ((y.toFloat() / h.toFloat()) * ch).toInt().coerceIn(0, ch - 1)
            for (x in 0 until targetW) {
                val sx = box[0] + ((x.toFloat() / targetW.toFloat()) * cw).toInt().coerceIn(0, cw - 1)
                val v = img.px[sy * img.w + sx]
                data[y * targetW + x] = v * 2f - 1f
            }
        }

        val tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(data), longArrayOf(1, 1, h.toLong(), targetW.toLong()))
        return tensor.use { t ->
            recSession.run(mapOf(recSession.inputNames.first() to t)).use { res ->
                val idsTensor = res[0] as OnnxTensor
                val len = idsTensor.info.shape[1].toInt()
                val ids = LongArray(len)
                idsTensor.longBuffer.get(ids)
                val sb = StringBuilder()
                var prev = -1L
                for (id in ids) {
                    if (id != 0L && id != prev) {
                        val idx = (id - 1L).toInt()
                        if (idx in charset.indices) sb.append(charset[idx])
                    }
                    prev = id
                }
                sb.toString().trim()
            }
        }
    }

    @Test
    fun verifyOcriaNanoEndToEndTextExtraction() {
        val dir = resolveAssetDir()
        val charset = Json.decodeFromString<List<String>>(File(dir, "rec_latin.charset.json").readText())
        val img = renderSampleDocument()
        val env = OrtEnvironment.getEnvironment()
        val opts = OrtSession.SessionOptions()
        val lines = env.createSession(File(dir, "det.onnx").absolutePath, opts).use { detSession ->
            env.createSession(File(dir, "rec_latin.u8.onnx").absolutePath, opts).use { recSession ->
                val (_, boxes) = runDet(env, detSession, img, "-1_1")
                boxes.map { b -> runRec(env, recSession, img, b, charset) }.filter { it.isNotBlank() }
            }
        }
        val combined = lines.joinToString("\n")
        assertTrue("Expected Vehicle Reg No in OCR output: $combined", combined.contains("MH-46-AB-1234"))
        assertTrue("Expected Policy No in OCR output: $combined", combined.contains("POL987654"))
        assertTrue("Expected Name in OCR output: $combined", combined.contains("RONAK PATRA"))
        assertTrue("Expected Expiry date in OCR output: $combined", combined.contains("31/12/2027"))
    }
}
