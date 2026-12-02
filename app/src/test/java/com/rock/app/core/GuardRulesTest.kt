package com.rock.app.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardRulesTest {
    private val label = "Rock"
    private val pkg = "com.rock.app"

    @Test fun exactLabelMatchesIgnoringCaseAndSpaces() {
        assertTrue(GuardRules.mentionsRock("Rock", label, pkg))
        assertTrue(GuardRules.mentionsRock("  rock ", label, pkg))
    }

    @Test fun packageNameMatches() {
        assertTrue(GuardRules.mentionsRock("Package: com.rock.app", label, pkg))
    }

    @Test fun unrelatedTextDoesNotMatch() {
        assertFalse(GuardRules.mentionsRock("Rock music", label, pkg))
        assertFalse(GuardRules.mentionsRock("Wi-Fi", label, pkg))
        assertFalse(GuardRules.mentionsRock(null, label, pkg))
        assertFalse(GuardRules.mentionsRock("", label, pkg))
    }

    @Test fun settingsIsGuarded() {
        assertTrue("com.android.settings" in GuardRules.GUARDED_PACKAGES)
        assertFalse("com.whatsapp" in GuardRules.GUARDED_PACKAGES)
    }

    @Test fun oemSystemManagerIsGuarded() {
        assertTrue(GuardRules.isGuarded("com.hihonor.systemmanager"))
        assertTrue(GuardRules.isGuarded("com.hihonor.android.packageinstaller"))
        assertTrue(GuardRules.isGuarded("com.android.settings"))
    }

    @Test fun ordinaryAppsAreNotGuarded() {
        assertFalse(GuardRules.isGuarded("com.whatsapp"))
        assertFalse(GuardRules.isGuarded("com.hihonor.camera"))
    }
}
