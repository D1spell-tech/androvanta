package com.d1spell.androvanta.core

/**
 * Conservative labels for inventory display only.
 *
 * A system package is not automatically safe to remove. Unknown packages are never
 * promoted to a safe category based on their name alone.
 */
enum class PackageClass(val label: String) {
    PROTECTED("Protected"),
    SYSTEM("System"),
    USER("User")
}

object PackageClassification {
    private val protectedPackages = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.shell",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.providers.telephony",
        "com.android.server.telecom",
        "com.android.documentsui",
        "com.google.android.documentsui",
        "com.android.externalstorage",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.android.vending",
        "com.miui.securitycenter",
        "com.miui.home",
        "com.xiaomi.finddevice"
    )

    fun isProtected(packageName: String): Boolean = packageName in protectedPackages

    fun classify(packageName: String, isSystem: Boolean): PackageClass = when {
        isProtected(packageName) -> PackageClass.PROTECTED
        isSystem -> PackageClass.SYSTEM
        else -> PackageClass.USER
    }
}
