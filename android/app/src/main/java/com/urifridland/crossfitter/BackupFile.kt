package com.urifridland.crossfitter

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.urifridland.crossfitter.core.Backup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

/** Reads and overwrites the file the user picked, one write at a time. */
class BackupFile(private val context: Context) {
    private val resolver = context.contentResolver
    private val writing = Mutex()

    /** Keeps access to the file after a restart, and returns its name. */
    suspend fun link(uri: Uri): String = withContext(Dispatchers.IO) {
        resolver.takePersistableUriPermission(uri, ACCESS)
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
            ?: uri.lastPathSegment ?: "Backup"
    }

    fun unlink(uri: Uri) {
        if (resolver.persistedUriPermissions.any { it.uri == uri }) resolver.releasePersistableUriPermission(uri, ACCESS)
    }

    suspend fun read(uri: Uri): Backup = withContext(Dispatchers.IO) {
        val stream = resolver.openInputStream(uri) ?: throw IOException("The file could not be opened")
        Backup.decode(stream.use { it.readBytes().decodeToString() })
    }

    suspend fun write(backup: Backup, uri: Uri) = writing.withLock {
        withContext(Dispatchers.IO) {
            val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("The file could not be opened")
            stream.use { it.write(backup.encoded().toByteArray()) }
        }
    }

    private companion object {
        const val ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}
