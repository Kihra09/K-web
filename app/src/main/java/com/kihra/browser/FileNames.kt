package com.kihra.browser

import android.net.Uri
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileInputStream
import java.net.URLDecoder
import java.util.zip.ZipFile

/** Works out a download's real file name and type, so an .apk stays an .apk (never ".bin"). */
object FileNames {
    private val GENERIC = setOf("", "application/octet-stream", "binary/octet-stream", "application/x-download", "application/force-download")

    fun fromDisposition(cd: String?): String? {
        if (cd.isNullOrBlank()) return null
        Regex("filename\\*\\s*=\\s*([^']*)'[^']*'([^;]+)", RegexOption.IGNORE_CASE).find(cd)?.let { m ->
            val charset = m.groupValues[1].ifBlank { "UTF-8" }
            return try { URLDecoder.decode(m.groupValues[2].trim().trim('"'), charset) } catch (e: Exception) { m.groupValues[2].trim() }
        }
        Regex("filename\\s*=\\s*\"?([^\";]+)\"?", RegexOption.IGNORE_CASE).find(cd)?.let { return it.groupValues[1].trim() }
        return null
    }

    fun name(url: String, cd: String?, mime: String?): String {
        var n: String? = fromDisposition(cd)
        if (n.isNullOrBlank()) {
            n = try { Uri.parse(url).lastPathSegment } catch (e: Exception) { null }
            n = n?.let { try { URLDecoder.decode(it, "UTF-8") } catch (e: Exception) { it } }
        }
        var out: String = n?.takeIf { it.isNotBlank() } ?: "download"
        out = out.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").trim().trim('.')
        if (out.isEmpty()) out = "download"
        if (out.length > 120) out = out.take(120)
        if (!out.contains('.')) {
            val m = (mime ?: "").substringBefore(';').trim().lowercase()
            val e = if (m in GENERIC) null else MimeTypeMap.getSingleton().getExtensionFromMimeType(m)
            if (e != null) out = "$out.$e"
        }
        return out
    }

    /** MIME type for the file name. MediaStore renames files whose type doesn't match, which is where ".bin" came from. */
    fun mimeFor(name: String, hint: String?): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
        val h = (hint ?: "").substringBefore(';').trim().lowercase()
        return if (h in GENERIC) "application/octet-stream" else h
    }

    /** Looks inside a finished file and returns the extension it really is (apk, pdf, png...), or null. */
    fun sniff(f: File): String? {
        val h = ByteArray(16)
        val n = try { FileInputStream(f).use { it.read(h) } } catch (e: Exception) { return null }
        if (n < 4) return null
        fun b(i: Int): Int = h[i].toInt() and 0xFF
        fun str(off: Int, len: Int): String = if (off + len <= n) String(h, off, len, Charsets.ISO_8859_1) else ""
        return when {
            b(0) == 0x50 && b(1) == 0x4B && (b(2) == 3 || b(2) == 5) -> zipKind(f)
            str(0, 4) == "%PDF" -> "pdf"
            b(0) == 0x89 && str(1, 3) == "PNG" -> "png"
            b(0) == 0xFF && b(1) == 0xD8 && b(2) == 0xFF -> "jpg"
            str(0, 4) == "GIF8" -> "gif"
            str(0, 4) == "RIFF" && str(8, 4) == "WEBP" -> "webp"
            str(0, 4) == "RIFF" && str(8, 4) == "WAVE" -> "wav"
            str(4, 4) == "ftyp" -> "mp4"
            str(0, 3) == "ID3" -> "mp3"
            str(0, 4) == "OggS" -> "ogg"
            str(0, 4) == "fLaC" -> "flac"
            b(0) == 0x37 && b(1) == 0x7A && b(2) == 0xBC && b(3) == 0xAF -> "7z"
            str(0, 4) == "Rar!" -> "rar"
            b(0) == 0x1F && b(1) == 0x8B -> "gz"
            else -> null
        }
    }

    private fun zipKind(f: File): String {
        return try {
            ZipFile(f).use { z ->
                val names = HashSet<String>()
                val en = z.entries()
                while (en.hasMoreElements() && names.size < 600) names.add(en.nextElement().name)
                when {
                    names.contains("AndroidManifest.xml") && (names.contains("classes.dex") || names.contains("resources.arsc")) -> "apk"
                    names.contains("AndroidManifest.xml") && names.any { it.startsWith("base/") } -> "aab"
                    names.any { it.endsWith(".apk") } && names.contains("manifest.json") -> "xapk"
                    names.contains("[Content_Types].xml") && names.any { it.startsWith("word/") } -> "docx"
                    names.contains("[Content_Types].xml") && names.any { it.startsWith("xl/") } -> "xlsx"
                    names.contains("[Content_Types].xml") && names.any { it.startsWith("ppt/") } -> "pptx"
                    names.contains("META-INF/MANIFEST.MF") && names.any { it.endsWith(".class") } -> "jar"
                    names.contains("mimetype") && names.any { it.startsWith("META-INF/container") } -> "epub"
                    else -> "zip"
                }
            }
        } catch (e: Exception) { "zip" }
    }
}
