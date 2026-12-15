package jp.ac.memorymart2.data

import android.content.ContentResolver
import android.graphics.*
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.*

data class Encoded(val full: ByteArray, val thumb: ByteArray?)

@Suppress("DEPRECATION")
private fun Bitmap.encode(edge: Int, quality: Int, target: Int): ByteArray {
    val (w,h) = scaledSize(width,height,edge)
    val scaled = Bitmap.createScaledBitmap(this,w,h,true)
    val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY
                 else Bitmap.CompressFormat.WEBP
    val output = ByteArrayOutputStream()
    try {
        for (q in quality downTo 30 step 5) {
            output.reset()
            check(scaled.compress(format,q,output))
            if (output.size() <= target) break
        }
        return output.toByteArray()
    } finally {
        if (scaled !== this) scaled.recycle()
    }
}

suspend fun encodeImage(resolver: ContentResolver, uri: Uri, cover: Boolean) = withContext(Dispatchers.IO) {
    fun stream() = requireNotNull(resolver.openInputStream(uri))
    try {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true; inSampleSize = 1 }
        stream().use { BitmapFactory.decodeStream(it,null,options) }
        val long = maxOf(options.outWidth,options.outHeight)
        require(long > 0)
        while (long / options.inSampleSize >= 2160) {
            options.inSampleSize *= 2
        }
        options.inJustDecodeBounds = false
        val transform = stream().use {
            val exif = ExifInterface(it)
            Matrix().apply {
                if (exif.isFlipped) postScale(-1f,1f)
                postRotate(exif.rotationDegrees.toFloat())
            }
        }
        val raw = requireNotNull(stream().use { BitmapFactory.decodeStream(it,null,options) })
        val bitmap = Bitmap.createBitmap(raw,0,0,raw.width,raw.height,transform,true)
        if (raw !== bitmap) raw.recycle()
        try {
            Encoded(bitmap.encode(1080,80,300*1024), if (cover) bitmap.encode(360,75,40*1024) else null)
        } finally { bitmap.recycle() }
    } catch (e: Exception) {
        throw IllegalArgumentException("MEDIA_ERROR",e)
    }
}
