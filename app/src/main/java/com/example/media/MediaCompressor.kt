package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class CompressedImageResult(
    val thumbnailBase64: String,
    val fullImageBase64: String,
    val compressedBytes: ByteArray,
    val width: Int,
    val height: Int
)

data class PreparedVideoResult(
    val thumbnailBase64: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val mimeType: String
)

object MediaCompressor {
    const val MAX_VIDEO_SIZE_BYTES = 50L * 1024L * 1024L // 50 MB limit

    suspend fun compressPhoto(context: Context, uri: Uri): Result<CompressedImageResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: error("Unable to open image stream")
                val rawBytes = inputStream.use { it.readBytes() }
                val original = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                    ?: error("Unable to decode selected image")

                val fullScaled = scaleDown(original, maxDimension = 1080)
                val fullStream = ByteArrayOutputStream()
                var quality = 78
                fullScaled.compress(Bitmap.CompressFormat.JPEG, quality, fullStream)
                while (fullStream.size() > 420_000 && quality > 40) {
                    fullStream.reset()
                    quality -= 10
                    fullScaled.compress(Bitmap.CompressFormat.JPEG, quality, fullStream)
                }
                val compressedBytes = fullStream.toByteArray()
                val fullBase64 = Base64.encodeToString(compressedBytes, Base64.NO_WRAP)

                val thumbScaled = scaleDown(fullScaled, maxDimension = 220)
                val thumbStream = ByteArrayOutputStream()
                thumbScaled.compress(Bitmap.CompressFormat.JPEG, 60, thumbStream)
                val thumbBase64 = Base64.encodeToString(thumbStream.toByteArray(), Base64.NO_WRAP)

                val w = fullScaled.width
                val h = fullScaled.height
                if (fullScaled != original) fullScaled.recycle()
                if (thumbScaled != fullScaled && thumbScaled != original) thumbScaled.recycle()
                original.recycle()

                CompressedImageResult(
                    thumbnailBase64 = thumbBase64,
                    fullImageBase64 = fullBase64,
                    compressedBytes = compressedBytes,
                    width = w,
                    height = h
                )
            }
        }

    suspend fun compressAvatar(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: error("Unable to open avatar image")
                val raw = inputStream.use { it.readBytes() }
                val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size)
                    ?: error("Invalid avatar image")
                val scaled = scaleDown(bmp, maxDimension = 256)
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 72, out)
                if (scaled != bmp) scaled.recycle()
                bmp.recycle()
                Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            }
        }

    suspend fun prepareVideo(context: Context, uri: Uri): Result<PreparedVideoResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val mimeType = resolver.getType(uri) ?: "video/mp4"
                val fileSize = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
                require(fileSize > 0L) { "Empty video file selected" }
                require(fileSize <= MAX_VIDEO_SIZE_BYTES) {
                    "Video exceeds 50 MB mobile data safety limit"
                }

                val retriever = MediaMetadataRetriever()
                var durationMs = 0L
                var thumbBase64 = ""
                try {
                    retriever.setDataSource(context, uri)
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                    val frame = retriever.getFrameAtTime(0)
                    if (frame != null) {
                        val thumb = scaleDown(frame, maxDimension = 320)
                        val out = ByteArrayOutputStream()
                        thumb.compress(Bitmap.CompressFormat.JPEG, 65, out)
                        thumbBase64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                        if (thumb != frame) thumb.recycle()
                        frame.recycle()
                    }
                } finally {
                    retriever.release()
                }
                PreparedVideoResult(
                    thumbnailBase64 = thumbBase64,
                    fileSizeBytes = fileSize,
                    durationMs = durationMs,
                    mimeType = mimeType
                )
            }
        }

    /**
     * Saves an owner-approved photo to device storage via MediaStore (zero broad storage permissions on Android 10+).
     */
    suspend fun saveApprovedPhotoToGallery(
        context: Context,
        imageBytes: ByteArray,
        displayName: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val filename = "${displayName}_${System.currentTimeMillis()}.jpg"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/OneSpace")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create MediaStore entry")
                context.contentResolver.openOutputStream(uri)?.use { it.write(imageBytes) }
                    ?: error("Could not write image")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
                uri
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "OneSpace")
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, filename)
                FileOutputStream(file).use { it.write(imageBytes) }
                Uri.fromFile(file)
            }
        }
    }

    private fun scaleDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val max = maxOf(bitmap.width, bitmap.height)
        if (max <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / max.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
