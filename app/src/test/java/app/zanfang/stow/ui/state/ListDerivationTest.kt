package app.zanfang.stow.ui.state

import app.zanfang.stow.data.ItemKind
import app.zanfang.stow.data.ItemStatus
import app.zanfang.stow.data.RetentionPolicy
import app.zanfang.stow.data.StowItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListDerivationTest {

    private val now = 1_000_000L

    private fun item(
        id: String,
        rawText: String = "内容$id",
        status: ItemStatus = ItemStatus.ACTIVE,
        encrypted: Boolean = false,
        remark: String? = null,
        pinned: Boolean = false,
        expiresAt: Long? = null,
        completedAt: Long? = null,
        createdAt: Long = 0L
    ) = StowItem(
        id = id,
        kind = ItemKind.NOTE,
        rawText = rawText,
        createdAt = createdAt,
        updatedAt = createdAt,
        retention = RetentionPolicy.KEEP,
        expiresAt = expiresAt,
        isPinned = pinned,
        status = status,
        completedAt = completedAt,
        isEncrypted = encrypted,
        remark = remark
    )

    @Test
    fun `active excludes encrypted expired and archived`() {
        val items = listOf(
            item("a"),
            item("b", encrypted = true),
            item("c", status = ItemStatus.COMPLETED),
            item("d", expiresAt = now - 1),
            item("e", expiresAt = now + 60_000)
        )

        val result = activeBaseItems(items, now).map { it.id }

        assertEquals(listOf("a", "e"), result)
    }

    @Test
    fun `pinned items always come first`() {
        val items = listOf(
            item("new", createdAt = 500),
            item("pinned", pinned = true, createdAt = 1),
            item("older", createdAt = 100)
        )

        assertEquals(listOf("pinned", "new", "older"), activeBaseItems(items, now).map { it.id })
    }

    @Test
    fun `tab count stays at search hits when a remark filter is applied`() {
        val items = listOf(
            item("a", remark = "快递"),
            item("b", remark = "快递"),
            item("c", remark = "公司")
        )

        val section = deriveActiveSection(
            items = items,
            query = "",
            nowMillis = now,
            filterKey = "NAMED:快递",
            grouped = false
        )

        assertEquals(3, section.searchMatched.size)
        assertEquals(2, section.filtered.size)
        assertEquals(3, tabCounts(section, emptyList(), deriveVaultSection(
            items = items, query = "", isVaultUnlocked = false, filterKey = "", grouped = false
        ), isVaultUnlocked = false).active)
    }

    @Test
    fun `vault section is empty while locked and isolated when unlocked`() {
        val items = listOf(
            item("plain"),
            item("secret", encrypted = true)
        )

        val locked = deriveVaultSection(items, "", isVaultUnlocked = false, filterKey = "", grouped = false)
        val unlocked = deriveVaultSection(items, "", isVaultUnlocked = true, filterKey = "", grouped = false)

        assertTrue(locked.filtered.isEmpty())
        assertEquals(listOf("secret"), unlocked.filtered.map { it.id })
        assertFalse(unlocked.filtered.any { !it.isEncrypted })
    }

    @Test
    fun `groups only built when grouping is on`() {
        val items = listOf(
            item("a", remark = "快递"),
            item("b", remark = "公司")
        )

        val flat = deriveActiveSection(items, "", now, "", grouped = false)
        val grouped = deriveActiveSection(items, "", now, "", grouped = true)

        assertTrue(flat.groups.isEmpty())
        assertEquals(2, grouped.groups.size)
    }

    @Test
    fun `archive keeps completed and expired but drops purged entries`() {
        val items = listOf(
            item("active"),
            item("done", status = ItemStatus.COMPLETED, completedAt = now - 1_000),
            item("expired", expiresAt = now - 1, status = ItemStatus.ARCHIVED)
        )

        val kept = deriveArchiveItems(items, query = "", nowMillis = now, archiveRetentionMillis = null)
        assertEquals(listOf("done", "expired"), kept.map { it.id })

        val purged = deriveArchiveItems(items, query = "", nowMillis = now, archiveRetentionMillis = 1L)
        assertTrue(purged.isEmpty())
    }

    @Test
    fun `query matches remark and kind label`() {
        val items = listOf(item("a", rawText = "6-2-1034", remark = "公司"), item("b", rawText = "别的内容"))

        val byRemark = deriveActiveSection(items, "公司", now, "", grouped = false)
        val byKind = deriveActiveSection(items, "暂放", now, "", grouped = false)

        assertEquals(listOf("a"), byRemark.filtered.map { it.id })
        assertEquals(2, byKind.filtered.size)
    }

    @Test
    fun `invalid remark filter resolves back to all`() {
        val section = deriveActiveSection(
            items = listOf(item("a", remark = "快递")),
            query = "",
            nowMillis = now,
            filterKey = "NAMED:已经不存在",
            grouped = false
        )

        assertEquals(app.zanfang.stow.domain.RemarkFilter.All, section.effectiveFilter)
        assertEquals(1, section.filtered.size)
    }
}
