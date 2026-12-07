package app.zanfang.stow.domain

import app.zanfang.stow.data.ItemKind
import java.net.URI

data class ExtractionResult(
    val kind: ItemKind,
    val primaryValue: String?,
    val secondaryHint: String? = null
)

/**
 * 高置信度本地识别引擎（Round 3 加固版）：
 * - 强标签与品牌提示拆开，支持成对括号 「」/【】/[]；
 * - 先完整捕获连续码串再校验格式与长度，杜绝 11 位手机号/超长串被截断误提；
 * - 对识别副本做全角/冒号/连字符规范化，rawText 原文不动；
 * - URL 直接从原文提取，不改写全角字符或 Unicode 连字符；
 * - 各类独立取候选，双取件码、双车位、取件码+车位冲突统一降级为 NOTE。
 */
object SmartExtractor {

    private val fullWidthDashRegex = Regex("[\\u2010\\u2011\\u2012\\u2013\\u2014\\u2015\\u2212\\uFE63\\uFF0D]")
    private val loginOtpContextRegex = Regex("(验证码|校验码|动态码|安全码|登录码|短信码)")

    // 强标签：支持可选成对括号 「」 / 【】 / []，并先捕获完整连续字母数字/连字符 token 再校验长度
    private val strongPickupTagBracketedRegex = Regex(
        "(?:取件码|提货码|取货码|取件密码|开箱码|凭码|凭取件码)\\s*(?:为|是|:)?\\s*(?:「([A-Za-z0-9-]+)」|【([A-Za-z0-9-]+)】|\\[([A-Za-z0-9-]+)\\]|([A-Za-z0-9-]+))"
    )

    // 合法取件码格式：分段码（如 12-3-4567、A1-2-009）或 4~10 位连续数字/字母数字混合码
    private val validSegmentedCodeRegex = Regex("^[A-Za-z]?\\d{1,2}-\\d{1,2}-\\d{3,5}$")
    private val validCompactCodeRegex = Regex("^[A-Za-z0-9]{4,10}$")

    // 无强标签时，仅允许高辨识度三段式码且搭配取件语境（先抓完整 token 防截断）
    private val looseTokenRegex = Regex("(?<![0-9A-Za-z-])([A-Za-z0-9]+-[A-Za-z0-9-]+)(?![0-9A-Za-z-])")
    private val pickupContextHintRegex = Regex("(取件|提货|取货|驿站|菜鸟|丰巢|快递柜|兔喜|妈妈驿站|凭码|包裹|快递)")
    private val dateLikeRegex = Regex("^(19|20)\\d{2}-(0?[1-9]|1[0-2])-(0?[1-9]|[12]\\d|3[01])$")
    private val phoneLikeRegex = Regex("^1[3-9]\\d{9}$")

    private val pickupBrandHintRegex = Regex("(菜鸟驿站|丰巢快递柜|丰巢|兔喜生活|兔喜|妈妈驿站|近邻宝|中邮速递易|驿站|快递柜)")

    // 车位提取：必须同时具备楼层/分区/明确车位上下文，裸 B2 不命中
    private val parkingFloorZoneDashRegex = Regex(
        "(?<![0-9A-Za-z])((?:B[1-5]|负[一二三四五1-5]层)\\s*[A-Za-z0-9]{0,2}区\\s*-\\s*[A-Za-z]?\\d{2,4}[A-Za-z]?)(?![0-9A-Za-z])",
        RegexOption.IGNORE_CASE
    )
    private val parkingFloorComboRegex = Regex(
        "(?<![0-9A-Za-z])((?:B[1-5]|负[一二三四五1-5]层|地下[一二三四五1-5]层|G[1-4]|L[1-4])(?:\\s*[A-Za-z东南西北甲乙丙丁]{1,2}区)?(?:\\s*[-\\s]\\s*|\\s+)(?:[A-Za-z]{1,2}[- ]?)?\\d{2,4}[A-Za-z]?)(?![0-9A-Za-z])",
        RegexOption.IGNORE_CASE
    )
    private val parkingExplicitLabelRegex = Regex(
        "(?:车位号?|停在|停车位|泊位)\\s*(?:为|是|:)?\\s*((?:(?:B[1-5]|负[一二三四五1-5]层)\\s*[- ]?\\s*)?(?:[A-Za-z]{1,2}区?\\s*[- ]?\\s*)?\\d{2,4}[A-Za-z]?)",
        RegexOption.IGNORE_CASE
    )

    // URL 直接从原文提取（不经全角/连字符改写）
    private val urlCandidateRegex = Regex("https?://[^\\s\\u3000<>\"'`]+", RegexOption.IGNORE_CASE)
    private val trailingPunctuation = setOf('。', '，', '、', '；', '：', '！', '？', '》', '】', '」', '』', '’', '”', '.', ',', ';', ':', '!', '?', '>', ']')

    fun extract(rawText: String, hasImage: Boolean = false): ExtractionResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return fallbackResult(hasImage)
        }

        val normalized = normalizeForParsing(trimmed)

        val pickupCandidates = extractPickupCandidates(normalized)
        val parkingCandidates = extractParkingCandidates(normalized)
        val linkCandidates = extractLinkCandidates(trimmed)

        val hasUniquePickup = pickupCandidates.size == 1
        val hasUniqueParking = parkingCandidates.size == 1
        val hasMultiplePickup = pickupCandidates.size > 1
        val hasMultipleParking = parkingCandidates.size > 1

        if (hasMultiplePickup || hasMultipleParking) {
            return fallbackResult(hasImage)
        }
        if (hasUniquePickup && hasUniqueParking) {
            return fallbackResult(hasImage)
        }
        if (hasUniquePickup) {
            val code = pickupCandidates.first()
            val brandHint = pickupBrandHintRegex.find(normalized)?.value
            return ExtractionResult(
                kind = ItemKind.PICKUP_CODE,
                primaryValue = code,
                secondaryHint = brandHint
            )
        }
        if (hasUniqueParking) {
            return ExtractionResult(
                kind = ItemKind.PARKING,
                primaryValue = parkingCandidates.first(),
                secondaryHint = "停车位置"
            )
        }
        if (linkCandidates.size == 1) {
            val (url, host) = linkCandidates.first()
            return ExtractionResult(
                kind = ItemKind.LINK,
                primaryValue = url,
                secondaryHint = host
            )
        }

        return fallbackResult(hasImage)
    }

    private fun fallbackResult(hasImage: Boolean): ExtractionResult =
        if (hasImage) {
            ExtractionResult(kind = ItemKind.IMAGE, primaryValue = null)
        } else {
            ExtractionResult(kind = ItemKind.NOTE, primaryValue = null)
        }

    internal fun normalizeForParsing(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val mapped = when {
                ch == '\u3000' -> ' '
                ch == '：' -> ':'
                ch in '０'..'９' -> ('0'.code + (ch.code - '０'.code)).toChar()
                ch in 'Ａ'..'Ｚ' -> ('A'.code + (ch.code - 'Ａ'.code)).toChar()
                ch in 'ａ'..'ｚ' -> ('a'.code + (ch.code - 'ａ'.code)).toChar()
                else -> ch
            }
            sb.append(mapped)
        }
        return fullWidthDashRegex.replace(sb.toString(), "-")
    }

    private fun extractPickupCandidates(normalized: String): List<String> {
        val strongMatches = strongPickupTagBracketedRegex.findAll(normalized).toList()
        if (strongMatches.isEmpty() && loginOtpContextRegex.containsMatchIn(normalized)) {
            return emptyList()
        }

        val results = linkedSetOf<String>()

        for (match in strongMatches) {
            val token = (1..4).firstNotNullOfOrNull { idx ->
                match.groupValues[idx].takeIf { it.isNotEmpty() }
            }?.trim() ?: continue
            if (isValidPickupCode(token, fromStrongTag = true)) {
                results.add(token)
            }
        }

        if (results.isEmpty() && strongMatches.isEmpty() && pickupContextHintRegex.containsMatchIn(normalized)) {
            for (match in looseTokenRegex.findAll(normalized)) {
                val token = match.groupValues[1].trim()
                if (isValidPickupCode(token, fromStrongTag = false)) {
                    results.add(token)
                }
            }
        }

        return results.toList()
    }

    private fun isValidPickupCode(code: String, fromStrongTag: Boolean): Boolean {
        if (code.isBlank()) return false
        if (phoneLikeRegex.matches(code)) return false
        if (dateLikeRegex.matches(code)) return false
        if (code.none { it.isDigit() }) return false
        return if (fromStrongTag) {
            validSegmentedCodeRegex.matches(code) || validCompactCodeRegex.matches(code)
        } else {
            validSegmentedCodeRegex.matches(code)
        }
    }

    private fun extractParkingCandidates(normalized: String): List<String> {
        val results = linkedSetOf<String>()

        for (match in parkingFloorZoneDashRegex.findAll(normalized)) {
            val cleaned = cleanParkingValue(match.groupValues[1])
            if (isValidParkingValue(cleaned)) results.add(cleaned)
        }
        for (match in parkingFloorComboRegex.findAll(normalized)) {
            val cleaned = cleanParkingValue(match.groupValues[1])
            if (isValidParkingValue(cleaned)) results.add(cleaned)
        }
        if (results.isEmpty()) {
            for (match in parkingExplicitLabelRegex.findAll(normalized)) {
                val cleaned = cleanParkingValue(match.groupValues[1])
                if (isValidParkingValue(cleaned)) results.add(cleaned)
            }
        }

        val list = results.toList()
        return list.filter { item ->
            list.none { other -> other != item && other.contains(item, ignoreCase = true) }
        }
    }

    private fun cleanParkingValue(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").replace(Regex("\\s*-\\s*"), "-")

    private fun isValidParkingValue(value: String): Boolean {
        if (value.length < 3) return false
        if (dateLikeRegex.matches(value)) return false
        if (phoneLikeRegex.matches(value)) return false
        if (value.count { it.isDigit() } < 2) return false
        if (Regex("^B[1-5]$", RegexOption.IGNORE_CASE).matches(value)) return false
        return true
    }

    private fun extractLinkCandidates(rawText: String): List<Pair<String, String>> {
        val found = linkedMapOf<String, String>()
        for (match in urlCandidateRegex.findAll(rawText)) {
            val cleaned = trimUrlTrailingPunctuation(match.value)
            val parsed = parseValidHttpUri(cleaned) ?: continue
            found[parsed.first] = parsed.second
        }
        return found.entries.map { it.key to it.value }
    }

    private fun trimUrlTrailingPunctuation(rawUrl: String): String {
        var s = rawUrl
        while (s.isNotEmpty()) {
            val last = s.last()
            if (last in trailingPunctuation) {
                s = s.dropLast(1)
            } else if (last == ')' && s.count { it == ')' } > s.count { it == '(' }) {
                s = s.dropLast(1)
            } else {
                break
            }
        }
        return s
    }

    private fun parseValidHttpUri(url: String): Pair<String, String>? {
        return try {
            val uri = URI(url)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host
            if ((scheme == "http" || scheme == "https") && !host.isNullOrBlank() && host.contains('.')) {
                url to host.lowercase()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
