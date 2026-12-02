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

    private val OEM_PREFIXES = listOf("com.hihonor.", "com.huawei.")
    private val OEM_KEYWORDS = listOf(
        "systemmanager", "packageinstaller", "pkginstaller", "settings", "securitycenter", "appmanager"
    )

    /** True for known system screens, plus HONOR/Huawei system-manager style packages. */
    fun isGuarded(packageName: String): Boolean {
        if (packageName in GUARDED_PACKAGES) return true
        val p = packageName.lowercase()
        return OEM_PREFIXES.any { p.startsWith(it) } && OEM_KEYWORDS.any { p.contains(it) }
    }

    /** True if [text] is Rock's own label (exact) or contains Rock's package name. */
    fun mentionsRock(text: CharSequence?, appLabel: String, appPackage: String): Boolean {
        val t = text?.toString()?.trim().orEmpty()
        if (t.isEmpty()) return false
        return t.equals(appLabel, ignoreCase = true) || t.contains(appPackage, ignoreCase = true)
    }
}
