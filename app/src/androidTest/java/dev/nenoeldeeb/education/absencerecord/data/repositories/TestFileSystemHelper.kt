package dev.nenoeldeeb.education.absencerecord.data.repositories

import android.content.Context
import android.net.Uri
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString

internal object TestFileSystemHelper {
    fun cacheSubDir(
        context: Context,
        name: String
    ): Path =
        Path(context.cacheDir.path, name).also { path ->
            SystemFileSystem.createDirectories(path, mustCreate = false)
        }

    fun writeText(
        path: Path,
        content: String
    ) {
        SystemFileSystem.sink(path, append = false).buffered().use { sink ->
            sink.writeString(content)
        }
    }

    fun readText(path: Path): String =
        SystemFileSystem.source(path).buffered().use { source ->
            source.readString()
        }

    fun exists(path: Path): Boolean = SystemFileSystem.exists(path)

    fun byteSize(path: Path): Long = SystemFileSystem.metadataOrNull(path)?.size ?: 0L

    fun delete(path: Path) {
        SystemFileSystem.delete(path, mustExist = false)
    }

    fun deleteRecursively(path: Path) {
        if (!SystemFileSystem.exists(path)) return
        val metadata = SystemFileSystem.metadataOrNull(path)
        if (metadata?.isDirectory == true) {
            SystemFileSystem.list(path).forEach(::deleteRecursively)
        }
        SystemFileSystem.delete(path, mustExist = false)
    }

    fun toFileUri(path: Path): Uri = Uri.Builder().scheme("file").authority("").path(path.toString()).build()

    fun toCacheContentUri(
        subDir: String,
        fileName: String
    ): Uri =
        Uri.Builder()
            .scheme("content")
            .authority("dev.nenoeldeeb.education.absencerecord.fileprovider")
            .appendPath("shared_images")
            .appendPath(subDir)
            .appendPath(fileName)
            .build()
}