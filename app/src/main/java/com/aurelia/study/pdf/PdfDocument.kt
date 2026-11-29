package com.aurelia.study.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.documentfile.provider.DocumentFile
import com.aurelia.study.data.workspace.WorkspaceManager
import java.io.File
import java.util.UUID

/**
 * Opens a PDF from the workspace. Most providers supply a seekable descriptor;
 * if they do not, PdfRenderer construction fails and the file is copied once
 * into the disposable cache directory and rendered from there.
 */
class PdfDocument(
    context: Context,
    root: DocumentFile,
    relativePath: String,
    workspace: WorkspaceManager,
) : AutoCloseable {

    private var renderer: PdfRenderer? = null
    private var descriptor: ParcelFileDescriptor? = null
    private var cacheFile: File? = null

    val pageCount: Int get() = renderer?.pageCount ?: 0

    init {
        val direct = workspace.openPdf(root, relativePath)
        if (direct != null) {
            try {
                renderer = PdfRenderer(direct)
                descriptor = direct
            } catch (e: Exception) {
                try { direct.close() } catch (_: Exception) { }
            }
        }

        if (renderer == null) {
            val file = workspace.copyToCache(
                root,
                relativePath,
                "aurelia-pdf-${UUID.randomUUID()}.pdf",
            )
            if (file != null) {
                val pfd = try {
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                } catch (e: Exception) {
                    null
                }
                if (pfd != null) {
                    descriptor = pfd
                    try {
                        renderer = PdfRenderer(pfd)
                        cacheFile = file
                    } catch (e: Exception) {
                        try { pfd.close() } catch (_: Exception) { }
                    }
                }
            }
        }
    }

    fun renderPage(index: Int, scale: Float = 1.5f): Bitmap? {
        val active = renderer ?: return null
        if (index !in 0 until active.pageCount) return null
        return try {
            val page = active.openPage(index)
            val width = maxOf(1, (page.width * scale).toInt())
            val height = maxOf(1, (page.height * scale).toInt())
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            page.close()
            bitmap
        } catch (e: Exception) {
            null
        }
    }

    override fun close() {
        try { renderer?.close() } catch (_: Exception) { }
        try { descriptor?.close() } catch (_: Exception) { }
        cacheFile?.delete()
        renderer = null
        descriptor = null
        cacheFile = null
    }
}
