package app.zanfang.stow.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class StowRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class TestDocumentIO(private val file: File) : DocumentFileIO {
        var failNextWrite: Boolean = false

        override fun exists(): Boolean = file.exists()

        override fun readUtf8(): String = file.readText(Charsets.UTF_8)

        override fun writeUtf8Atomic(content: String) {
            if (failNextWrite) {
                failNextWrite = false
                throw IOException("Simulated disk full")
            }
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(content, Charsets.UTF_8)
            if (file.exists()) file.delete()
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    @Test
    fun concurrentSaves_neverDropItems_andIdempotentById() = runBlocking {
        val dir = tempFolder.newFolder("repo_concurrent")
        val io = TestDocumentIO(File(dir, "stow_items.json"))
        val repo = StowRepository(baseDir = dir, documentIO = io)

        // 并发写入 12 条不同记录
        val results = (1..12).map { idx ->
            async {
                repo.addItem(
                    itemId = "item-$idx",
                    rawText = "取件码：0000$idx",
                    retention = RetentionPolicy.HOURS_24,
                    nowMillis = 1_000_000L + idx
                )
            }
        }.awaitAll()

        assertTrue(results.all { it is MutationResult.Success })
        assertEquals(12, repo.snapshot.value.items.size)

        // 同 ID 重复提交（模拟连点/旋转重试）应幂等
        val dup = repo.addItem(
            itemId = "item-1",
            rawText = "取件码：00001",
            retention = RetentionPolicy.HOURS_24,
            nowMillis = 2_000_000L
        )
        assertTrue(dup is MutationResult.Success)
        assertEquals(12, repo.snapshot.value.items.size)
    }

    @Test
    fun corruptedJson_orUnknownSchema_entersReadOnlyAndPreservesFile() = runBlocking {
        val dir = tempFolder.newFolder("repo_corrupt")
        val jsonFile = File(dir, "stow_items.json")
        jsonFile.writeText("{not valid json", Charsets.UTF_8)

        val repo = StowRepository(baseDir = dir, documentIO = TestDocumentIO(jsonFile))
        val snap = repo.ensureInitialized(1_000L)
        assertTrue(snap.isReadOnly)

        val writeAttempt = repo.addItem(rawText = "test", retention = RetentionPolicy.HOURS_24, nowMillis = 2_000L)
        assertTrue(writeAttempt is MutationResult.Failure)
        // 原文件必须被原样保留
        assertEquals("{not valid json", jsonFile.readText(Charsets.UTF_8))

        // 未知 schemaVersion 同样进入只读保护
        val dir2 = tempFolder.newFolder("repo_future_schema")
        val futureFile = File(dir2, "stow_items.json")
        val futureContent = """{"schemaVersion":99,"widgetShortcutItemId":null,"items":[]}"""
        futureFile.writeText(futureContent, Charsets.UTF_8)
        val repo2 = StowRepository(baseDir = dir2, documentIO = TestDocumentIO(futureFile))
        assertTrue(repo2.ensureInitialized(1_000L).isReadOnly)
        assertEquals(futureContent, futureFile.readText(Charsets.UTF_8))
    }

    @Test
    fun expiration_undoComplete_restore_andPinDoesNotChangeExpiry() = runBlocking {
        val dir = tempFolder.newFolder("repo_lifecycle")
        val io = TestDocumentIO(File(dir, "stow_items.json"))
        val repo = StowRepository(baseDir = dir, documentIO = io)

        val t0 = 1_000_000L
        val addRes = repo.addItem(
            itemId = "p1",
            rawText = "取件码：001234",
            retention = RetentionPolicy.HOURS_24,
            nowMillis = t0
        ) as MutationResult.Success
        val origExpiresAt = addRes.item!!.expiresAt!!

        // 置顶不改变期限
        val pinRes = repo.togglePin("p1", nowMillis = t0 + 10_000L) as MutationResult.Success
        assertTrue(pinRes.item!!.isPinned)
        assertEquals(origExpiresAt, pinRes.item!!.expiresAt)

        // 先收走，再在超过原期限后撤销 -> 应进入 ARCHIVED 而非复活
        repo.markCompleted("p1", nowMillis = t0 + 20_000L)
        val undoAfterExpiry = repo.undoComplete("p1", nowMillis = origExpiresAt + 1L) as MutationResult.Success
        assertEquals(ItemStatus.ARCHIVED, undoAfterExpiry.item!!.status)

        // 主动恢复到待用 -> 重新计时
        val tRestore = origExpiresAt + 5_000L
        val restoreRes = repo.restoreToActive("p1", nowMillis = tRestore) as MutationResult.Success
        assertEquals(ItemStatus.ACTIVE, restoreRes.item!!.status)
        assertEquals(tRestore + RetentionPolicy.HOURS_24.durationMillis!!, restoreRes.item!!.expiresAt)
    }

    @Test
    fun attachmentRollback_deleteUnbindsWidget_andOrphanCleanupIgnoresStaging() = runBlocking {
        val dir = tempFolder.newFolder("repo_attach")
        val io = TestDocumentIO(File(dir, "stow_items.json"))
        val repo = StowRepository(baseDir = dir, documentIO = io)

        val stagingDir = File(dir, "staging").apply { mkdirs() }
        val staged1 = File(stagingDir, "ready_1.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

        // 模拟索引写失败 -> 刚提交的目标附件应回滚删除，但保留 staged1 草稿供用户重试
        io.failNextWrite = true
        val failed = repo.addItem(
            itemId = "img-fail",
            rawText = "截图",
            retention = RetentionPolicy.HOURS_24,
            stagedImageFile = staged1,
            nowMillis = 10_000L
        )
        assertTrue(failed is MutationResult.Failure)
        assertFalse(File(dir, "attachments/img-fail.jpg").exists())
        assertTrue(staged1.exists())
        assertTrue(repo.snapshot.value.items.isEmpty())

        // 重试同草稿 -> 成功落盘并清理暂存文件
        val retried = repo.addItem(
            itemId = "img-fail",
            rawText = "截图",
            retention = RetentionPolicy.HOURS_24,
            stagedImageFile = staged1,
            nowMillis = 10_500L
        )
        assertTrue(retried is MutationResult.Success)
        assertTrue(File(dir, "attachments/img-fail.jpg").exists())
        assertFalse(staged1.exists())
    }

    @Test
    fun coldStartExpirationWriteFailure_preservesLastPersistedSnapshot() = runBlocking {
        val dir = tempFolder.newFolder("repo_cold_expire_fail")
        val jsonFile = File(dir, "stow_items.json")
        val io1 = TestDocumentIO(jsonFile)
        val repo1 = StowRepository(baseDir = dir, documentIO = io1)
        repo1.addItem(
            itemId = "exp-1",
            rawText = "取件码：001234",
            retention = RetentionPolicy.HOURS_24,
            nowMillis = 1_000L
        )

        // 冷启动时已到期，但写盘失败 -> 内存必须保留磁盘上的原状，不冒充已提交
        val io2 = TestDocumentIO(jsonFile).apply { failNextWrite = true }
        val repo2 = StowRepository(baseDir = dir, documentIO = io2)
        val afterExpiry = 1_000L + RetentionPolicy.HOURS_24.durationMillis!! + 5_000L
        val snap = repo2.ensureInitialized(afterExpiry)
        assertEquals(ItemStatus.ACTIVE, snap.items.single().status)

        // 下次重试写盘恢复正常 -> 正式落盘为 ARCHIVED
        val snap2 = repo2.reconcileExpiredItems(afterExpiry)
        assertEquals(ItemStatus.ARCHIVED, snap2.items.single().status)
    }

    @Test
    fun strictAtomicDocumentIO_writesAndReadsBackCleanly() {
        val dir = tempFolder.newFolder("repo_strict_io")
        val target = File(dir, "stow_items.json")
        val io = StrictAtomicDocumentIO(target)
        assertFalse(io.exists())
        io.writeUtf8Atomic("""{"schemaVersion":1,"items":[]}""")
        assertTrue(io.exists())
        assertEquals("""{"schemaVersion":1,"items":[]}""", io.readUtf8())
    }

    @Test
    fun deleteUnbindsWidget_andOrphanCleanupIgnoresStaging() = runBlocking {
        val dir = tempFolder.newFolder("repo_orphan")
        val io = TestDocumentIO(File(dir, "stow_items.json"))
        val repo = StowRepository(baseDir = dir, documentIO = io)
        val stagingDir = File(dir, "staging").apply { mkdirs() }

        // 正常写入 + 绑定桌面微件快捷入口
        val staged2 = File(stagingDir, "ready_2.jpg").apply { writeBytes(byteArrayOf(5, 6, 7, 8)) }
        val ok = repo.addItem(
            itemId = "img-ok",
            rawText = "B2-C084",
            retention = RetentionPolicy.HOURS_24,
            stagedImageFile = staged2,
            nowMillis = 20_000L
        )
        assertTrue(ok is MutationResult.Success)
        val committedFile = File(dir, "attachments/img-ok.jpg")
        assertTrue(committedFile.exists())

        repo.setWidgetShortcut("img-ok", nowMillis = 20_500L)
        assertEquals("img-ok", repo.snapshot.value.widgetShortcutItemId)

        // 永久删除 -> 先解绑并写索引，再删附件
        val del = repo.deletePermanently("img-ok", nowMillis = 21_000L)
        assertTrue(del is MutationResult.Success)
        assertNull(repo.snapshot.value.widgetShortcutItemId)
        assertFalse(committedFile.exists())

        // 验证孤儿清扫只清 attachments/ 不碰 staging/
        val orphan = File(dir, "attachments/orphan.jpg").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(9, 9))
        }
        val activeStaging = File(stagingDir, "in_progress.tmp").apply { writeBytes(byteArrayOf(1)) }
        val repoReloaded = StowRepository(baseDir = dir, documentIO = TestDocumentIO(File(dir, "stow_items.json")))
        val snap = repoReloaded.ensureInitialized(30_000L)
        assertNotNull(snap)
        assertFalse(orphan.exists())
        assertTrue(activeStaging.exists())
    }

    @Test
    fun encryptedVault_isolatesShortcutAndClearsOnlyEncryptedItems() = runBlocking {
        val dir = tempFolder.newFolder("vault")
        val repo = StowRepository(baseDir = dir, documentIO = TestDocumentIO(File(dir, "stow_items.json")))

        val normalRes = repo.addItem(
            itemId = "normal-1",
            rawText = "普通取件码 1234",
            retention = RetentionPolicy.HOURS_24,
            isEncrypted = false,
            nowMillis = 10_000L
        )
        val vaultRes = repo.addItem(
            itemId = "vault-1",
            rawText = "机密备忘 9988",
            retention = RetentionPolicy.KEEP,
            isEncrypted = true,
            nowMillis = 11_000L
        )
        assertTrue(normalRes is MutationResult.Success)
        assertTrue(vaultRes is MutationResult.Success)

        // 加密条目禁止设为桌面快捷入口
        val shortcutRes = repo.setWidgetShortcut("vault-1", nowMillis = 12_000L)
        assertTrue(shortcutRes is MutationResult.Failure)

        // 清空加密区只删加密条目，保留普通条目
        val clearRes = repo.deleteAllEncryptedItems(nowMillis = 13_000L)
        assertTrue(clearRes is MutationResult.Success)
        val remainingIds = repo.snapshot.value.items.map { it.id }
        assertEquals(listOf("normal-1"), remainingIds)
    }

    @Test
    fun remarkPersistence_updateAndBackwardCompatibleOldJson() = runBlocking {
        val dir = tempFolder.newFolder("repo_remark")
        val jsonFile = File(dir, "stow_items.json")
        // 模拟旧版本（v1.0.4）不包含 remark 字段的 JSON 文件
        jsonFile.writeText(
            """{"schemaVersion":1,"widgetShortcutItemId":null,"items":[{"id":"legacy-1","kind":"NOTE","rawText":"旧条目","primaryValue":null,"secondaryHint":null,"imageFileName":null,"createdAt":1000,"updatedAt":1000,"retention":"KEEP","expiresAt":null,"isPinned":false,"status":"ACTIVE","archivedAt":null,"completedAt":null,"useRawTextAsCopyTarget":false,"isEncrypted":false}]}""",
            Charsets.UTF_8
        )

        val repo = StowRepository(baseDir = dir, documentIO = TestDocumentIO(jsonFile))
        val snap = repo.ensureInitialized(2_000L)
        assertFalse(snap.isReadOnly)
        assertEquals(1, snap.items.size)
        assertNull(snap.items.single().remark)

        // 新建带备注的条目（自动规整空白）
        val addRes = repo.addItem(
            itemId = "r-1",
            rawText = "取件码：668899",
            retention = RetentionPolicy.HOURS_24,
            remark = "  快递  ",
            nowMillis = 3_000L
        ) as MutationResult.Success
        assertEquals("快递", addRes.item!!.remark)

        // 只改文本不改备注时保留原备注
        val keepRemark = repo.updateItemText(
            itemId = "r-1",
            newRawText = "取件码：668899 菜鸟驿站",
            useRawTextAsCopyTarget = false,
            nowMillis = 4_000L
        ) as MutationResult.Success
        assertEquals("快递", keepRemark.item!!.remark)

        // 同时修改备注并支持清空
        val changeRemark = repo.updateItemText(
            itemId = "r-1",
            newRawText = "取件码：668899 菜鸟驿站",
            useRawTextAsCopyTarget = false,
            remark = "公司快递",
            updateRemark = true,
            nowMillis = 5_000L
        ) as MutationResult.Success
        assertEquals("公司快递", changeRemark.item!!.remark)

        val clearRemark = repo.updateItemText(
            itemId = "r-1",
            newRawText = "取件码：668899 菜鸟驿站",
            useRawTextAsCopyTarget = false,
            remark = "   ",
            updateRemark = true,
            nowMillis = 6_000L
        ) as MutationResult.Success
        assertNull(clearRemark.item!!.remark)
    }

    @Test
    fun archiveAutoPurge_deletesOnlyDueArchivedItemsAndAttachments_andHandlesWriteFailure() = runBlocking {
        val dir = tempFolder.newFolder("repo_archive_purge")
        val io = TestDocumentIO(File(dir, "stow_items.json"))
        val repo = StowRepository(baseDir = dir, documentIO = io)
        val stagingDir = File(dir, "staging").apply { mkdirs() }
        val stagedImg = File(stagingDir, "old_img.jpg").apply { writeBytes(byteArrayOf(7, 8, 9, 10)) }

        val t0 = 1_000_000L
        val dayMs = 24L * 3600_000L
        val purge7d = ArchiveRetentionPolicy.DAYS_7.durationMillis!!

        repo.addItem(
            itemId = "active-keep",
            rawText = "正常待用条目",
            retention = RetentionPolicy.KEEP,
            nowMillis = t0
        )
        repo.addItem(
            itemId = "vault-keep",
            rawText = "加密区条目",
            retention = RetentionPolicy.KEEP,
            isEncrypted = true,
            nowMillis = t0
        )
        repo.addItem(
            itemId = "archived-img",
            rawText = "要收走的带图条目",
            retention = RetentionPolicy.HOURS_24,
            stagedImageFile = stagedImg,
            nowMillis = t0
        )
        repo.addItem(
            itemId = "active-expire-later",
            rawText = "1天后到期进入已收走",
            retention = RetentionPolicy.HOURS_24,
            nowMillis = t0
        )

        // t0 时手动收走 archived-img
        repo.markCompleted("archived-img", nowMillis = t0 + 1_000L)
        val imgFile = File(dir, "attachments/archived-img.jpg")
        assertTrue(imgFile.exists())

        // 1.5 天后：active-expire-later 到期转入 ARCHIVED，archived-img 还未满 7 天应保留
        val t1 = t0 + dayMs + 12L * 3600_000L
        val snap1 = repo.reconcileExpiredItems(nowMillis = t1, archiveRetentionMillis = purge7d)
        assertEquals(4, snap1.items.size)
        assertEquals(ItemStatus.ARCHIVED, snap1.items.first { it.id == "active-expire-later" }.status)
        assertTrue(imgFile.exists())

        // 选择“不自动删除”(null) 时，即使过 30 天也不清理
        val snapNever = repo.reconcileExpiredItems(nowMillis = t0 + 30L * dayMs, archiveRetentionMillis = null)
        assertEquals(4, snapNever.items.size)
        assertTrue(imgFile.exists())

        // 7 天 + 1 分钟后：archived-img 到期应清理；若写盘失败则保留条目和图片
        val tPurge1 = t0 + purge7d + 60_000L
        io.failNextWrite = true
        val snapFail = repo.reconcileExpiredItems(nowMillis = tPurge1, archiveRetentionMillis = purge7d)
        assertEquals(4, snapFail.items.size)
        assertTrue(imgFile.exists())

        // 写盘恢复后：archived-img 被彻底删除且图片附件已删，其余 3 条（含刚归档未满 7 天的 active-expire-later）保留
        val snapPurged1 = repo.reconcileExpiredItems(nowMillis = tPurge1, archiveRetentionMillis = purge7d)
        assertEquals(
            setOf("active-keep", "vault-keep", "active-expire-later"),
            snapPurged1.items.map { it.id }.toSet()
        )
        assertFalse(imgFile.exists())

        // 再过 2 天（距 active-expire-later 归档满 7 天）：active-expire-later 也被彻底清理，只剩待用与加密区
        val snapPurged2 = repo.reconcileExpiredItems(nowMillis = t1 + purge7d + 1_000L, archiveRetentionMillis = purge7d)
        assertEquals(
            setOf("active-keep", "vault-keep"),
            snapPurged2.items.map { it.id }.toSet()
        )
    }
}
