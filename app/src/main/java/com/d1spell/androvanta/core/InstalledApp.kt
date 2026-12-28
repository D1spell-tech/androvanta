package com.d1spell.androvanta.core

import android.graphics.Bitmap

data class PackagePermission(
    val name: String,
    val granted: Boolean,
    val dangerous: Boolean
)

data class UadPackageInfo(
    val listCode: String,
    val removalCode: String,
    val description: String,
    val dependencies: List<String> = emptyList(),
    val neededBy: List<String> = emptyList()
)

data class InstalledApp(
    val label: String,
    val packageName: String,
    val isSystem: Boolean,
    val enabled: Boolean,
    val classification: PackageClass,
    val icon: Bitmap? = null,
    val uad: UadPackageInfo? = null,
    val versionName: String? = null,
    val lastUsedTime: Long? = null,
)
