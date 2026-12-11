package app.zanfang.stow.domain

import app.zanfang.stow.data.ItemKind
import app.zanfang.stow.data.RetentionPolicy
import app.zanfang.stow.data.StowItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemarkOrganizerTest {

    private fun sampleItem(
        id: String,
        remark: String? = null,
        createdAt: Long = 1_000L,
        updatedAt: Long = createdAt,
        isPinned: Boolean = false
    ) = StowItem(
        id = id,
        kind = ItemKind.NOTE,
        rawText = "内容 $id",
        createdAt = createdAt,
        updatedAt = updatedAt,
        retention = RetentionPolicy.HOURS_24,
        isPinned = isPinned,
        remark = remark
    )

    @Test
    fun normalizeRemark_collapsesWhitespaceAndEnforcesMaxLength() {
        assertNull(normalizeRemark(null))
        assertNull(normalizeRemark("   \n\t  "))
        assertEquals("快递 柜", normalizeRemark("  快递\n\t柜  "))
        val longText = "一".repeat(40)
        assertEquals(MAX_REMARK_LENGTH, normalizeRemark(longText)!!.length)
    }

    @Test
    fun remarkFilter_stateKeyRoundtrip_avoidsSentinelCollision() {
        assertEquals(RemarkFilter.All, RemarkFilter.fromStateKey(RemarkFilter.All.toStateKey()))
        assertEquals(
            RemarkFilter.Unremarked,
            RemarkFilter.fromStateKey(RemarkFilter.Unremarked.toStateKey())
        )
        val tricky = RemarkFilter.Named("__UNREMARKED__")
        assertEquals(tricky, RemarkFilter.fromStateKey(tricky.toStateKey()))
    }

    @Test
    fun categoryBar_filter_andResolveEffectiveFilter() {
        val items = listOf(
            sampleItem("1", remark = "快递", createdAt = 100L),
            sampleItem("2", remark = "快递", createdAt = 300L),
            sampleItem("3", remark = "工作", createdAt = 400L, isPinned = true),
            sampleItem("4", remark = null, createdAt = 200L)
        )

        val bar = RemarkOrganizer.buildCategoryBar(items)
        assertEquals(4, bar.totalCount)
        assertEquals(1, bar.unremarkedCount)
        assertEquals(listOf("快递", "工作"), bar.namedRemarks.map { it.remark })
        assertEquals(listOf(2, 1), bar.namedRemarks.map { it.count })

        assertEquals(
            listOf("1", "2"),
            RemarkOrganizer.filterByRemark(items, RemarkFilter.Named("快递")).map { it.id }
        )
        assertEquals(
            listOf("4"),
            RemarkOrganizer.filterByRemark(items, RemarkFilter.Unremarked).map { it.id }
        )

        // 不存在的备注自动回退为 All
        assertEquals(
            RemarkFilter.All,
            RemarkOrganizer.resolveEffectiveFilter(RemarkFilter.Named("已删备注"), items)
        )
        // 搜索结果为 0 时仍保留已选中备注芯片（count = 0）
        val emptySearchBar = RemarkOrganizer.buildCategoryBar(
            items = emptyList(),
            selectedFilter = RemarkFilter.Named("快递")
        )
        assertEquals(1, emptySearchBar.namedRemarks.size)
        assertEquals("快递", emptySearchBar.namedRemarks.single().remark)
        assertEquals(0, emptySearchBar.namedRemarks.single().count)
    }

    @Test
    fun groupByRemark_ordersPinnedGroupsFirstAndUnremarkedLast() {
        val items = listOf(
            sampleItem("a", remark = null, createdAt = 900L, isPinned = true),
            sampleItem("b", remark = "快递", createdAt = 500L),
            sampleItem("c", remark = "工作", createdAt = 200L, isPinned = true),
            sampleItem("d", remark = "快递", createdAt = 800L)
        )

        val groups = RemarkOrganizer.groupByRemark(items)
        assertEquals(listOf("工作", "快递", "未备注"), groups.map { it.label })
        assertEquals(listOf("d", "b"), groups[1].items.map { it.id })
        assertEquals(listOf("a"), groups[2].items.map { it.id })
    }

    @Test
    fun suggestRemarks_ordersByFrequencyThenRecency() {
        val items = listOf(
            sampleItem("1", remark = "快递", updatedAt = 100L),
            sampleItem("2", remark = "工作", updatedAt = 500L),
            sampleItem("3", remark = "快递", updatedAt = 200L),
            sampleItem("4", remark = "账单", updatedAt = 300L),
            sampleItem("5", remark = null, updatedAt = 900L)
        )
        assertEquals(listOf("快递", "工作", "账单"), RemarkOrganizer.suggestRemarks(items))
    }
}
