package rxhttp.wrapper.utils

import kotlin.test.Test
import kotlin.test.assertEquals

class LogUtilTest {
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

    @Test
    fun truncatesOnlyTheOverflowWhenSegmentationIsDisabled() {
        val exactlyAtLimit = "é".repeat(1536)
        val parts = mutableListOf<String>()

        forEachLogPart(exactlyAtLimit + "汉", false, LogLevel.INFO) { _, part -> parts += part }

        assertEquals(listOf(exactlyAtLimit), parts)
    }
}
