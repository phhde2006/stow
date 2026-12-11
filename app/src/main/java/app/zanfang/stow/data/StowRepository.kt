package app.zanfang.stow.data

import app.zanfang.stow.domain.SmartExtractor
import app.zanfang.stow.domain.normalizeRemark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

interface DocumentFileIO {
    fun exists(): Boolean
    fun readUtf8(): String
    fun writeUtf8Atomic(content: String)
}

/**
 * 严格检查结果的原子写盘实现：
 * 同目录临时文件 -> 写入并 fd.sync() -> 关闭 -> 原子移动替换，
 * 任一步失败均显式抛出 IOException，杜绝“静默写失败导致假成功”。
 */
class StrictAtomicDocumentIO(private val targetFile: File) : DocumentFileIO {

    override fun exists(): Boolean = targetFile.exists()

    override fun readUtf8(): String = targetFile.readText(Charsets.UTF_8)

    override fun writeUtf8Atomic(content: String) {
        val parent = targetFile.parentFile ?: throw IOException("缺少存储目录")
        if (!parent.exists() && !parent.mkdirs()) {
            throw IOException("无法创建存储目录")
        }
        val tmpFile = File(parent, "${targetFile.name}.tmp.${UUID.randomUUID()}")
        try {
            FileOutputStream(tmpFile).use { fos ->
                fos.write(content.toByteArray(Charsets.UTF_8))
                fos.flush()
                fos.fd.sync()
            }
            try {
                Files.move(
                    tmpFile.toPath(),
                    targetFile.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
                )
            } catch (_: UnsupportedOperationException) {
                Files.move(
                    tmpFile.toPath(),
                    targetFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
                )
            }
        } catch (e: Throwable) {
            runCatching { tmpFile.delete() }
            if (e is IOException) throw e else throw IOException("原子写入失败: ${e.message}", e)
        }
    }
}

/**
 * 全进程唯一串行数据仓库：
 * - 所有初始化读盘、读改写、附件提交、删除、孤儿清扫均经过同一 Mutex 串行化；
 * - 严格确认落盘成功后再发布 StateFlow 快照；
 * - onDataCommitted（微件刷新等 Binder IPC）一律在释放 Mutex 后执行；
 * - 冷启动到期归档若写盘失败，保留已确认落盘的 parsed，不发布未提交的 reconciled；
 * - 索引写入失败时保留暂存图片草稿，便于用户重试，同时清理未入索引的目标附件。
 */
class StowRepository(
    private val baseDir: File,
    private val documentIO: DocumentFileIO = StrictAtomicDocumentIO(File(baseDir, "stow_items.json")),
    private val onDataCommitted: () -> Unit = {}
) {
    private val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = false
        encodeDefaults = true
    }

    private val attachmentsDir: File get() = File(baseDir, "attachments")
    private val mutex = Mutex()

    private val _snapshot = MutableStateFlow(StowSnapshot())
    val snapshot: StateFlow<StowSnapshot> = _snapshot.asStateFlow()

    private var initialized = false

    fun attachmentFile(fileName: String?): File? {
        if (fileName.isNullOrBlank()) return null
        val safeName = File(fileName).name
        if (safeName != fileName) return null
        return File(attachmentsDir, safeName)
    }

    suspend fun ensureInitialized(
        nowMillis: Long = System.currentTimeMillis(),
        archiveRetentionMillis: Long? = null
    ): StowSnapshot {
        val (snap, committed) = withContext(Dispatchers.IO) {
            mutex.withLock {
                ensureInitializedLocked(nowMillis, archiveRetentionMillis)
            }
        }
        if (committed) notifyCommittedSafe()
        return snap
    }

    suspend fun reconcileExpiredItems(
        nowMillis: Long = System.currentTimeMillis(),
        archiveRetentionMillis: Long? = null
    ): StowSnapshot {
        val (snap, committed) = withContext(Dispatchers.IO) {
            mutex.withLock {
                val (current, initCommitted) = ensureInitializedLocked(nowMillis, archiveRetentionMillis)
                if (current.isReadOnly) return@withLock current to initCommitted
                val afterExpiration = applyExpiration(current.document, nowMillis)
                val (updatedDoc, purgedItems) = applyArchivePurge(afterExpiration, nowMillis, archiveRetentionMillis)
                if (updatedDoc != current.document) {
                    return@withLock try {
                        commitDocumentLocked(updatedDoc)
                        purgedItems.forEach { purged ->
                            attachmentFile(purged.imageFileName)?.let { file ->
                                runCatching { file.delete() }
                            }
                        }
                        _snapshot.value to true
                    } catch (_: IOException) {
                        // 写盘失败：保留上次确认落盘的快照，不冒充已提交，也不删除附件
                        current to initCommitted
                    }
                }
                current to initCommitted
            }
        }
        if (committed) notifyCommittedSafe()
        return snap
    }

    suspend fun addItem(
        itemId: String = UUID.randomUUID().toString(),
        rawText: String,
        retention: RetentionPolicy,
        useRawTextAsCopyTarget: Boolean = false,
        isEncrypted: Boolean = false,
        remark: String? = null,
        stagedImageFile: File? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): MutationResult {
        val (result, committed) = withContext(Dispatchers.IO) {
            mutex.withLock {
                val (current, initCommitted) = ensureInitializedLocked(nowMillis)
                if (current.isReadOnly) {
                    return@withLock MutationResult.Failure("本地数据处于只读保护状态，暂不可写入") to initCommitted
                }

                // 幂等检查：相同 itemId 不重复保存
                val existing = current.document.items.firstOrNull { it.id == itemId }
                if (existing != null) {
                    stagedImageFile?.let { runCatching { it.delete() } }
                    return@withLock MutationResult.Success(existing) to initCommitted
                }

                val trimmed = rawText.trim()
                if (trimmed.isEmpty() && stagedImageFile == null) {
                    return@withLock MutationResult.Failure("请先输入内容或选择一张图片") to initCommitted
                }

                // 1. 若有暂存图片，先复制到 attachments/（保留 stagedImageFile 直到索引确认提交，失败时草稿可重试）
                var committedFileName: String? = null
                var committedAttachment: File? = null
                if (stagedImageFile != null) {
                    if (!stagedImageFile.exists() || stagedImageFile.length() <= 0L) {
                        return@withLock MutationResult.Failure("图片暂存文件已失效，请重新选择") to initCommitted
                    }
                    attachmentsDir.mkdirs()
                    val targetName = "$itemId.jpg"
                    val dest = File(attachmentsDir, targetName)
                    val copied = copyFileStrict(stagedImageFile, dest)
                    if (!copied) {
                        runCatching { dest.delete() }
                        return@withLock MutationResult.Failure("图片写入失败，请检查设备存储空间") to initCommitted
                    }
                    committedFileName = targetName
                    committedAttachment = dest
                }

                val extraction = SmartExtractor.extract(trimmed, hasImage = committedFileName != null)
                val newItem = StowItem(
                    id = itemId,
                    kind = extraction.kind,
                    rawText = trimmed,
                    primaryValue = extraction.primaryValue,
                    secondaryHint = extraction.secondaryHint,
                    imageFileName = committedFileName,
                    createdAt = nowMillis,
                    updatedAt = nowMillis,
                    retention = retention,
                    expiresAt = retention.computeExpiresAt(nowMillis),
                    isPinned = false,
                    status = ItemStatus.ACTIVE,
                    useRawTextAsCopyTarget = useRawTextAsCopyTarget,
                    isEncrypted = isEncrypted,
                    remark = normalizeRemark(remark)
                )

                val reconciled = applyExpiration(current.document, nowMillis)
                val nextDoc = reconciled.copy(items = listOf(newItem) + reconciled.items)
                try {
                    commitDocumentLocked(nextDoc)
                    // 索引已确认落盘后再清理暂存文件
                    stagedImageFile?.let { runCatching { it.delete() } }
                    MutationResult.Success(newItem) to true
                } catch (_: IOException) {
                    // 确认磁盘上是否意外已提交该条目；未提交才清理目标附件，始终保留 stagedImageFile 供重试
                    val persistedOnDisk = runCatching {
                        if (documentIO.exists()) {
                            json.decodeFromString<StowDocument>(documentIO.readUtf8())
                                .items.any { it.id == itemId }
                        } else false
                    }.getOrDefault(false)
                    if (!persistedOnDisk) {
                        committedAttachment?.let { runCatching { it.delete() } }
                    }
                    MutationResult.Failure("保存失败，请检查设备存储空间后重试") to initCommitted
                }
            }
        }
        if (committed) notifyCommittedSafe()
        return result
    }

    suspend fun markCompleted(
        itemId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): MutationResult = mutateDocument(nowMillis) { doc ->
        val idx = doc.items.indexOfFirst { it.id == itemId }
        if (idx < 0) return@mutateDocument null
        val target = doc.items[idx]
        val updated = target.copy(
            status = ItemStatus.COMPLETED,
            completedAt = nowMillis,
            updatedAt = nowMillis
        )
        val newList = doc.items.toMutableList().apply { this[idx] = updated }
        val newShortcut = if (doc.widgetShortcutItemId == itemId) null else doc.widgetShortcutItemId
        doc.copy(items = newList, widgetShortcutItemId = newShortcut) to updated
    }

    suspend fun undoComplete(
        itemId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): MutationResult = mutateDocument(nowMillis) { doc ->
        val idx = doc.items.indexOfFirst { it.id == itemId }
        if (idx < 0) return@mutateDocument null
        val target = doc.items[idx]
        val expired = target.isExpiredAt(nowMillis)
        val updated = if (expired) {
            target.copy(
                status = ItemStatus.ARCHIVED,
                completedAt = null,
                archivedAt = nowMillis,
                updatedAt = nowMillis
            )
        } else {
            target.copy(
                status = ItemStatus.ACTIVE,
                completedAt = null,
                updatedAt = nowMillis
            )
        }
        val newList = doc.items.toMutableList().apply { this[idx] = updated }
        doc.copy(items = newList) to updated
    }

    suspend fun restoreToActive(
        itemId: String,
        newRetention: RetentionPolicy? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): MutationResult = mutateDocument(nowMillis) { doc ->
        val idx = doc.items.indexOfFirst { it.id == itemId }
        if (idx < 0) return@mutateDocument null
        val target = doc.items[idx]
        val policy = newRetention ?: target.retention
        val updated = target.copy(
            status = ItemStatus.ACTIVE,
            retention = policy,
            expiresAt = policy.computeExpiresAt(nowMillis),
            completedAt = null,
            archivedAt = null,
            updatedAt = nowMillis
        )
        val newList = doc.items.toMutableList().apply { this[idx] = updated }
        doc.copy(items = newList) to updated
    }

    suspend fun togglePin(
        itemId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): MutationResult = mutateDocument(nowMillis) { doc ->
        val idx = doc.items.indexOfFirst { it.id == itemId }
        if (idx < 0) return@mutateDocument null
        val target = doc.items[idx]
        val updated = target.copy(
            isPinned = !target.isPinned,
            updatedAt = nowMillis
        )
        val newList = doc.items.toMutableList().apply { this[idx] = updated }
        doc.copy(items = newList) to updated
    }

    suspend fun updateRetention(
        itemId: String,
        retention: RetentionPolicy,
        nowMillis: Long = System.currentTimeMillis()
    ): MutationResult = mutateDocument(nowMillis) { doc ->
        val idx = doc.items.indexOfFirst { it.id == itemId }
        if (idx < 0) return@mutateDocument null
        val target = doc.items[idx]
        val updated = target.copy(
            retention = retention,
            expiresAt = retention.computeExpiresAt(nowMillis),
            updatedAt = nowMillis
        )
        val newList = doc.items.toMutableList().apply { this[idx] = updated }
        doc.copy(items = newList) to updated
    }

    suspend fun updateItemText(
        itemId: String,
        newRawText: String,
        useRawTextAsCopyTarget: Boolean,
        remark: String? = null,
        updateRemark: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): MutationResult = mutateDocument(nowMillis) { doc ->
        val idx = doc.items.indexOfFirst { it.id == itemId }
        if (idx < 0) return@mutateDocument null
        val target = doc.items[idx]
        val trimmed = newRawText.trim()
        if (trimmed.isEmpty() && target.imageFileName == null) {
            return@mutateDocument null
        }
        val extraction = SmartExtractor.extract(trimmed, hasImage = target.imageFileName != null)
        val updated = target.copy(
            kind = extraction.kind,
            rawText = trimmed,
            primaryValue = extraction.primaryValue,
            secondaryHint = extraction.secondaryHint,
            useRawTextAsCopyTarget = useRawTextAsCopyTarget,
            remark = if (updateRemark) normalizeRemark(remark) else target.remark,
            updatedAt = nowMillis
        )
        val newList = doc.items.toMutableList().apply { this[idx] = updated }
        doc.copy(items = newList) to updated
    }

    suspend fun setWidgetShortcut(
        itemId: String?,
        nowMillis: Long = System.currentTimeMillis()
    ): MutationResult = mutateDocument(nowMillis) { doc ->
        val validTarget = itemId?.let { id ->
            doc.items.firstOrNull {
                it.id == id && !it.isEncrypted && it.status == ItemStatus.ACTIVE && !it.isExpiredAt(nowMillis)
            }
        }
        if (itemId != null && validTarget == null) {
            return@mutateDocument null
        }
        doc.copy(widgetShortcutItemId = validTarget?.id) to validTarget
    }

    suspend fun deletePermanently(
        itemId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): MutationResult {
        val (result, committed) = withContext(Dispatchers.IO) {
            mutex.withLock {
                val (current, initCommitted) = ensureInitializedLocked(nowMillis)
                if (current.isReadOnly) {
                    return@withLock MutationResult.Failure("本地数据处于只读保护状态，暂不可删除") to initCommitted
                }
                val target = current.document.items.firstOrNull { it.id == itemId }
                    ?: return@withLock MutationResult.Success(null) to initCommitted

                val reconciled = applyExpiration(current.document, nowMillis)
                val remaining = reconciled.items.filterNot { it.id == itemId }
                val nextShortcut = if (reconciled.widgetShortcutItemId == itemId) null else reconciled.widgetShortcutItemId
                val nextDoc = reconciled.copy(items = remaining, widgetShortcutItemId = nextShortcut)

                try {
                    commitDocumentLocked(nextDoc)
                } catch (_: IOException) {
                    return@withLock MutationResult.Failure("删除失败，请检查存储空间") to initCommitted
                }

                attachmentFile(target.imageFileName)?.let { file ->
                    runCatching { file.delete() }
                }
                MutationResult.Success(null) to true
            }
        }
        if (committed) notifyCommittedSafe()
        return result
    }

    suspend fun deleteAllEncryptedItems(
        nowMillis: Long = System.currentTimeMillis()
    ): MutationResult {
        val (result, committed) = withContext(Dispatchers.IO) {
            mutex.withLock {
                val (current, initCommitted) = ensureInitializedLocked(nowMillis)
                if (current.isReadOnly) {
                    return@withLock MutationResult.Failure("本地数据处于只读保护状态，暂不可删除") to initCommitted
                }
                val encryptedTargets = current.document.items.filter { it.isEncrypted }
                if (encryptedTargets.isEmpty()) {
                    return@withLock MutationResult.Success(null) to initCommitted
                }

                val reconciled = applyExpiration(current.document, nowMillis)
                val encryptedIds = encryptedTargets.map { it.id }.toSet()
                val remaining = reconciled.items.filterNot { it.isEncrypted }
                val nextShortcut = if (reconciled.widgetShortcutItemId in encryptedIds) null else reconciled.widgetShortcutItemId
                val nextDoc = reconciled.copy(items = remaining, widgetShortcutItemId = nextShortcut)

                try {
                    commitDocumentLocked(nextDoc)
                } catch (_: IOException) {
                    return@withLock MutationResult.Failure("清理加密内容失败，请检查存储空间") to initCommitted
                }

                encryptedTargets.forEach { target ->
                    attachmentFile(target.imageFileName)?.let { file ->
                        runCatching { file.delete() }
                    }
                }
                MutationResult.Success(null) to true
            }
        }
        if (committed) notifyCommittedSafe()
        return result
    }

    private suspend fun mutateDocument(
        nowMillis: Long,
        transform: (StowDocument) -> Pair<StowDocument, StowItem?>?
    ): MutationResult {
        val (result, committed) = withContext(Dispatchers.IO) {
            mutex.withLock {
                val (current, initCommitted) = ensureInitializedLocked(nowMillis)
                if (current.isReadOnly) {
                    return@withLock MutationResult.Failure("本地数据处于只读保护状态，暂不可修改") to initCommitted
                }
                val reconciled = applyExpiration(current.document, nowMillis)
                val resultPair = transform(reconciled)
                    ?: return@withLock MutationResult.Failure("条目不存在或已变更") to initCommitted
                try {
                    commitDocumentLocked(resultPair.first)
                    MutationResult.Success(resultPair.second) to true
                } catch (_: IOException) {
                    MutationResult.Failure("保存变更失败，请检查设备存储空间") to initCommitted
                }
            }
        }
        if (committed) notifyCommittedSafe()
        return result
    }

    private fun ensureInitializedLocked(
        nowMillis: Long,
        archiveRetentionMillis: Long? = null
    ): Pair<StowSnapshot, Boolean> {
        if (initialized) return _snapshot.value to false

        if (!documentIO.exists()) {
            val emptyDoc = StowDocument()
            _snapshot.value = StowSnapshot(
                document = emptyDoc,
                health = StoreHealth.Healthy,
                loaded = true
            )
            initialized = true
            return _snapshot.value to false
        }

        val parsed = try {
            val raw = documentIO.readUtf8()
            val doc = json.decodeFromString<StowDocument>(raw)
            if (doc.schemaVersion != CURRENT_SCHEMA_VERSION) {
                _snapshot.value = StowSnapshot(
                    document = StowDocument(),
                    health = StoreHealth.CorruptedReadOnly("数据版本（v${doc.schemaVersion}）不受当前版本支持，已保留原文件并暂停写入。"),
                    loaded = true
                )
                initialized = true
                return _snapshot.value to false
            }
            doc
        } catch (_: Exception) {
            _snapshot.value = StowSnapshot(
                document = StowDocument(),
                health = StoreHealth.CorruptedReadOnly("本地数据文件损坏，已保留原文件并进入只读保护模式。"),
                loaded = true
            )
            initialized = true
            return _snapshot.value to false
        }

        val afterExpiration = applyExpiration(parsed, nowMillis)
        val (reconciled, purgedItems) = applyArchivePurge(afterExpiration, nowMillis, archiveRetentionMillis)
        var effectiveDoc = parsed
        var committed = false
        if (reconciled != parsed) {
            try {
                documentIO.writeUtf8Atomic(json.encodeToString(reconciled))
                effectiveDoc = reconciled
                committed = true
                purgedItems.forEach { purged ->
                    attachmentFile(purged.imageFileName)?.let { file ->
                        runCatching { file.delete() }
                    }
                }
            } catch (_: IOException) {
                // 写盘失败时保留已确认落盘的 parsed，不发布未提交的 reconciled
                effectiveDoc = parsed
            }
        }

        cleanupOrphanAttachmentsLocked(effectiveDoc)

        _snapshot.value = StowSnapshot(
            document = effectiveDoc,
            health = StoreHealth.Healthy,
            loaded = true
        )
        initialized = true
        return _snapshot.value to committed
    }

    private fun commitDocumentLocked(nextDoc: StowDocument) {
        val serialized = json.encodeToString(nextDoc)
        documentIO.writeUtf8Atomic(serialized)
        _snapshot.value = StowSnapshot(
            document = nextDoc,
            health = StoreHealth.Healthy,
            loaded = true
        )
    }

    private fun notifyCommittedSafe() {
        runCatching { onDataCommitted() }
    }

    private fun applyExpiration(doc: StowDocument, nowMillis: Long): StowDocument {
        var changed = false
        val updatedItems = doc.items.map { item ->
            if (item.status == ItemStatus.ACTIVE && item.isExpiredAt(nowMillis)) {
                changed = true
                item.copy(
                    status = ItemStatus.ARCHIVED,
                    archivedAt = nowMillis,
                    updatedAt = nowMillis
                )
            } else {
                item
            }
        }
        val activeShortcut = doc.widgetShortcutItemId?.takeIf { shortcutId ->
            updatedItems.any { it.id == shortcutId && it.status == ItemStatus.ACTIVE }
        }
        if (activeShortcut != doc.widgetShortcutItemId) {
            changed = true
        }
        return if (changed) {
            doc.copy(items = updatedItems, widgetShortcutItemId = activeShortcut)
        } else {
            doc
        }
    }

    private fun applyArchivePurge(
        doc: StowDocument,
        nowMillis: Long,
        archiveRetentionMillis: Long?
    ): Pair<StowDocument, List<StowItem>> {
        if (archiveRetentionMillis == null) return doc to emptyList()
        val purged = doc.items.filter { it.shouldPurgeArchivedAt(nowMillis, archiveRetentionMillis) }
        if (purged.isEmpty()) return doc to emptyList()
        val purgedIds = purged.map { it.id }.toSet()
        val remaining = doc.items.filterNot { it.id in purgedIds }
        val nextShortcut = if (doc.widgetShortcutItemId in purgedIds) null else doc.widgetShortcutItemId
        return doc.copy(items = remaining, widgetShortcutItemId = nextShortcut) to purged
    }

    private fun cleanupOrphanAttachmentsLocked(doc: StowDocument) {
        val dir = attachmentsDir
        if (!dir.exists() || !dir.isDirectory) return
        val referenced = doc.items.mapNotNull { it.imageFileName }.toSet()
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name !in referenced) {
                runCatching { file.delete() }
            }
        }
    }

    private fun copyFileStrict(src: File, dest: File): Boolean {
        if (dest.exists()) dest.delete()
        return try {
            src.inputStream().use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                    output.flush()
                    output.fd.sync()
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
