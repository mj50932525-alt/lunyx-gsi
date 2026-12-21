package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ZipPackager {

    suspend fun writeZipToStream(
        rootFolderName: String,
        files: List<GeneratedFile>,
        outputStream: OutputStream
    ): Long = withContext(Dispatchers.IO) {
        val safeRoot = rootFolderName.trim().ifEmpty { "Lunyx-CS2-Spectator-ESP" }
            .replace(Regex("[^A-Za-z0-9._-]"), "-")
        var totalRawBytes = 0L
        ZipOutputStream(BufferedOutputStream(outputStream)).use { zip ->
            zip.setLevel(Deflater.DEFAULT_COMPRESSION)
            files.forEach { file ->
                val entryName = "$safeRoot/${file.relativePath}"
                val entry = ZipEntry(entryName)
                val bytes = file.content.toByteArray(Charsets.UTF_8)
                totalRawBytes += bytes.size
                zip.putNextEntry(entry)
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        totalRawBytes
    }

    suspend fun createShareableZipFile(
        context: Context,
        rootFolderName: String,
        files: List<GeneratedFile>
    ): File = withContext(Dispatchers.IO) {
        val safeRoot = rootFolderName.trim().ifEmpty { "Lunyx-CS2-Spectator-ESP" }
            .replace(Regex("[^A-Za-z0-9._-]"), "-")
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val zipFile = File(exportDir, "$safeRoot.zip")
        FileOutputStream(zipFile).use { fos ->
            writeZipToStream(safeRoot, files, fos)
        }
        zipFile
    }

    suspend fun writeZipToUri(
        context: Context,
        uri: Uri,
        rootFolderName: String,
        files: List<GeneratedFile>
    ): Long = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(uri)
            ?: throw IllegalStateException("Could not open destination file for writing.")
        stream.use { out ->
            writeZipToStream(rootFolderName, files, out)
        }
    }

    fun buildShareIntent(context: Context, zipFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            zipFile
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, zipFile.name)
            putExtra(Intent.EXTRA_TEXT, "Complete C++17 / CMake / DirectX 11 / Dear ImGui CS2 Spectator GSI project.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
