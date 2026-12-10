package fr.kmpro.tracker.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Gestion des fichiers privés de l'app (photos de justificatifs, PDF générés). */
class FileStore(private val context: Context) {
    val root: File get() = context.filesDir
    val attachmentsDir: File get() = File(context.filesDir, "attachments").apply { mkdirs() }
    val reportsDir: File get() = File(context.cacheDir, "reports").apply { mkdirs() }
    val exportsDir: File get() = File(context.cacheDir, "exports").apply { mkdirs() }

    fun resolve(relative: String): File = File(root, relative)

    fun newPhotoFile(prefix: String = "photo"): File {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.FRANCE).format(Date())
        return File(attachmentsDir, "${prefix}_$stamp.jpg")
    }

    fun relativePath(file: File): String = file.relativeTo(root).path

    fun uriFor(file: File): Uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)

    /** Copie un document choisi par l'utilisateur dans le dossier privé. */
    fun importUri(uri: Uri): Pair<File, String>? = runCatching {
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        val ext = when {
            mime.contains("pdf") -> "pdf"
            mime.contains("png") -> "png"
            mime.startsWith("image") -> "jpg"
            else -> "bin"
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.FRANCE).format(Date())
        val dest = File(attachmentsDir, "doc_$stamp.$ext")
        context.contentResolver.openInputStream(uri)!!.use { input -> dest.outputStream().use { input.copyTo(it) } }
        if (mime.startsWith("image")) compressImage(dest)
        dest to mime
    }.getOrNull()

    /** Réduit une photo (max 1600 px, JPEG 80 %) en respectant l'orientation EXIF. */
    fun compressImage(file: File, maxSize: Int = 1600) {
        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, opts)
            var sample = 1
            while (opts.outWidth / sample > maxSize * 2 || opts.outHeight / sample > maxSize * 2) sample *= 2
            val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return
            val rotation = when (ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            val scale = minOf(1f, maxSize.toFloat() / maxOf(bmp.width, bmp.height))
            val m = Matrix().apply { postScale(scale, scale); postRotate(rotation) }
            val out = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            file.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 80, it) }
            if (out != bmp) out.recycle()
            bmp.recycle()
        }
    }

    fun delete(relative: String) { runCatching { resolve(relative).delete() } }
}
