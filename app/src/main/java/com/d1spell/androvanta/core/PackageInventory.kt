package com.d1spell.androvanta.core

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PackageInventory(context: Context) {
    private val appContext = context.applicationContext

    suspend fun scan(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = appContext.packageManager
        val applications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }

        applications.map { info ->
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            val packageName = info.packageName
            InstalledApp(
                label = runCatching { pm.getApplicationLabel(info).toString() }
                    .getOrDefault(packageName),
                packageName = packageName,
                isSystem = isSystem,
                enabled = info.enabled,
                classification = PackageClassification.classify(packageName, isSystem)
            )
        }.sortedWith(compareBy<InstalledApp>({ it.classification.ordinal }, { it.label.lowercase() }))
    }
}
