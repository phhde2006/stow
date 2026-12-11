package app.zanfang.stow.data

import kotlinx.serialization.Serializable

const val CURRENT_SCHEMA_VERSION = 1

@Serializable
enum class ItemKind(val label: String) {
    PICKUP_CODE("取件码"),
    PARKING("车位"),
    LINK("链接"),
    IMAGE("图片"),
    NOTE("暂放")
}

@Serializable
enum class RetentionPolicy(val label: String, val durationMillis: Long?) {
    HOURS_24("24小时", 24L * 3600_000L),
    DAYS_3("3天", 3L * 24L * 3600_000L),
    DAYS_7("7天", 7L * 24L * 3600_000L),
    KEEP("一直保留", null);

    fun computeExpiresAt(fromMillis: Long): Long? =
        durationMillis?.let { fromMillis + it }
}

@Serializable
enum class ArchiveRetentionPolicy(val label: String, val durationMillis: Long?) {
    DAYS_3("3天", 3L * 24L * 3600_000L),
    DAYS_7("7天", 7L * 24L * 3600_000L),
    DAYS_30("30天", 30L * 24L * 3600_000L),
    NEVER("不自动删除", null);

    fun computePurgeAt(archivedSinceMillis: Long): Long? =
        durationMillis?.let { archivedSinceMillis + it }
}

@Serializable
enum class ItemStatus {
    ACTIVE,
    COMPLETED,
    ARCHIVED
}

@Serializable
data class StowItem(
    val id: String,
    val kind: ItemKind,
    val rawText: String,
    val primaryValue: String? = null,
    val secondaryHint: String? = null,
    val imageFileName: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val retention: RetentionPolicy,
    val expiresAt: Long? = null,
    val isPinned: Boolean = false,
    val status: ItemStatus = ItemStatus.ACTIVE,
    val archivedAt: Long? = null,
    val completedAt: Long? = null,
    val useRawTextAsCopyTarget: Boolean = false,
    val isEncrypted: Boolean = false,
    val remark: String? = null
) {
    /**
     * 实际点击“复制”时的文本内容：
     * - 若用户选择了“按原文保存”或没有高置信度主值，则复制 rawText；
     * - 否则复制高置信度 primaryValue。
     */
    fun copyableText(): String? {
        val candidate = if (useRawTextAsCopyTarget || primaryValue.isNullOrBlank()) {
            rawText.trim()
        } else {
            primaryValue.trim()
        }
        return candidate.ifBlank { null }
    }

    fun isExpiredAt(nowMillis: Long): Boolean =
        expiresAt != null && expiresAt <= nowMillis

    fun archivedSinceMillis(): Long = completedAt ?: archivedAt ?: updatedAt

    fun purgeAtMillis(archiveRetentionMillis: Long?): Long? {
        if (isEncrypted || status == ItemStatus.ACTIVE || archiveRetentionMillis == null) return null
        return archivedSinceMillis() + archiveRetentionMillis
    }

    fun shouldPurgeArchivedAt(nowMillis: Long, archiveRetentionMillis: Long?): Boolean {
        val purgeAt = purgeAtMillis(archiveRetentionMillis) ?: return false
        return purgeAt <= nowMillis
    }
}

@Serializable
data class StowDocument(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val widgetShortcutItemId: String? = null,
    val items: List<StowItem> = emptyList()
)

sealed interface StoreHealth {
    data object Healthy : StoreHealth
    data class CorruptedReadOnly(val reason: String) : StoreHealth
}

data class StowSnapshot(
    val document: StowDocument = StowDocument(),
    val health: StoreHealth = StoreHealth.Healthy,
    val loaded: Boolean = false
) {
    val items: List<StowItem> get() = document.items
    val widgetShortcutItemId: String? get() = document.widgetShortcutItemId
    val isReadOnly: Boolean get() = health is StoreHealth.CorruptedReadOnly
}

sealed interface MutationResult {
    data class Success(val item: StowItem? = null) : MutationResult
    data class Failure(val message: String) : MutationResult
}
