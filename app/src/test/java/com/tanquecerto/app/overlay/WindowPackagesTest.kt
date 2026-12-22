package com.tanquecerto.app.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowPackagesTest {
    private val packages = WindowPackages()

    @Test
    fun learnsOnceAndSaysWhetherItWasNew() {
        assertTrue(packages.learn(7, "com.posto", authoritative = false))
        assertFalse(packages.learn(7, "com.posto", authoritative = false))
        assertEquals("com.posto", packages[7])
    }

    @Test
    fun contentFromAnotherAppDoesNotTakeOverAKnownWindow() {
        packages.learn(7, "com.posto", authoritative = true)
        assertFalse(packages.learn(7, "com.anuncio", authoritative = false))
        assertEquals("com.posto", packages[7])
        assertTrue(packages.learn(7, "com.outro", authoritative = true))
        assertEquals("com.outro", packages[7])
    }

    @Test
    fun eventsWithoutWindowOrPackageTeachNothing() {
        assertFalse(packages.learn(-1, "com.posto", authoritative = true))
        assertFalse(packages.learn(3, null, authoritative = true))
        assertNull(packages[3])
    }

    @Test
    fun forgetsOnlyTheLongUnusedWindows() {
        packages.learn(0, "com.posto", authoritative = true)
        for (id in 1..63) packages.learn(id, "com.outro", authoritative = true)
        packages[0]
        packages.learn(64, "com.outro", authoritative = true)
        assertEquals("com.posto", packages[0])
        assertNull(packages[1])
    }
}
