package com.mindtrace.app.ocr

/**
 * 隐私过滤器 - 自动清洗敏感信息
 * 将手机号 (11位) 和身份证号 (18位) 替换为 [隐私数据]
 */
object PrivacyFilter {

    // 匹配 11 位连续数字 (手机号)
    private val PHONE_REGEX = Regex("\\b1[3-9]\\d{9}\\b")

    // 匹配 18 位身份证号 (17位数字 + 1位数字或X)
    private val ID_CARD_REGEX = Regex("\\b\\d{17}[\\dXx]\\b")

    private const val REPLACEMENT = "[隐私数据]"

    /**
     * 对文本进行隐私清洗
     * @param text 原始 OCR 文本
     * @return 清洗后的文本
     */
    fun filter(text: String): String {
        var result = text
        result = ID_CARD_REGEX.replace(result, REPLACEMENT)
        result = PHONE_REGEX.replace(result, REPLACEMENT)
        return result
    }
}
