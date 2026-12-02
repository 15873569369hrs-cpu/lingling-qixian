package com.kingzcheung.xime.aime

import com.kingzcheung.xime.aime.service.FieldSnapshot
import com.kingzcheung.xime.aime.service.ReplaceGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import com.kingzcheung.xime.aime.service.UndoReplace
import org.junit.Test

/** Review Focus 4 与 1：超长文本截断、结果回填前内容被改动。 */
class FieldSnapshotTest {
    @Test fun wholeNullUsesBeforeCursor() {
        val s = FieldSnapshot.take(null) { "今天好累" }!!
        assertEquals("今天好累", s.text); assertEquals(0 until 4, s.range); assertFalse(s.truncated)
    }

    @Test fun wholeUsed() {
        val s = FieldSnapshot.take("前缀今天好累" to (0 until 6)) { "不该用" }!!
        assertEquals("前缀今天好累", s.text); assertEquals(0 until 6, s.range)
    }

    @Test fun longTextTruncatedTo500CodePoints() {
        val long = "啊".repeat(600)
        val s = FieldSnapshot.take(long to (0 until 600)) { null }!!
        assertEquals(500, s.text.codePointCount(0, s.text.length)); assertTrue(s.truncated); assertEquals(0 until 500, s.range)
    }

    @Test fun emojiCountsAsOneCodePoint() {
        val t = "😀".repeat(600)
        val s = FieldSnapshot.take(t to (0 until t.length)) { null }!!
        assertEquals(500, s.text.codePointCount(0, s.text.length)); assertEquals(0 until 1000, s.range)
    }

    @Test fun blankIsNull() {
        assertNull(FieldSnapshot.take("   " to (0 until 3)) { null })
        assertNull(FieldSnapshot.take(null) { null })
    }

    @Test fun replaceGuard() {
        val s = FieldSnapshot.take("今天好累" to (0 until 4)) { null }!!
        assertTrue(ReplaceGuard.canReplace(s, "今天好累" to (0 until 4)))
        assertFalse(ReplaceGuard.canReplace(s, "今天好累啊" to (0 until 5)))
        assertFalse(ReplaceGuard.canReplace(s, null))
    }

    @Test fun replaceGuardTruncatedComparesPrefix() {
        val long = "啊".repeat(600)
        val s = FieldSnapshot.take(long to (0 until 600)) { null }!!
        assertTrue(ReplaceGuard.canReplace(s, long to (0 until 600)))
        assertFalse(ReplaceGuard.canReplace(s, "哦" + long.drop(1) to (0 until 600)))
    }

    @Test fun undoOnlyWhenWrittenTextStillThere() {
        val written = "需要指出的是，我不去了"
        val u = UndoReplace(original = "我不去了", start = 2, written = written)
        assertEquals(2 until 2 + written.length, u.writtenRange)
        assertTrue(u.canUndo(("前缀" + written + "后") to (0 until 2 + written.length + 1)))
        assertFalse(u.canUndo(("前缀被改过了后") to (0 until 7)))
        assertFalse(u.canUndo(null))
    }
}
