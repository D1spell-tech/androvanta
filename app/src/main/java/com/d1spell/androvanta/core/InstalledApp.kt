package com.d1spell.androvanta.core

data class InstalledApp(
    val label: String,
    val packageName: String,
    val isSystem: Boolean,
    val enabled: Boolean,
    val classification: PackageClass
)
