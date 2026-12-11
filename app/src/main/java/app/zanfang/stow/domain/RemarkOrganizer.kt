package app.zanfang.stow.domain

import app.zanfang.stow.data.StowItem

const val MAX_REMARK_LENGTH = 32

private const val KEY_ALL = ""
private const val KEY_UNREMARKED = "__UNREMARKED__"
private const val PREFIX_NAMED = "NAMED:"

fun normalizeRemark(raw: String?): String? {
    if (raw == null) return null
    val collapsed = raw.replace(Regex("\\s+"), " ").trim()
    if (collapsed.isEmpty()) return null
    return collapsed.take(MAX_REMARK_LENGTH).trim().ifEmpty { null }
}

sealed interface RemarkFilter {
    data object All : RemarkFilter
    data object Unremarked : RemarkFilter
    data class Named(val remark: String) : RemarkFilter

    fun toStateKey(): String = when (this) {
        All -> KEY_ALL
        Unremarked -> KEY_UNREMARKED
        is Named -> "$PREFIX_NAMED$remark"
    }

    companion object {
        fun fromStateKey(key: String?): RemarkFilter = when {
            key.isNullOrEmpty() -> All
            key == KEY_UNREMARKED -> Unremarked
            key.startsWith(PREFIX_NAMED) -> {
                val value = normalizeRemark(key.removePrefix(PREFIX_NAMED))
                if (value != null) Named(value) else All
            }
            else -> All
        }
    }
}

data class RemarkSummary(
    val remark: String,
    val count: Int,
    val hasPinned: Boolean,
    val latestCreatedAt: Long
)

data class RemarkCategoryBarModel(
    val totalCount: Int,
    val namedRemarks: List<RemarkSummary>,
    val unremarkedCount: Int
) {
    val hasAnyRemark: Boolean get() = namedRemarks.isNotEmpty()
}

data class RemarkGroup(
    val key: String,
    val label: String,
    val isUnremarked: Boolean,
    val items: List<StowItem>
)

object RemarkOrganizer {

    private val itemComparator = compareByDescending<StowItem> { it.isPinned }
        .thenByDescending { it.createdAt }

    fun resolveEffectiveFilter(
        current: RemarkFilter,
        baseItems: List<StowItem>
    ): RemarkFilter = when (current) {
        RemarkFilter.All -> RemarkFilter.All
        RemarkFilter.Unremarked -> {
            if (baseItems.any { normalizeRemark(it.remark) == null }) current else RemarkFilter.All
        }
        is RemarkFilter.Named -> {
            if (baseItems.any { normalizeRemark(it.remark) == current.remark }) current else RemarkFilter.All
        }
    }

    fun buildCategoryBar(
        items: List<StowItem>,
        selectedFilter: RemarkFilter = RemarkFilter.All
    ): RemarkCategoryBarModel {
        val grouped = linkedMapOf<String, MutableList<StowItem>>()
        var unremarkedCount = 0

        for (item in items) {
            val normalized = normalizeRemark(item.remark)
            if (normalized == null) {
                unremarkedCount++
            } else {
                grouped.getOrPut(normalized) { mutableListOf() }.add(item)
            }
        }

        // 若当前搜索词下已选中的备注暂时为 0 条，仍保留芯片让用户清楚当前过滤状态并可一键点「全部」
        if (selectedFilter is RemarkFilter.Named && selectedFilter.remark !in grouped) {
            grouped[selectedFilter.remark] = mutableListOf()
        }

        val summaries = grouped.entries
            .map { (remark, list) ->
                RemarkSummary(
                    remark = remark,
                    count = list.size,
                    hasPinned = list.any { it.isPinned },
                    latestCreatedAt = list.maxOfOrNull { it.createdAt } ?: 0L
                )
            }
            .sortedWith(
                compareByDescending<RemarkSummary> { it.count }
                    .thenByDescending { it.hasPinned }
                    .thenByDescending { it.latestCreatedAt }
                    .thenBy { it.remark }
            )

        return RemarkCategoryBarModel(
            totalCount = items.size,
            namedRemarks = summaries,
            unremarkedCount = unremarkedCount
        )
    }

    fun filterByRemark(
        items: List<StowItem>,
        filter: RemarkFilter
    ): List<StowItem> = when (filter) {
        RemarkFilter.All -> items
        RemarkFilter.Unremarked -> items.filter { normalizeRemark(it.remark) == null }
        is RemarkFilter.Named -> items.filter { normalizeRemark(it.remark) == filter.remark }
    }

    fun groupByRemark(items: List<StowItem>): List<RemarkGroup> {
        if (items.isEmpty()) return emptyList()

        val namedMap = linkedMapOf<String, MutableList<StowItem>>()
        val unremarked = mutableListOf<StowItem>()

        for (item in items) {
            val normalized = normalizeRemark(item.remark)
            if (normalized == null) {
                unremarked.add(item)
            } else {
                namedMap.getOrPut(normalized) { mutableListOf() }.add(item)
            }
        }

        val namedGroups = namedMap.entries
            .map { (remark, list) ->
                val sortedItems = list.sortedWith(itemComparator)
                RemarkGroup(
                    key = "$PREFIX_NAMED$remark",
                    label = remark,
                    isUnremarked = false,
                    items = sortedItems
                )
            }
            .sortedWith(
                compareByDescending<RemarkGroup> { group -> group.items.any { it.isPinned } }
                    .thenByDescending { group -> group.items.maxOfOrNull { it.createdAt } ?: 0L }
                    .thenBy { it.label }
            )

        return if (unremarked.isEmpty()) {
            namedGroups
        } else {
            namedGroups + RemarkGroup(
                key = KEY_UNREMARKED,
                label = "未备注",
                isUnremarked = true,
                items = unremarked.sortedWith(itemComparator)
            )
        }
    }

    fun suggestRemarks(
        items: List<StowItem>,
        limit: Int = 12
    ): List<String> {
        val grouped = linkedMapOf<String, MutableList<StowItem>>()
        for (item in items) {
            val normalized = normalizeRemark(item.remark) ?: continue
            grouped.getOrPut(normalized) { mutableListOf() }.add(item)
        }
        return grouped.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, MutableList<StowItem>>> { it.value.size }
                    .thenByDescending { entry -> entry.value.maxOfOrNull { it.updatedAt } ?: 0L }
                    .thenBy { it.key }
            )
            .take(limit)
            .map { it.key }
    }
}
