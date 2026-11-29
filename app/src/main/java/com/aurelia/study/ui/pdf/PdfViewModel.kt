package com.aurelia.study.ui.pdf

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurelia.study.data.repository.PdfAnnotationRepository
import com.aurelia.study.data.repository.ProfileRepository
import com.aurelia.study.data.repository.ResourceRepository
import com.aurelia.study.data.workspace.WorkspaceManager
import com.aurelia.study.domain.model.AnnotationEntry
import com.aurelia.study.domain.model.AnnotationsFile
import com.aurelia.study.pdf.AnnotationTool
import com.aurelia.study.pdf.PdfDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PdfUiState(
    val isLoading: Boolean = false,
    val pageCount: Int = 0,
    val currentPage: Int = 0,
    val bitmap: Bitmap? = null,
    val annotations: List<AnnotationEntry> = emptyList(),
    val tool: AnnotationTool = AnnotationTool.VIEW,
    val message: String? = null,
)

class PdfViewModel(
    private val context: Context,
    private val workspace: WorkspaceManager,
    private val profiles: ProfileRepository,
    private val resources: ResourceRepository,
    private val annotationsRepository: PdfAnnotationRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(PdfUiState())
    val ui: StateFlow<PdfUiState> = _ui.asStateFlow()

    private var document: PdfDocument? = null
    private var resourceId: String = ""

    fun open(id: String) {
        resourceId = id
        viewModelScope.launch {
            _ui.value = PdfUiState(isLoading = true)
            document?.close()
            document = null

            val root = profiles.activeProfile.first()
                ?.let { Uri.parse(it.folderUri) }
                ?.let { workspace.root(it) }
            val entry = resources.find(id)
            if (root == null || entry == null) {
                _ui.value = PdfUiState(message = "That resource could not be opened.")
                return@launch
            }

            val opened = withContext(Dispatchers.IO) {
                PdfDocument(context.applicationContext, root, entry.relativePath, workspace)
            }
            if (opened.pageCount == 0) {
                opened.close()
                _ui.value = PdfUiState(message = "This PDF could not be rendered by this device.")
                return@launch
            }

            document = opened
            val stored = annotationsRepository.load(id).annotations
            _ui.value = PdfUiState(
                pageCount = opened.pageCount,
                currentPage = 0,
                annotations = stored,
            )
            render(0)
        }
    }

    private fun render(page: Int) {
        val active = document ?: return
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) { active.renderPage(page) }
            _ui.value = _ui.value.copy(bitmap = bitmap, currentPage = page)
        }
    }

    fun setPage(page: Int) {
        if (page in 0 until _ui.value.pageCount) render(page)
    }

    fun setTool(tool: AnnotationTool) {
        _ui.value = _ui.value.copy(tool = tool)
    }

    fun addAnnotation(annotation: AnnotationEntry) {
        val updated = _ui.value.annotations + annotation
        _ui.value = _ui.value.copy(annotations = updated)
        viewModelScope.launch {
            val saved = annotationsRepository.save(AnnotationsFile(resourceId, updated))
            if (!saved) {
                _ui.value = _ui.value.copy(
                    message = "Annotation could not be saved in the workspace folder.",
                )
            }
        }
    }

    fun addNote(x: Float, y: Float, text: String) {
        if (text.isBlank()) return
        addAnnotation(
            AnnotationEntry(
                page = _ui.value.currentPage,
                type = "note",
                points = listOf(x, y),
                color = 0xFFFFD54FL,
                text = text.trim(),
            )
        )
    }

    fun clearMessage() {
        _ui.value = _ui.value.copy(message = null)
    }

    override fun onCleared() {
        document?.close()
        document = null
        super.onCleared()
    }
}
