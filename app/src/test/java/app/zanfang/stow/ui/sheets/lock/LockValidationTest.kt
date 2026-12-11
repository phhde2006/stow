package app.zanfang.stow.ui.sheets.lock

import app.zanfang.stow.data.MIN_PASSWORD_LENGTH
import app.zanfang.stow.data.SecurityQuestionInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LockValidationTest {

    @Test
    fun `password too short is rejected`() {
        assertEquals(
            "密码至少需要 $MIN_PASSWORD_LENGTH 位",
            validateNewPasswordPair("1", "1")
        )
    }

    @Test
    fun `mismatched confirmation is rejected`() {
        assertEquals(
            "两次输入的密码不一致",
            validateNewPasswordPair("1234", "12345")
        )
    }

    @Test
    fun `valid password pair passes`() {
        assertNull(validateNewPasswordPair("1234", "1234"))
    }

    @Test
    fun `security questions must be filled and unique`() {
        val empty = listOf(
            SecurityQuestionInput("", "a"),
            SecurityQuestionInput("q2", "b"),
            SecurityQuestionInput("q3", "c")
        )
        assertEquals("密保问题不能为空", validateSecurityQuestionInputs(empty))

        val duplicated = listOf(
            SecurityQuestionInput("same", "a"),
            SecurityQuestionInput("same", "b"),
            SecurityQuestionInput("q3", "c")
        )
        assertEquals("三个密保问题不能重复", validateSecurityQuestionInputs(duplicated))

        val missingAnswer = listOf(
            SecurityQuestionInput("q1", "a"),
            SecurityQuestionInput("q2", " "),
            SecurityQuestionInput("q3", "c")
        )
        assertEquals("三个问题的答案都要填", validateSecurityQuestionInputs(missingAnswer))

        val valid = listOf(
            SecurityQuestionInput("q1", "a"),
            SecurityQuestionInput("q2", "b"),
            SecurityQuestionInput("q3", "c")
        )
        assertNull(validateSecurityQuestionInputs(valid))
    }
}
