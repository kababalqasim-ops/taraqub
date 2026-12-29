package com.example.data.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** The photo picker grants read access, not permission to retain arbitrary uncapped files. */
internal object BroadcastImageImporter {
    private const val MAX_SOURCE_BYTES = 24L * 1024 * 1024
    private const val MAX_SOURCE_PIXELS = 64_000_000L
    private val allowedMime = setOf("image/jpeg", "image/png", "image/webp", "image/heif", "image/heic", "image/avif")

    suspend fun importPhoto(context: Context, uri: Uri, uid: String, background: Boolean,
                       isCurrentAccount: () -> Boolean): String? = withContext(Dispatchers.IO) {
        var source: File? = null
        var output: File? = null
        var bitmap: Bitmap? = null
        var success = false
        try {
            if (uri.scheme != "content" || !isCurrentAccount()) return@withContext null
            val dir = SecurePrefs.logoDirectory(context, uid)
            if ((!dir.isDirectory && !dir.mkdirs()) || dir.canonicalFile != dir.absoluteFile ||
                dir.canonicalFile.parentFile != context.filesDir.canonicalFile) return@withContext null
            val temp = File.createTempFile("import_", ".tmp", dir).also { source = it }
            context.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { out ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        require(n > 0)
                        total += n
                        require(total <= MAX_SOURCE_BYTES)
                        out.write(buffer, 0, n)
                    }
                    require(total > 0)
                }
            } ?: return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temp.absolutePath, bounds)
            require(bounds.outWidth in 1..16384 && bounds.outHeight in 1..16384 &&
                bounds.outWidth.toLong() * bounds.outHeight <= MAX_SOURCE_PIXELS && bounds.outMimeType in allowedMime)
            val maxEdge = if (background) 1920 else 1024
            val decoded = if (Build.VERSION.SDK_INT >= 28) {
                // ImageDecoder honors embedded orientation and decodes directly at bounded dimensions.
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(temp)) { decoder, info, _ ->
                    val width = info.size.width
                    val height = info.size.height
                    require(width in 1..16384 && height in 1..16384 && width.toLong() * height <= MAX_SOURCE_PIXELS)
                    val scale = minOf(1.0, maxEdge.toDouble() / maxOf(width, height))
                    decoder.setTargetSize((width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1))
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                var sample = 1
                while ((maxOf(bounds.outWidth, bounds.outHeight) + sample - 1) / sample > maxEdge) sample *= 2
                BitmapFactory.decodeFile(temp.absolutePath, BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }) ?: return@withContext null
            }
            bitmap = decoded
            require(decoded.width in 1..maxEdge && decoded.height in 1..maxEdge)
            currentCoroutineContext().ensureActive()
            if (!isCurrentAccount()) return@withContext null
            val prefix = if (background) "stage_bg" else "stream_logo"
            val target = File(dir, "${prefix}_${UUID.randomUUID()}.jpg").also { output = it }
            target.outputStream().use { require(decoded.compress(Bitmap.CompressFormat.JPEG, 88, it)) }
            require(target.length() in 1L..MAX_SOURCE_BYTES)
            currentCoroutineContext().ensureActive()
            if (!isCurrentAccount() || AccountImageFiles.owned(dir, target.absolutePath, prefix) == null) return@withContext null
            success = true
            target.absolutePath
        } catch (e: CancellationException) { throw e }
        catch (_: OutOfMemoryError) { null }
        catch (_: Exception) { null }
        finally {
            bitmap?.recycle()
            source?.delete()
            if (!success) output?.delete()
        }
    }
}
