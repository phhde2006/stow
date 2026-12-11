package app.zanfang.stow.ui.sheets.lock

import app.zanfang.stow.data.MIN_PASSWORD_LENGTH
import app.zanfang.stow.data.REQUIRED_SECURITY_QUESTION_COUNT
import app.zanfang.stow.data.SecurityQuestionInput

/** 纯校验函数，便于单测与复用。 */
internal fun validateNewPasswordPair(password: String, confirm: String): String? {
    if (password.length < MIN_PASSWORD_LENGTH) {
        return "密码至少需要 $MIN_PASSWORD_LENGTH 位"
    }
    if (password != confirm) {
        return "两次输入的密码不一致"
    }
    return null
}

internal fun validateSecurityQuestionInputs(inputs: List<SecurityQuestionInput>): String? {
    if (inputs.size != REQUIRED_SECURITY_QUESTION_COUNT) {
        return "请完整填写 $REQUIRED_SECURITY_QUESTION_COUNT 个密保问题"
    }
    val trimmedQuestions = inputs.map { it.question.trim() }
    if (trimmedQuestions.any { it.isEmpty() }) {
        return "密保问题不能为空"
    }
    if (trimmedQuestions.distinct().size != REQUIRED_SECURITY_QUESTION_COUNT) {
        return "三个密保问题不能重复"
    }
    if (inputs.any { it.answer.trim().isEmpty() }) {
        return "三个问题的答案都要填"
    }
    return null
}
