package com.alfalah.android

import android.content.Context
import android.net.Uri
import android.os.CancellationSignal
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.security.DigestInputStream
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

class PrayerSoundProvider : FileProvider()

private fun Context.prayerSoundDirectory() = File(filesDir, "prayer-sounds")
private fun Context.prayerSoundAuthority() = "$packageName.prayer-sounds"

internal suspend fun importPrayerSound(context: Context, source: Uri, title: String?): Uri? {
    val directory = context.prayerSoundDirectory()
    val temporary = try {
        File.createTempFile("prayer-sound-", ".import", context.filesDir)
    } catch (_: IOException) {
        return null
    }
    return try {
        val resolver = context.contentResolver
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(resolver.getType(source))
            ?.takeIf { it.matches(Regex("[a-z0-9]+")) } ?: "audio"
        val digest = MessageDigest.getInstance("SHA-256")
        val input = resolver.openInputStream(source) ?: return null
        DigestInputStream(input, digest).use { stream ->
            temporary.outputStream().use { output -> stream.copyTo(output) }
        }
        currentCoroutineContext().ensureActive()
        if (temporary.length() == 0L || (!directory.isDirectory && !directory.mkdirs())) return null

        val file = File(directory, "${digest.digest().toHexString()}.$extension")
        if (!file.isFile && !temporary.renameTo(file)) return null
        FileProvider.getUriForFile(context, context.prayerSoundAuthority(), file, title ?: file.name)
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } finally {
        temporary.delete()
    }
}

internal fun removeUnusedPrayerSounds(context: Context, selected: String?) {
    val keep = selected?.let(Uri::parse)?.takeIf { it.authority == context.prayerSoundAuthority() }?.lastPathSegment
    context.prayerSoundDirectory().listFiles()?.forEach { file ->
        if (file.name != keep) file.delete()
    }
}

internal fun isMissingImportedPrayerSound(context: Context, uri: Uri): Boolean {
    if (uri.authority != context.prayerSoundAuthority()) return false
    val name = uri.lastPathSegment ?: return true
    return !name.matches(Regex("[0-9a-f]{64}\\.[a-z0-9]+")) || File(context.prayerSoundDirectory(), name).length() == 0L
}

internal suspend fun unavailableLegacyPrayerSound(context: Context, selected: String?): String? {
    val uri = selected?.let(Uri::parse) ?: return null
    if (!DocumentsContract.isDocumentUri(context, uri)) return null

    // An older installation may still point to a removable or cloud-backed document.
    val readable = withTimeoutOrNull(1_500.milliseconds) {
        suspendCancellableCoroutine { continuation ->
            val cancellation = CancellationSignal()
            continuation.invokeOnCancellation { cancellation.cancel() }
            Dispatchers.IO.dispatch(continuation.context) {
                val accessible = runCatching {
                    context.contentResolver.openAssetFileDescriptor(uri, "r", cancellation)?.use { it.length != 0L } == true
                }.getOrDefault(false)
                continuation.resume(accessible)
            }
        }
    } == true
    return selected.takeUnless { readable }
}
