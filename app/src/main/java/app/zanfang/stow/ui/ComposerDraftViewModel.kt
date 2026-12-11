package app.zanfang.stow.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.zanfang.stow.StowApplication
import app.zanfang.stow.data.ImageImportPipeline
import app.zanfang.stow.data.MutationResult
import app.zanfang.stow.data.RetentionPolicy
import app.zanfang.stow.data.StagedImageResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class ComposerDraftState(
    val itemId: String = UUID.randomUUID().toString(),
    val text: String = "",
    val remark: String = "",
    val retention: RetentionPolicy = RetentionPolicy.HOURS_24,
    val retentionCustomized: Boolean = false,
    val useRawTextAsCopyTarget: Boolean = false,
    val stagedImagePath: String? = null,
    val isImportingImage: Boolean = false,
    val imageImportFailed: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val savedSuccessfully: Boolean = false
) {
    val stagedImageFile: File?
        get() = stagedImagePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }

    /**
     * 若本草稿的图片导入失败且用户尚未显式放弃图片，禁止静默降级为纯文字保存。
     */
    val canSave: Boolean
        get() = !isSaving && !isImportingImage && !imageImportFailed &&
            (text.isNotBlank() || stagedImageFile != null)
}

/**
 * 托管新建与分享草稿生命周期的 ViewModel：
 * - 屏幕旋转/配置变更时持续存活，导入任务不中断、暂存图片不丢失；
 * - 不在 Composable onDispose 中删文件，仅在明确移除图片、主动放弃草稿或 onCleared 未保存时清理。
 */
class ComposerDraftViewModel(application: Application) : AndroidViewModel(application) {

    private val app: StowApplication get() = getApplication()
    private val _state = MutableStateFlow(ComposerDraftState())
    val state: StateFlow<ComposerDraftState> = _state.asStateFlow()

    private var shareInitialized = false
    private var importJob: Job? = null

    fun applyDefaultRetentionIfUnset(defaultRetention: RetentionPolicy) {
        _state.update { cur ->
            if (cur.retentionCustomized) cur else cur.copy(retention = defaultRetention)
        }
    }

    fun initFromShareIfNeeded(
        initialText: String,
        imageUri: Uri?,
        initialError: String?
    ) {
        if (shareInitialized) return
        shareInitialized = true
        _state.update { cur ->
            cur.copy(
                text = initialText,
                errorMessage = initialError,
                imageImportFailed = initialError != null && imageUri == null && initialText.isNotEmpty()
            )
        }
        if (imageUri != null && initialError == null) {
            importImageUri(imageUri)
        }
    }

    fun updateText(newText: String) {
        _state.update { cur ->
            cur.copy(
                text = newText,
                errorMessage = if (cur.imageImportFailed) cur.errorMessage else null
            )
        }
    }

    fun updateRemark(newRemark: String) {
        _state.update { cur ->
            cur.copy(remark = newRemark)
        }
    }

    fun updateRetention(policy: RetentionPolicy) {
        _state.update { it.copy(retention = policy, retentionCustomized = true) }
    }

    fun updateUseRawText(useRaw: Boolean) {
        _state.update { it.copy(useRawTextAsCopyTarget = useRaw) }
    }

    fun appendPastedText(pasted: String?) {
        if (pasted.isNullOrBlank()) {
            _state.update { it.copy(errorMessage = "剪贴板里没有文字") }
            return
        }
        _state.update { cur ->
            val merged = if (cur.text.isBlank()) pasted else "${cur.text}\n$pasted"
            cur.copy(text = merged, errorMessage = if (cur.imageImportFailed) cur.errorMessage else null)
        }
    }

    fun importImageUri(uri: Uri) {
        importJob?.cancel()
        _state.update {
            it.copy(
                isImportingImage = true,
                imageImportFailed = false,
                errorMessage = null
            )
        }
        importJob = viewModelScope.launch {
            val prevPath = _state.value.stagedImagePath
            when (val res = ImageImportPipeline.stageFromUri(app, uri)) {
                is StagedImageResult.Success -> {
                    prevPath?.let { runCatching { File(it).delete() } }
                    _state.update {
                        it.copy(
                            stagedImagePath = res.stagedFile.absolutePath,
                            isImportingImage = false,
                            imageImportFailed = false,
                            errorMessage = null
                        )
                    }
                }
                is StagedImageResult.Error -> {
                    _state.update {
                        it.copy(
                            isImportingImage = false,
                            imageImportFailed = true,
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun removeOrAbandonImage() {
        importJob?.cancel()
        val prev = _state.value.stagedImagePath
        prev?.let { runCatching { File(it).delete() } }
        _state.update {
            it.copy(
                stagedImagePath = null,
                isImportingImage = false,
                imageImportFailed = false,
                errorMessage = null
            )
        }
    }

    fun resetDraft(defaultRetention: RetentionPolicy) {
        importJob?.cancel()
        val cur = _state.value
        if (!cur.savedSuccessfully) {
            cur.stagedImagePath?.let { runCatching { File(it).delete() } }
        }
        shareInitialized = false
        _state.value = ComposerDraftState(
            itemId = UUID.randomUUID().toString(),
            retention = defaultRetention
        )
    }

    fun save(isEncrypted: Boolean = false, onSuccess: () -> Unit) {
        val cur = _state.value
        if (!cur.canSave) return

        // 若之前记录了图片路径但文件意外消失，阻止静默降级为纯文字
        if (cur.stagedImagePath != null && cur.stagedImageFile == null) {
            _state.update {
                it.copy(
                    imageImportFailed = true,
                    errorMessage = "图片缓存失效了，请重选一张，或点下方只存文字"
                )
            }
            return
        }

        _state.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            val res = app.repository.addItem(
                itemId = cur.itemId,
                rawText = cur.text,
                retention = cur.retention,
                useRawTextAsCopyTarget = cur.useRawTextAsCopyTarget,
                isEncrypted = isEncrypted,
                remark = cur.remark,
                stagedImageFile = cur.stagedImageFile
            )
            when (res) {
                is MutationResult.Success -> {
                    _state.update {
                        it.copy(
                            isSaving = false,
                            savedSuccessfully = true,
                            stagedImagePath = null
                        )
                    }
                    onSuccess()
                }
                is MutationResult.Failure -> {
                    _state.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        importJob?.cancel()
        val cur = _state.value
        if (!cur.savedSuccessfully) {
            cur.stagedImagePath?.let { runCatching { File(it).delete() } }
        }
    }
}
