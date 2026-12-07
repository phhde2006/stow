package app.zanfang.stow.domain

import app.zanfang.stow.data.ItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmartExtractorTest {

    @Test
    fun pickupCode_strongLabelsAndLeadingZeros_hit() {
        val c1 = SmartExtractor.extract("【菜鸟驿站】您的包裹已到，取件码：12-3-4567，请尽快领取")
        assertEquals(ItemKind.PICKUP_CODE, c1.kind)
        assertEquals("12-3-4567", c1.primaryValue)

        val c2 = SmartExtractor.extract("丰巢取件码：001234")
        assertEquals(ItemKind.PICKUP_CODE, c2.kind)
        assertEquals("001234", c2.primaryValue)

        val c3 = SmartExtractor.extract("取件码：00123456")
        assertEquals(ItemKind.PICKUP_CODE, c3.kind)
        assertEquals("00123456", c3.primaryValue)

        // 年份不能全局拉黑：有强标签应命中
        val c4 = SmartExtractor.extract("取件码：2026")
        assertEquals(ItemKind.PICKUP_CODE, c4.kind)
        assertEquals("2026", c4.primaryValue)

        // 全角数字、全角冒号、长连字符规范化
        val c5 = SmartExtractor.extract("取件码：１２—３—０８１４")
        assertEquals(ItemKind.PICKUP_CODE, c5.kind)
        assertEquals("12-3-0814", c5.primaryValue)

        // 成对括号与紧跟中文
        val c6 = SmartExtractor.extract("【丰巢】凭取件码「001234」取件")
        assertEquals(ItemKind.PICKUP_CODE, c6.kind)
        assertEquals("001234", c6.primaryValue)

        val c7 = SmartExtractor.extract("菜鸟驿站取件码【12-3-4567】请及时领取")
        assertEquals(ItemKind.PICKUP_CODE, c7.kind)
        assertEquals("12-3-4567", c7.primaryValue)

        val c8 = SmartExtractor.extract("凭取件码001234取件")
        assertEquals(ItemKind.PICKUP_CODE, c8.kind)
        assertEquals("001234", c8.primaryValue)
    }

    @Test
    fun pickupCode_overlongAndPhoneNumber_mustNotTruncate() {
        val phoneWithTag = SmartExtractor.extract("取件码：13800138000")
        assertEquals(ItemKind.NOTE, phoneWithTag.kind)
        assertNull(phoneWithTag.primaryValue)

        val overlong = SmartExtractor.extract("取件码：1234567890123")
        assertEquals(ItemKind.NOTE, overlong.kind)
        assertNull(overlong.primaryValue)
    }

    @Test
    fun pickupCode_falsePositives_mustNotHit() {
        // 丰巢柜号不是取件码
        val r1 = SmartExtractor.extract("丰巢柜号 001234")
        assertEquals(ItemKind.NOTE, r1.kind)
        assertNull(r1.primaryValue)

        // 日期
        val r2 = SmartExtractor.extract("快递预计 2026-12-07 送达菜鸟驿站")
        assertEquals(ItemKind.NOTE, r2.kind)
        assertNull(r2.primaryValue)

        // 手机号
        val r3 = SmartExtractor.extract("菜鸟驿站联系电话 13800138000")
        assertEquals(ItemKind.NOTE, r3.kind)
        assertNull(r3.primaryValue)

        // 运单尾号
        val r4 = SmartExtractor.extract("顺丰运单尾号 4567 已放丰巢")
        assertEquals(ItemKind.NOTE, r4.kind)
        assertNull(r4.primaryValue)

        // 登录验证码
        val r5 = SmartExtractor.extract("【某应用】您的登录验证码为 654321，5分钟内有效")
        assertEquals(ItemKind.NOTE, r5.kind)
        assertNull(r5.primaryValue)
    }

    @Test
    fun parking_validAndBareFloor() {
        val p1 = SmartExtractor.extract("停在 B2区-089 靠近电梯")
        assertEquals(ItemKind.PARKING, p1.kind)
        assertEquals("B2区-089", p1.primaryValue)

        val p2 = SmartExtractor.extract("今天车停在 B2-C084")
        assertEquals(ItemKind.PARKING, p2.kind)
        assertEquals("B2-C084", p2.primaryValue)

        val p3 = SmartExtractor.extract("负二层 D09")
        assertEquals(ItemKind.PARKING, p3.kind)
        assertEquals("负二层 D09", p3.primaryValue)

        // 裸 B2 不命中
        val bare = SmartExtractor.extract("车停在 B2")
        assertEquals(ItemKind.NOTE, bare.kind)
        assertNull(bare.primaryValue)
    }

    @Test
    fun conflicts_degradeToNote() {
        // 两个不同取件码 -> 降级
        val twoCodes = SmartExtractor.extract("包裹1 取件码：001234，包裹2 取件码：005678")
        assertEquals(ItemKind.NOTE, twoCodes.kind)
        assertNull(twoCodes.primaryValue)

        // 取件码 + 车位同时成立 -> 降级
        val mixed = SmartExtractor.extract("先去 B2-C084 放东西，顺便拿取件码：001234")
        assertEquals(ItemKind.NOTE, mixed.kind)
        assertNull(mixed.primaryValue)

        // 双车位冲突 -> 降级
        val twoSpots = SmartExtractor.extract("车位 B2-C084 或 B1-A012")
        assertEquals(ItemKind.NOTE, twoSpots.kind)
        assertNull(twoSpots.primaryValue)

        // 强证据取件码 + 1 条链接 -> 主值仍是取件码
        val codeWithLink = SmartExtractor.extract("取件码：001234，查看详情 https://example.com/pkg/1")
        assertEquals(ItemKind.PICKUP_CODE, codeWithLink.kind)
        assertEquals("001234", codeWithLink.primaryValue)
    }

    @Test
    fun links_punctuationAndBalancedParentheses() {
        val l1 = SmartExtractor.extract("看这篇文章：https://en.wikipedia.org/wiki/Android_(operating_system)。")
        assertEquals(ItemKind.LINK, l1.kind)
        assertEquals("https://en.wikipedia.org/wiki/Android_(operating_system)", l1.primaryValue)
        assertEquals("en.wikipedia.org", l1.secondaryHint)

        val l2 = SmartExtractor.extract("(详见 https://developer.android.com/guide)")
        assertEquals(ItemKind.LINK, l2.kind)
        assertEquals("https://developer.android.com/guide", l2.primaryValue)

        // 多链接不强猜
        val twoLinks = SmartExtractor.extract("https://a.com 和 https://b.com")
        assertEquals(ItemKind.NOTE, twoLinks.kind)
        assertNull(twoLinks.primaryValue)
    }
}
