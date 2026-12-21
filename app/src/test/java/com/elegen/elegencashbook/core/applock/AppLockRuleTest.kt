package com.elegen.elegencashbook.core.applock

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppLockRuleTest {

    private val backgroundedAt = 1_000_000L

    @Test
    fun `cold start always locks when enabled`() {
        assertTrue(AppLockRule.shouldLock(enabled = true, backgroundedAt = null, now = backgroundedAt))
    }

    @Test
    fun `never locks when disabled`() {
        assertFalse(AppLockRule.shouldLock(enabled = false, backgroundedAt = null, now = backgroundedAt))
        assertFalse(AppLockRule.shouldLock(enabled = false, backgroundedAt = backgroundedAt, now = backgroundedAt + 10 * 60_000))
    }

    @Test
    fun `short trip to the background does not lock`() {
        assertFalse(AppLockRule.shouldLock(enabled = true, backgroundedAt = backgroundedAt, now = backgroundedAt + 5_000))
    }

    @Test
    fun `exactly 60 s in the background does not lock`() {
        assertFalse(AppLockRule.shouldLock(enabled = true, backgroundedAt = backgroundedAt, now = backgroundedAt + 60_000))
    }

    @Test
    fun `more than 60 s in the background locks`() {
        assertTrue(AppLockRule.shouldLock(enabled = true, backgroundedAt = backgroundedAt, now = backgroundedAt + 60_001))
    }
}
