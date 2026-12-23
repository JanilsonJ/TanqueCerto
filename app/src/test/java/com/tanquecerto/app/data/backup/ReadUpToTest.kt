package com.tanquecerto.app.data.backup

import java.io.InputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadUpToTest {
    @Test
    fun readsUpToTheLimitAndNoFurther() {
        val content = ByteArray(20_000) { it.toByte() }

        assertArrayEquals(content, content.inputStream().readUpTo(content.size))
        assertNull(content.inputStream().readUpTo(content.size - 1))
        assertArrayEquals(ByteArray(0), ByteArray(0).inputStream().readUpTo(0))
    }

    @Test
    fun matchesOnlyTheSameContentFromStartToEnd() {
        val content = ByteArray(20_000) { it.toByte() }

        assertTrue(content.inputStream().matches(content))
        assertTrue(ByteArray(0).inputStream().matches(ByteArray(0)))
        assertFalse(content.copyOf(19_999).inputStream().matches(content))
        assertFalse(content.copyOf(20_001).inputStream().matches(content))
        assertFalse(content.copyOf().also { it[19_999] = 0 }.inputStream().matches(content))
    }

    /** Um app hostil pode mandar dados para sempre. */
    @Test
    fun endlessContentStopsRightAfterTheLimit() {
        var served = 0L
        val endless = object : InputStream() {
            override fun read(): Int = 0

            override fun read(target: ByteArray, offset: Int, length: Int): Int = length.also { served += it }
        }

        assertNull(endless.readUpTo(100_000))
        assertTrue(served <= 100_000 + DEFAULT_BUFFER_SIZE)
    }
}
