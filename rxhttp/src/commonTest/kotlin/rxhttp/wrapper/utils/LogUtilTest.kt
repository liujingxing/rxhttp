package rxhttp.wrapper.utils

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class LogUtilTest {
    // 验证跨段多字节字符保持完整。
    @Test
    fun splitsAtUtf8CharacterBoundaries() {
        val first = "汉".repeat(1023)
        val second = "🧪é漢"
        val parts = mutableListOf<Pair<LogLevel, String>>()

        forEachLogPart(first + second, true, LogLevel.DEBUG) { level, part -> parts += level to part }

        assertEquals(
            listOf(
                LogLevel.DEBUG to first,
                LogLevel.VERBOSE to "<---------------------------------- Segment 1 ---------------------------------->",
                LogLevel.DEBUG to second,
            ),
            parts,
        )
    }

    // 验证禁用分段时保留首段有效内容。
    @Test
    fun truncatesOnlyTheOverflowWhenSegmentationIsDisabled() {
        val exactlyAtLimit = "é".repeat(1536)
        val parts = mutableListOf<String>()

        forEachLogPart(exactlyAtLimit + "汉", false, LogLevel.INFO) { _, part -> parts += part }

        assertEquals(listOf(exactlyAtLimit), parts)
    }
}
