package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Xml
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.max

data class ReleaseCheckResult(
    val tagName: String,
    val publishedAt: String,
    val downloadUrl: String,
    val notes: String
)

data class ParsedDocument(
    val fileName: String,
    val extractedText: String,
    val previewPages: List<Bitmap> = emptyList(),
    val pageCount: Int = 0
)

enum class ImageExportFormat(val label: String, val mime: String, val ext: String) {
    PNG("PNG", "image/png", "png"),
    JPEG("JPEG", "image/jpeg", "jpg"),
    WEBP("WEBP", "image/webp", "webp")
}

enum class PhotoFilterPreset(val label: String) {
    NONE("Original"),
    BW("B&W"),
    SEPIA("Sepia"),
    CONTRAST("Crisp"),
    BRIGHTEN("Bright")
}

object FileShareUtils {

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun openUrl(context: Context, url: String) {
        try {
            val safeUrl = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
        }
    }

    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        displayName: String,
        format: ImageExportFormat = ImageExportFormat.PNG,
        quality: Int = 92
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val compressFmt = when (format) {
                ImageExportFormat.PNG -> Bitmap.CompressFormat.PNG
                ImageExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
                ImageExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
            }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "${displayName}_${System.currentTimeMillis()}.${format.ext}")
                put(MediaStore.Images.Media.MIME_TYPE, format.mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/MindSpaceAi")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("Unable to create media entry."))
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(compressFmt, quality.coerceIn(10, 100), out)
            } ?: return@withContext Result.failure(IllegalStateException("Unable to open image output stream."))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun applyPhotoTransform(
        source: Bitmap,
        filter: PhotoFilterPreset,
        rotationDegrees: Int,
        maxDim: Int?
    ): Bitmap {
        val base = if (maxDim != null && max(source.width, source.height) > maxDim) {
            val scale = maxDim.toFloat() / max(source.width, source.height).toFloat()
            Bitmap.createScaledBitmap(
                source,
                (source.width * scale).toInt().coerceAtLeast(1),
                (source.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            source
        }

        val rotated = if (rotationDegrees % 360 != 0) {
            val m = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            Bitmap.createBitmap(base, 0, 0, base.width, base.height, m, true)
        } else {
            base
        }

        if (filter == PhotoFilterPreset.NONE) return rotated

        val out = Bitmap.createBitmap(rotated.width, rotated.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cm = when (filter) {
            PhotoFilterPreset.BW -> ColorMatrix().apply { setSaturation(0f) }
            PhotoFilterPreset.SEPIA -> ColorMatrix(
                floatArrayOf(
                    0.393f, 0.769f, 0.189f, 0f, 0f,
                    0.349f, 0.686f, 0.168f, 0f, 0f,
                    0.272f, 0.534f, 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            PhotoFilterPreset.CONTRAST -> ColorMatrix(
                floatArrayOf(
                    1.28f, 0f, 0f, 0f, -24f,
                    0f, 1.28f, 0f, 0f, -24f,
                    0f, 0f, 1.28f, 0f, -24f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            PhotoFilterPreset.BRIGHTEN -> ColorMatrix(
                floatArrayOf(
                    1.08f, 0f, 0f, 0f, 22f,
                    0f, 1.08f, 0f, 0f, 22f,
                    0f, 0f, 1.08f, 0f, 22f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            PhotoFilterPreset.NONE -> ColorMatrix()
        }
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
        canvas.drawBitmap(rotated, 0f, 0f, paint)
        return out
    }

    suspend fun saveCodeProjectZip(
        context: Context,
        rawOutput: String,
        projectPrefix: String = "MindSpaceAi_Project"
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val files = extractCodeFiles(rawOutput)
            val fileName = "${projectPrefix}_${System.currentTimeMillis()}.zip"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/zip")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MindSpaceAi")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to create ZIP entry in Downloads."))
                resolver.openOutputStream(uri)?.use { os ->
                    ZipOutputStream(os).use { zos ->
                        files.forEach { (name, body) ->
                            zos.putNextEntry(ZipEntry(name))
                            zos.write(body.toByteArray(Charsets.UTF_8))
                            zos.closeEntry()
                        }
                    }
                } ?: return@withContext Result.failure(IllegalStateException("Unable to open ZIP output stream."))
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success("Downloads/MindSpaceAi/$fileName (${files.size} files)")
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                val outFile = java.io.File(dir, fileName)
                ZipOutputStream(outFile.outputStream()).use { zos ->
                    files.forEach { (name, body) ->
                        zos.putNextEntry(ZipEntry(name))
                        zos.write(body.toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                    }
                }
                Result.success("${outFile.absolutePath} (${files.size} files)")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveTextToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MindSpaceAi")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to create file in Downloads."))
                resolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success("Downloads/MindSpaceAi/$fileName")
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                val file = java.io.File(dir, fileName)
                file.writeText(content)
                Result.success(file.absolutePath)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractCodeFiles(rawOutput: String): List<Pair<String, String>> {
        val regex = Regex("```([a-zA-Z0-9_+-]*)\\s*\\n([\\s\\S]*?)```")
        val matches = regex.findAll(rawOutput).toList()
        if (matches.isEmpty()) {
            return listOf("output.txt" to rawOutput, "README.md" to "# Exported from Mind Space Ai\n\nGenerated code output.")
        }
        val counts = mutableMapOf<String, Int>()
        val result = mutableListOf<Pair<String, String>>()
        matches.forEach { m ->
            val lang = m.groupValues[1].lowercase().trim()
            val code = m.groupValues[2].trim()
            val baseName = when (lang) {
                "html", "htm" -> "index"
                "css" -> "styles"
                "js", "javascript" -> "script"
                "ts", "typescript" -> "app"
                "py", "python" -> "main"
                "kt", "kotlin" -> "MainActivity"
                "java" -> "Main"
                "sql" -> "schema"
                "json" -> "data"
                "xml" -> "layout"
                "md", "markdown" -> "NOTES"
                else -> "code"
            }
            val ext = when (lang) {
                "html", "htm" -> "html"
                "css" -> "css"
                "js", "javascript" -> "js"
                "ts", "typescript" -> "ts"
                "py", "python" -> "py"
                "kt", "kotlin" -> "kt"
                "java" -> "java"
                "sql" -> "sql"
                "json" -> "json"
                "xml" -> "xml"
                "md", "markdown" -> "md"
                else -> "txt"
            }
            val key = "$baseName.$ext"
            val idx = counts.getOrDefault(key, 0) + 1
            counts[key] = idx
            val finalName = if (idx == 1) key else "${baseName}_$idx.$ext"
            result.add(finalName to code)
        }
        result.add("README.md" to "# Mind Space Ai Export\n\nGenerated by Mind Space Ai (Creator: Muhammad Irfan Shaikh).\nFiles included: ${result.joinToString { it.first }}")
        return result
    }

    fun convertTextFormat(input: String, mode: String): String {
        if (input.isBlank()) return ""
        return when (mode) {
            "CSV → JSON" -> {
                val lines = input.lines().map { it.trim() }.filter { it.isNotEmpty() }
                if (lines.size < 2) return "Provide a CSV header row and at least 1 data row."
                val headers = lines.first().split(",").map { it.trim().trim('"') }
                val arr = JSONArray()
                lines.drop(1).forEach { line ->
                    val vals = line.split(",").map { it.trim().trim('"') }
                    val obj = JSONObject()
                    headers.forEachIndexed { idx, h ->
                        obj.put(h.ifBlank { "col$idx" }, vals.getOrElse(idx) { "" })
                    }
                    arr.put(obj)
                }
                arr.toString(2)
            }
            "Markdown → HTML" -> {
                val body = input.lines().joinToString("\n") { raw ->
                    val line = raw.trim()
                    when {
                        line.startsWith("### ") -> "<h3>${escapeHtml(line.removePrefix("### "))}</h3>"
                        line.startsWith("## ") -> "<h2>${escapeHtml(line.removePrefix("## "))}</h2>"
                        line.startsWith("# ") -> "<h1>${escapeHtml(line.removePrefix("# "))}</h1>"
                        line.startsWith("- ") || line.startsWith("* ") -> "<li>${escapeHtml(line.drop(2))}</li>"
                        line.isEmpty() -> ""
                        else -> "<p>${escapeHtml(line)}</p>"
                    }
                }
                "<!DOCTYPE html>\n<html><head><meta charset=\"UTF-8\"><title>Mind Space Ai Export</title></head><body>\n$body\n</body></html>"
            }
            "JSON Pretty" -> {
                val trimmed = input.trim()
                try {
                    if (trimmed.startsWith("[")) JSONArray(trimmed).toString(2)
                    else JSONObject(trimmed).toString(2)
                } catch (e: Exception) {
                    "Invalid JSON: ${e.localizedMessage}"
                }
            }
            "UPPERCASE" -> input.uppercase()
            "lowercase" -> input.lowercase()
            "Title Case" -> input.split(Regex("\\s+")).joinToString(" ") { w ->
                w.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
            else -> input
        }
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

    suspend fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                val largest = max(bounds.outWidth, bounds.outHeight)
                while (largest / sample > maxDim) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            } catch (_: Exception) {
                null
            }
        }

    suspend fun parseDocument(context: Context, uri: Uri): ParsedDocument =
        withContext(Dispatchers.IO) {
            val fileName = queryFileName(context, uri) ?: "Attached document"
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val lowerName = fileName.lowercase()
            try {
                when {
                    mime == "application/pdf" || lowerName.endsWith(".pdf") -> {
                        renderPdfPages(context, uri, fileName)
                    }
                    lowerName.endsWith(".docx") || mime.contains("wordprocessingml") -> {
                        val txt = extractOoxmlText(context, uri, listOf("word/document.xml", "word/header", "word/footer"))
                        ParsedDocument(fileName, txt.ifBlank { "No readable text found in $fileName." })
                    }
                    lowerName.endsWith(".pptx") || mime.contains("presentationml") -> {
                        val txt = extractOoxmlText(context, uri, listOf("ppt/slides/slide"))
                        ParsedDocument(fileName, txt.ifBlank { "No readable slide text found in $fileName." })
                    }
                    lowerName.endsWith(".xlsx") || mime.contains("spreadsheetml") -> {
                        val txt = extractOoxmlText(context, uri, listOf("xl/sharedStrings.xml", "xl/worksheets/sheet"))
                        ParsedDocument(fileName, txt.ifBlank { "No readable sheet data found in $fileName." })
                    }
                    lowerName.endsWith(".rtf") -> {
                        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                            BufferedReader(InputStreamReader(stream)).readText().take(40_000)
                        }.orEmpty()
                        val cleaned = raw
                            .replace(Regex("\\\\[a-zA-Z]+-?\\d* ?"), " ")
                            .replace(Regex("[{}]"), " ")
                            .replace(Regex("\\s{2,}"), " ")
                            .trim()
                            .take(24_000)
                        ParsedDocument(fileName, cleaned.ifBlank { "No readable text found in $fileName." })
                    }
                    mime.startsWith("text/") ||
                        lowerName.endsWith(".txt") || lowerName.endsWith(".md") ||
                        lowerName.endsWith(".csv") || lowerName.endsWith(".json") ||
                        lowerName.endsWith(".kt") || lowerName.endsWith(".py") ||
                        lowerName.endsWith(".js") || lowerName.endsWith(".html") ||
                        lowerName.endsWith(".css") || lowerName.endsWith(".xml") -> {
                        val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                            BufferedReader(InputStreamReader(stream)).readText().take(24_000)
                        }.orEmpty()
                        ParsedDocument(fileName, text)
                    }
                    else -> ParsedDocument(
                        fileName,
                        "Attached file: $fileName (type: $mime). Ask your question or convert it to PDF/TXT/DOCX for full extraction."
                    )
                }
            } catch (e: Exception) {
                ParsedDocument(fileName, "Could not parse $fileName: ${e.localizedMessage ?: "Unsupported format"}")
            }
        }

    suspend fun readDocumentPreview(context: Context, uri: Uri): Pair<String, String> {
        val parsed = parseDocument(context, uri)
        return parsed.fileName to parsed.extractedText
    }

    suspend fun readTextFromUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val content = context.contentResolver.openInputStream(uri)?.use { stream ->
                BufferedReader(InputStreamReader(stream)).readText()
            } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected file."))
            Result.success(content)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchLatestReleaseInfo(): Result<ReleaseCheckResult> = withContext(Dispatchers.IO) {
        val apiUrl = "https://api.github.com/repos/mumtazshaikh0304-bit/Mind-space-ai-/releases/latest"
        val fallbackApk = "https://github.com/mumtazshaikh0304-bit/Mind-space-ai-/releases/latest/download/MindSpaceAi.apk"
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "MindSpaceAi-Android/1.0")
            }
            if (conn.responseCode !in 200..299) {
                return@withContext Result.failure(IllegalStateException("GitHub returned HTTP ${conn.responseCode}"))
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val assets = json.optJSONArray("assets")
            var apkUrl = fallbackApk
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    val dl = a.optString("browser_download_url", "")
                    if (dl.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = dl
                        break
                    }
                }
            }
            Result.success(
                ReleaseCheckResult(
                    tagName = json.optString("tag_name", "latest"),
                    publishedAt = json.optString("published_at", "").take(10),
                    downloadUrl = apkUrl,
                    notes = json.optString("body", "").take(220)
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    private fun renderPdfPages(context: Context, uri: Uri, fileName: String): ParsedDocument {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: return ParsedDocument(fileName, "Unable to open PDF descriptor.")
        pfd.use { fd ->
            PdfRenderer(fd).use { renderer ->
                val count = renderer.pageCount
                val toRender = minOf(count, 10)
                val targetMax = if (toRender > 4) 720f else 960f
                val pages = mutableListOf<Bitmap>()
                for (i in 0 until toRender) {
                    renderer.openPage(i).use { page ->
                        val scale = (targetMax / max(page.width, page.height).coerceAtLeast(1)).coerceAtMost(2f)
                        val w = (page.width * scale).toInt().coerceAtLeast(1)
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        pages.add(bmp)
                    }
                }
                val note = "PDF document: $fileName ($count total pages). Rendered first $toRender page(s) visually for AI reading."
                return ParsedDocument(fileName = fileName, extractedText = note, previewPages = pages, pageCount = count)
            }
        }
    }

    private fun extractOoxmlText(context: Context, uri: Uri, entryPrefixes: List<String>): String {
        val sb = StringBuilder()
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val bytes = stream.readBytes()
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null && sb.length < 22_000) {
                    val name = entry.name
                    if (!entry.isDirectory && name.endsWith(".xml") &&
                        entryPrefixes.any { name.startsWith(it) }
                    ) {
                        val xmlText = zis.readBytes().toString(Charsets.UTF_8)
                        val extracted = pullXmlText(xmlText)
                        if (extracted.isNotBlank()) {
                            sb.append("--- ").append(name).append(" ---\n")
                            sb.append(extracted).append("\n\n")
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }
        return sb.toString().take(24_000)
    }

    private fun pullXmlText(xmlContent: String): String {
        val out = StringBuilder()
        try {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(xmlContent))
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT && out.length < 10_000) {
                when (event) {
                    XmlPullParser.TEXT -> {
                        val t = parser.text?.trim().orEmpty()
                        if (t.isNotEmpty()) out.append(t).append(' ')
                    }
                    XmlPullParser.END_TAG -> {
                        val tag = parser.name.orEmpty().lowercase()
                        if (tag.endsWith("p") || tag.endsWith("row") || tag.endsWith("br")) {
                            out.append('\n')
                        }
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
            return ""
        }
        return out.toString().replace(Regex("[ ]{2,}"), " ").trim()
    }

    private fun queryFileName(context: Context, uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
}
