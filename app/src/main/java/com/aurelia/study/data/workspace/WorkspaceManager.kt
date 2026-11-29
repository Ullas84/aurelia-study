package com.aurelia.study.data.workspace

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.FileOutputStream

/**
 * All access to the student-chosen workspace goes through here. The app never
 * requests broad external-storage permission; it only uses SAF tree access.
 */
class WorkspaceManager(private val context: Context) {

    companion object {
        const val DIR_DATA = "data"
        const val DIR_FILES = "files"
        const val DIR_TRASH = "trash"
        const val DIR_EXPORTS = "exports"

        const val PROFILE_PATH = "profile.json"
        const val INDEX_PATH = "data/index.json"

        fun fileNameFor(resourceId: String): String = "$resourceId.pdf"

        fun annotationsPathFor(resourceId: String): String =
            "$DIR_FILES/$resourceId.annotations.json"
    }

    fun documentTreeIntent(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
        addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
        )
    }

    fun persistPermission(uri: Uri): Boolean = try {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        context.contentResolver.takePersistableUriPermission(uri, flags)
        true
    } catch (e: SecurityException) {
        false
    }

    fun hasPermission(uri: Uri): Boolean =
        context.contentResolver.persistedUriPermissions.any { it.uri == uri }

    fun root(treeUri: Uri): DocumentFile? = DocumentFile.fromTreeUri(context, treeUri)

    /** Creates the folders Aurelia owns, leaving everything else untouched. */
    fun ensureStructure(root: DocumentFile): Boolean = listOf(
        DIR_DATA, DIR_FILES, DIR_TRASH, DIR_EXPORTS,
    ).all { name -> root.findFile(name) != null || root.createDirectory(name) != null }

    private fun resolveParent(
        root: DocumentFile,
        relativePath: String,
    ): Pair<DocumentFile, String>? {
        val parts = relativePath.split('/').filter { it.isNotBlank() }
        if (parts.isEmpty()) return null

        var directory = root
        for (part in parts.dropLast(1)) {
            directory = directory.findFile(part) ?: directory.createDirectory(part) ?: return null
        }
        return directory to parts.last()
    }

    fun readText(root: DocumentFile, relativePath: String): String? {
        val (directory, name) = resolveParent(root, relativePath) ?: return null
        val file = directory.findFile(name) ?: return null
        return try {
            context.contentResolver.openInputStream(file.uri)?.use { input ->
                String(input.readBytes(), Charsets.UTF_8)
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Temp-then-replace write. The target is only touched after the temporary
     * file has been written and read back successfully, so a failure cannot
     * leave a corrupt sidecar behind.
     */
    fun writeText(root: DocumentFile, relativePath: String, content: String): Boolean {
        val (directory, name) = resolveParent(root, relativePath) ?: return false
        val tempName = "$name.tmp"
        val temp = directory.findFile(tempName)
            ?: directory.createFile("application/json", tempName)
            ?: return false

        val bytes = content.toByteArray(Charsets.UTF_8)
        val written = try {
            context.contentResolver.openOutputStream(temp.uri)?.use { output ->
                output.write(bytes)
            } != null
        } catch (e: Exception) {
            false
        }
        if (!written) {
            temp.delete()
            return false
        }

        val verified = try {
            context.contentResolver.openInputStream(temp.uri)?.use { input ->
                String(input.readBytes(), Charsets.UTF_8) == content
            } ?: false
        } catch (e: Exception) {
            false
        }
        if (!verified) {
            temp.delete()
            return false
        }

        directory.findFile(name)?.delete()
        return temp.renameTo(name)
    }

    /** Opens a workspace PDF for PdfRenderer. Providers that cannot supply a
     * seekable descriptor will fail when PdfRenderer is constructed; callers
     * then fall back to [copyToCache]. */
    fun openPdf(root: DocumentFile, relativePath: String): ParcelFileDescriptor? {
        val (directory, name) = resolveParent(root, relativePath) ?: return null
        val file = directory.findFile(name) ?: return null
        return try {
            context.contentResolver.openFileDescriptor(file.uri, "r")
        } catch (e: Exception) {
            null
        }
    }

    /** Disposable render cache for providers that do not support direct descriptors. */
    fun copyToCache(root: DocumentFile, relativePath: String, cacheName: String): File? {
        val (directory, name) = resolveParent(root, relativePath) ?: return null
        val file = directory.findFile(name) ?: return null
        val target = File(context.cacheDir, cacheName)
        val copied = try {
            context.contentResolver.openInputStream(file.uri)?.let { input ->
                FileOutputStream(target).use { output ->
                    input.use { from -> from.copyTo(output) }
                }
                true
            } ?: false
        } catch (e: Exception) {
            false
        }
        return if (copied) target else null
    }

    /** Moves a workspace file into trash by copying it, then deleting the original. */
    fun moveToTrash(root: DocumentFile, relativePath: String): Boolean {
        val (directory, name) = resolveParent(root, relativePath) ?: return false
        val source = directory.findFile(name) ?: return false
        val trash = root.findFile(DIR_TRASH) ?: root.createDirectory(DIR_TRASH) ?: return false
        if (trash.findFile(name) != null) return false

        val target = trash.createFile("application/pdf", name) ?: return false
        val copied = try {
            context.contentResolver.openInputStream(source.uri)?.let { input ->
                context.contentResolver.openOutputStream(target.uri)?.let { output ->
                    input.use { from -> output.use { to -> from.copyTo(to) } }
                    true
                }
            } ?: false
        } catch (e: Exception) {
            false
        }

        if (!copied) {
            target.delete()
            return false
        }
        return source.delete()
    }

    /** Copies a picked document into the workspace. The source is never modified. */
    fun copyFileIntoWorkspace(
        root: DocumentFile,
        sourceUri: Uri,
        resourceId: String,
    ): String? {
        val files = root.findFile(DIR_FILES) ?: root.createDirectory(DIR_FILES) ?: return null
        val name = fileNameFor(resourceId)
        val target = files.createFile("application/pdf", name) ?: return null

        val copied = try {
            context.contentResolver.openInputStream(sourceUri)?.let { input ->
                context.contentResolver.openOutputStream(target.uri)?.let { output ->
                    input.use { from -> output.use { to -> from.copyTo(to) } }
                    true
                }
            } ?: false
        } catch (e: Exception) {
            false
        }

        if (!copied) {
            target.delete()
            return null
        }
        return "$DIR_FILES/$name"
    }
}
