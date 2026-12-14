package com.rpbritton.touchlock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutTargetsTest {

    private val pkg = "com.rpbritton.touchlock"
    private val cls = "com.rpbritton.touchlock.TouchLockService"

    @Test
    fun emptyValuesDoNotMatch() {
        assertFalse(ShortcutTargets.componentListContains(null, pkg, cls))
        assertFalse(ShortcutTargets.componentListContains("", pkg, cls))
        assertFalse(ShortcutTargets.componentListContains(":", pkg, cls))
    }

    @Test
    fun fullComponentMatches() {
        assertTrue(ShortcutTargets.componentListContains("$pkg/$cls", pkg, cls))
    }

    @Test
    fun shortComponentMatches() {
        assertTrue(ShortcutTargets.componentListContains("$pkg/.TouchLockService", pkg, cls))
    }

    @Test
    fun substringAndOtherPackagesDoNotMatch() {
        assertFalse(ShortcutTargets.componentListContains("$pkg/${cls}2", pkg, cls))
        assertFalse(ShortcutTargets.componentListContains("com.other/$cls", pkg, cls))
        assertFalse(ShortcutTargets.componentListContains("$pkg/.OtherService", pkg, cls))
    }

    @Test
    fun malformedEntriesAreIgnored() {
        assertFalse(ShortcutTargets.componentListContains(pkg, pkg, cls))
        assertFalse(ShortcutTargets.componentListContains("$pkg/", pkg, cls))
        assertFalse(ShortcutTargets.componentListContains("/$cls", pkg, cls))
    }

    @Test
    fun componentCanBeAnywhereInTheList() {
        val targets = "com.other/com.other.Service:$pkg/.TouchLockService:$pkg/$cls"
        assertTrue(ShortcutTargets.componentListContains(targets, pkg, cls))
    }
}
