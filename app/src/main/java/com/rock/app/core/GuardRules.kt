package com.rock.app.core

/** Pure rules for the anti-bypass guard (testable without Android). */
object GuardRules {
    /** System screens that can stop, remove or disable Rock. Only these are inspected. */
    val GUARDED_PACKAGES = setOf(
        "com.android.settings",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.hihonor.systemmanager",
        "com.huawei.systemmanager"
    )

    /** True if [text] is Rock's own label (exact) or contains Rock's package name. */
    fun mentionsRock(text: CharSequence?, appLabel: String, appPackage: String): Boolean {
        val t = text?.toString()?.trim().orEmpty()
        if (t.isEmpty()) return false
        return t.equals(appLabel, ignoreCase = true) || t.contains(appPackage, ignoreCase = true)
    }
}
