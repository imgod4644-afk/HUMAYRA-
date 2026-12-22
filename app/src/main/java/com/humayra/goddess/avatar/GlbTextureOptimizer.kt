package com.humayra.goddess.avatar

import android.content.Context
import android.graphics.*
import org.json.JSONObject
import java.io.*
import java.nio.*

sealed class GlbOptResult {
    data class Ready(val file: File, val info: String) : GlbOptResult()
    data class Rejected(val reason: String) : GlbOptResult()
    data class UseVrmStage(val file: File, val info: String) : GlbOptResult()
}
object GlbTextureOptimizer {
    fun prepare(ctx: Context, src: File): GlbOptResult {
        if (!src.exists() || src.length() < 64L) return GlbOptResult.Rejected("Missing or corrupt 3D file")
        if (src.length() > 80L * 1024 * 1024) return GlbOptResult.Rejected("3D file >80MB unsafe for 6GB RAM")
        val hdr = ByteArray(20); val r0 = runCatching { FileInputStream(src).use { it.read(hdr) } }.getOrDefault(0)
        if (r0 < 20) return GlbOptResult.Rejected("Unreadable 3D header")
        val isGlb = hdr[0] == 'g'.code.toByte() && hdr[1] == 'l'.code.toByte() && hdr[2] == 'T'.code.toByte() && hdr[3] == 'F'.code.toByte()
        if (!isGlb) return GlbOptResult.Ready(src, "glTF text")
        val jLen = ByteBuffer.wrap(hdr, 12, 4).order(ByteOrder.LITTLE_ENDIAN).int
        if (jLen <= 0 || jLen > 12_000_000 || 20L + jLen > src.length()) return GlbOptResult.Rejected("Corrupt GLB JSON chunk")
        val rawBytes = runCatching { src.readBytes() }.getOrElse { return GlbOptResult.Rejected("Read failed: ${it.message}") }
        val json = runCatching { JSONObject(String(rawBytes, 20, jLen, Charsets.UTF_8)) }.getOrElse { return GlbOptResult.Rejected("Invalid GLB JSON") }
        val req = json.optJSONArray("extensionsRequired")?.toString().orEmpty()
        if (req.contains("draco", true) || req.contains("meshopt", true) || req.contains("basisu", true)) return GlbOptResult.Rejected("Unsupported compression: $req")
        val skins = json.optJSONArray("skins"); var maxJ = 0; if (skins != null) for (si in 0 until skins.length()) maxJ = maxOf(maxJ, skins.optJSONObject(si)?.optJSONArray("joints")?.length() ?: 0); if (maxJ > 256 || json.optJSONObject("extensions")?.has("VRM") == true) return GlbOptResult.UseVrmStage(src, "VRM Rig ($maxJ bones)")
        val imgs = json.optJSONArray("images") ?: return GlbOptResult.Ready(src, "No images")
        val bvs = json.optJSONArray("bufferViews") ?: return GlbOptResult.Ready(src, "No bufferViews")
        val binStart = 20 + jLen; if (binStart + 8 >= rawBytes.size) return GlbOptResult.Ready(src, "No BIN chunk")
        val binLen = ByteBuffer.wrap(rawBytes, binStart, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val binDataOff = binStart + 8
        if (binLen <= 0 || binDataOff + binLen > rawBytes.size) return GlbOptResult.Ready(src, "Empty BIN")
        val accBvs = mutableSetOf<Int>()
        json.optJSONArray("accessors")?.let { acc -> for (i in 0 until acc.length()) acc.optJSONObject(i)?.optInt("bufferView", -1)?.let { if (it >= 0) accBvs.add(it) } }
        val bin = rawBytes.copyOfRange(binDataOff, binDataOff + binLen)
        val doneBv = mutableSetOf<Int>(); var shrunk = 0
        for (i in 0 until imgs.length()) {
            val im = imgs.optJSONObject(i) ?: continue; val bvIdx = im.optInt("bufferView", -1)
            if (bvIdx < 0 || bvIdx >= bvs.length() || bvIdx in accBvs || bvIdx in doneBv) continue
            doneBv.add(bvIdx); val bv = bvs.optJSONObject(bvIdx) ?: continue
            val off = bv.optInt("byteOffset", 0); val len = bv.optInt("byteLength", 0)
            if (off < 0 || len <= 0 || off + len > bin.size) continue
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bin, off, len, bounds)
            val w = bounds.outWidth; val h = bounds.outHeight; if (w <= 512 && h <= 512) continue
            var sample = 1; while ((w / sample) > 1024 || (h / sample) > 1024) sample *= 2
            val bmp = BitmapFactory.decodeByteArray(bin, off, len, BitmapFactory.Options().apply { inSampleSize = sample }) ?: continue
            val maxD = maxOf(bmp.width, bmp.height)
            val scaled = if (maxD > 512) { val sc = 512f / maxD; Bitmap.createScaledBitmap(bmp, (bmp.width * sc).toInt().coerceAtLeast(1), (bmp.height * sc).toInt().coerceAtLeast(1), true).also { if (it !== bmp) bmp.recycle() } } else bmp
            val mime = im.optString("mimeType")
            val isPng = mime.contains("png", true) || mime.contains("webp", true) || (bin[off] == 0x89.toByte() && bin[off + 1] == 0x50.toByte())
            val baos = ByteArrayOutputStream(); scaled.compress(if (isPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 85, baos); scaled.recycle()
            val nb = baos.toByteArray()
            if (nb.isNotEmpty() && nb.size < len) { System.arraycopy(nb, 0, bin, off, nb.size); bv.put("byteLength", nb.size); if (mime.contains("webp", true)) im.put("mimeType", "image/png"); shrunk++ }
        }
        if (shrunk == 0) return GlbOptResult.Ready(src, "Original (${imgs.length()} tex)")
        val jRaw = json.toString().toByteArray(Charsets.UTF_8); val jPad = (4 - (jRaw.size % 4)) % 4
        val jOut = ByteArray(jRaw.size + jPad) { idx -> if (idx < jRaw.size) jRaw[idx] else 0x20.toByte() }
        val total = 12 + 8 + jOut.size + 8 + bin.size
        val outFile = File(File(ctx.cacheDir, "opt3d").apply { mkdirs() }, "opt_${src.nameWithoutExtension}_${src.length()}.glb")
        FileOutputStream(outFile).use { fos ->
            fun le32(v: Int) = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()
            fos.write(byteArrayOf('g'.code.toByte(), 'l'.code.toByte(), 'T'.code.toByte(), 'F'.code.toByte()))
            fos.write(le32(2)); fos.write(le32(total)); fos.write(le32(jOut.size))
            fos.write(byteArrayOf('J'.code.toByte(), 'S'.code.toByte(), 'O'.code.toByte(), 'N'.code.toByte()))
            fos.write(jOut); fos.write(le32(bin.size))
            fos.write(byteArrayOf('B'.code.toByte(), 'I'.code.toByte(), 'N'.code.toByte(), 0))
            fos.write(bin)
        }
        return GlbOptResult.Ready(outFile, "Optimized $shrunk tex -> 512px")
    }
}
