package app.zanfang.stow.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockCryptoTest {

    private val sampleQuestions = listOf(
        SecurityQuestionInput("你小学的学校叫什么？", "实验小学"),
        SecurityQuestionInput("你最喜欢的一部电影叫什么？", "Inception"),
        SecurityQuestionInput("你的第一只宠物叫什么？", "咪咪")
    )

    @Test
    fun buildConfig_hashesPasswordAndAnswersWithUniqueSalts() {
        val config1 = AppLockCrypto.buildConfig("1234", sampleQuestions)
        val config2 = AppLockCrypto.buildConfig("1234", sampleQuestions)

        assertTrue(config1.isValidConfigured)
        assertNotEquals(config1.passwordSaltBase64, config2.passwordSaltBase64)
        assertNotEquals(config1.passwordHashBase64, config2.passwordHashBase64)
        assertTrue(AppLockCrypto.verifyPassword(config1, "1234"))
        assertFalse(AppLockCrypto.verifyPassword(config1, "1235"))
    }

    @Test
    fun verifySecurityAnswers_requiresAllThreeAndNormalizesCaseAndWhitespace() {
        val config = AppLockCrypto.buildConfig("abcd", sampleQuestions)

        // 首尾空格和英文大小写应容错
        assertTrue(
            AppLockCrypto.verifySecurityAnswers(
                config,
                listOf(" 实验小学 ", "inception", "咪咪 ")
            )
        )

        // 任意一个答错必须失败
        assertFalse(
            AppLockCrypto.verifySecurityAnswers(
                config,
                listOf("实验小学", "Interstellar", "咪咪")
            )
        )
        assertFalse(
            AppLockCrypto.verifySecurityAnswers(
                config,
                listOf("实验小学", "Inception")
            )
        )
    }

    @Test
    fun resetPasswordAfterQuestionsVerified_replacesPasswordAndInvalidatesOld() {
        val config = AppLockCrypto.buildConfig("old123", sampleQuestions)
        assertTrue(
            AppLockCrypto.verifySecurityAnswers(
                config,
                listOf("实验小学", "inception", "咪咪")
            )
        )

        val updated = AppLockCrypto.withUpdatedPassword(config, "new456")
        assertFalse(AppLockCrypto.verifyPassword(updated, "old123"))
        assertTrue(AppLockCrypto.verifyPassword(updated, "new456"))
        // 原密保答案应继续有效
        assertTrue(
            AppLockCrypto.verifySecurityAnswers(
                updated,
                listOf("实验小学", "Inception", "咪咪")
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun buildConfig_rejectsDuplicateQuestions() {
        AppLockCrypto.buildConfig(
            "1234",
            listOf(
                SecurityQuestionInput("问题A", "答案1"),
                SecurityQuestionInput("问题A", "答案2"),
                SecurityQuestionInput("问题C", "答案3")
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun buildConfig_rejectsShortPassword() {
        AppLockCrypto.buildConfig("123", sampleQuestions)
    }
}
