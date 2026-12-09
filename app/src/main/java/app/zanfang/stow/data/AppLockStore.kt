package app.zanfang.stow.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

const val REQUIRED_SECURITY_QUESTION_COUNT = 3
const val MIN_PASSWORD_LENGTH = 4

val PRESET_SECURITY_QUESTIONS = listOf(
    "你小学的学校叫什么？",
    "你最喜欢的一部电影叫什么？",
    "你的第一只宠物叫什么？",
    "你出生的城市是哪里？",
    "你最常去的一家店叫什么？",
    "你最好朋友的昵称是什么？"
)

@Serializable
data class SecurityQuestionEntry(
    val question: String,
    val answerSaltBase64: String,
    val answerHashBase64: String
)

@Serializable
data class AppLockConfig(
    val enabled: Boolean = false,
    val passwordSaltBase64: String = "",
    val passwordHashBase64: String = "",
    val questions: List<SecurityQuestionEntry> = emptyList()
) {
    val isValidConfigured: Boolean
        get() = enabled &&
            passwordSaltBase64.isNotBlank() &&
            passwordHashBase64.isNotBlank() &&
            questions.size == REQUIRED_SECURITY_QUESTION_COUNT
}

data class SecurityQuestionInput(
    val question: String,
    val answer: String
)

object AppLockCrypto {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_LENGTH_BITS = 256

    private val secureRandom = SecureRandom()

    fun createSalt(): ByteArray = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }

    fun normalizeAnswer(raw: String): String = raw.trim().lowercase(Locale.ROOT)

    fun hashSecret(secret: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun hashWithNewSalt(secret: String): Pair<String, String> {
        val salt = createSalt()
        val hash = hashSecret(secret, salt)
        val encoder = Base64.getEncoder()
        return encoder.encodeToString(salt) to encoder.encodeToString(hash)
    }

    fun verifySecret(secret: String, saltBase64: String, hashBase64: String): Boolean {
        if (saltBase64.isBlank() || hashBase64.isBlank()) return false
        return runCatching {
            val decoder = Base64.getDecoder()
            val salt = decoder.decode(saltBase64)
            val expectedHash = decoder.decode(hashBase64)
            val actualHash = hashSecret(secret, salt)
            MessageDigest.isEqual(expectedHash, actualHash)
        }.getOrDefault(false)
    }

    fun buildConfig(
        password: String,
        questions: List<SecurityQuestionInput>
    ): AppLockConfig {
        require(password.length >= MIN_PASSWORD_LENGTH) { "密码至少需要 $MIN_PASSWORD_LENGTH 位" }
        require(questions.size == REQUIRED_SECURITY_QUESTION_COUNT) {
            "请设置 $REQUIRED_SECURITY_QUESTION_COUNT 个密保问题"
        }
        val normalizedQuestions = questions.map { it.question.trim() }
        require(normalizedQuestions.all { it.isNotEmpty() }) { "密保问题不能为空" }
        require(normalizedQuestions.distinct().size == REQUIRED_SECURITY_QUESTION_COUNT) {
            "三个密保问题不能重复"
        }
        val normalizedAnswers = questions.map { normalizeAnswer(it.answer) }
        require(normalizedAnswers.all { it.isNotEmpty() }) { "密保答案不能为空" }

        val (pwdSalt, pwdHash) = hashWithNewSalt(password)
        val entries = normalizedQuestions.zip(normalizedAnswers).map { (q, a) ->
            val (ansSalt, ansHash) = hashWithNewSalt(a)
            SecurityQuestionEntry(
                question = q,
                answerSaltBase64 = ansSalt,
                answerHashBase64 = ansHash
            )
        }
        return AppLockConfig(
            enabled = true,
            passwordSaltBase64 = pwdSalt,
            passwordHashBase64 = pwdHash,
            questions = entries
        )
    }

    fun verifyPassword(config: AppLockConfig, password: String): Boolean {
        if (!config.isValidConfigured) return false
        return verifySecret(password, config.passwordSaltBase64, config.passwordHashBase64)
    }

    fun verifySecurityAnswers(config: AppLockConfig, answers: List<String>): Boolean {
        if (!config.isValidConfigured) return false
        if (answers.size != REQUIRED_SECURITY_QUESTION_COUNT) return false
        return config.questions.zip(answers).all { (entry, rawAnswer) ->
            val normalized = normalizeAnswer(rawAnswer)
            normalized.isNotEmpty() && verifySecret(
                secret = normalized,
                saltBase64 = entry.answerSaltBase64,
                hashBase64 = entry.answerHashBase64
            )
        }
    }

    fun withUpdatedPassword(config: AppLockConfig, newPassword: String): AppLockConfig {
        require(config.isValidConfigured) { "尚未开启密码保护" }
        require(newPassword.length >= MIN_PASSWORD_LENGTH) { "密码至少需要 $MIN_PASSWORD_LENGTH 位" }
        val (pwdSalt, pwdHash) = hashWithNewSalt(newPassword)
        return config.copy(
            passwordSaltBase64 = pwdSalt,
            passwordHashBase64 = pwdHash
        )
    }

    fun withUpdatedQuestions(
        config: AppLockConfig,
        questions: List<SecurityQuestionInput>
    ): AppLockConfig {
        require(config.isValidConfigured) { "尚未开启密码保护" }
        require(questions.size == REQUIRED_SECURITY_QUESTION_COUNT) {
            "请设置 $REQUIRED_SECURITY_QUESTION_COUNT 个密保问题"
        }
        val normalizedQuestions = questions.map { it.question.trim() }
        require(normalizedQuestions.all { it.isNotEmpty() }) { "密保问题不能为空" }
        require(normalizedQuestions.distinct().size == REQUIRED_SECURITY_QUESTION_COUNT) {
            "三个密保问题不能重复"
        }
        val normalizedAnswers = questions.map { normalizeAnswer(it.answer) }
        require(normalizedAnswers.all { it.isNotEmpty() }) { "密保答案不能为空" }

        val entries = normalizedQuestions.zip(normalizedAnswers).map { (q, a) ->
            val (ansSalt, ansHash) = hashWithNewSalt(a)
            SecurityQuestionEntry(
                question = q,
                answerSaltBase64 = ansSalt,
                answerHashBase64 = ansHash
            )
        }
        return config.copy(questions = entries)
    }
}

class AppLockStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val APP_LOCK_CONFIG = stringPreferencesKey("app_lock_config_v1")
    }

    val configFlow: Flow<AppLockConfig> =
        context.stowPreferencesDataStore.data.map { prefs ->
            decodeConfig(prefs[Keys.APP_LOCK_CONFIG])
        }

    suspend fun currentConfig(): AppLockConfig = configFlow.first()

    suspend fun enableLock(password: String, questions: List<SecurityQuestionInput>) {
        val config = AppLockCrypto.buildConfig(password, questions)
        saveConfig(config)
    }

    suspend fun updatePassword(newPassword: String) {
        val current = currentConfig()
        val updated = AppLockCrypto.withUpdatedPassword(current, newPassword)
        saveConfig(updated)
    }

    suspend fun updateSecurityQuestions(questions: List<SecurityQuestionInput>) {
        val current = currentConfig()
        val updated = AppLockCrypto.withUpdatedQuestions(current, questions)
        saveConfig(updated)
    }

    suspend fun disableLock() {
        context.stowPreferencesDataStore.edit { prefs ->
            prefs.remove(Keys.APP_LOCK_CONFIG)
        }
    }

    private suspend fun saveConfig(config: AppLockConfig) {
        val encoded = json.encodeToString(config)
        context.stowPreferencesDataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_CONFIG] = encoded
        }
    }

    private fun decodeConfig(raw: String?): AppLockConfig {
        if (raw.isNullOrBlank()) return AppLockConfig()
        return runCatching {
            json.decodeFromString(AppLockConfig.serializer(), raw)
        }.getOrDefault(AppLockConfig())
    }
}
