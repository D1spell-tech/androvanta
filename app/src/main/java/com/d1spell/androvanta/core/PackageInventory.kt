package com.d1spell.androvanta.core

import android.content.Context
import android.app.usage.UsageStatsManager
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PackageInventory(context: Context) {
    private val appContext = context.applicationContext
    private val uadDatabase = UadPackageDatabase(appContext)

    @Suppress("DEPRECATION")
    suspend fun permissionsFor(packageName: String): List<PackagePermission> = withContext(Dispatchers.IO) {
        readPermissions(appContext.packageManager, packageName)
    }

    @Suppress("DEPRECATION")
    suspend fun scan(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = appContext.packageManager
        val now = System.currentTimeMillis()
        val usageByPackage = runCatching {
            (appContext.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager)
                .queryUsageStats(UsageStatsManager.INTERVAL_BEST, now - 365L * 24 * 60 * 60 * 1000, now)
                .groupBy { it.packageName }
                .mapValues { (_, entries) -> entries.maxOfOrNull { it.lastTimeUsed } ?: 0L }
        }.getOrDefault(emptyMap())
        val applications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        } else {
            pm.getInstalledApplications(0)
        }

        applications.map { info ->
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            val packageName = info.packageName
            InstalledApp(
                label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(packageName),
                packageName = packageName,
                isSystem = isSystem,
                enabled = info.enabled,
                classification = PackageClassification.classify(packageName, isSystem),
                icon = runCatching { iconBitmap(pm.getApplicationIcon(info)) }.getOrNull(),
                uad = uadDatabase.find(packageName),
                versionName = runCatching { pm.getPackageInfo(packageName, 0).versionName }.getOrNull(),
                lastUsedTime = usageByPackage[packageName]?.takeIf { it > 0L },
                versionName = runCatching { pm.getPackageInfo(packageName, 0).versionName }.getOrNull(),
            )
        }.sortedWith(compareBy<InstalledApp>({ it.classification.ordinal }, { it.label.lowercase() }))
    }

    @Suppress("DEPRECATION")
    private fun readPermissions(pm: PackageManager, packageName: String): List<PackagePermission> {
        val info: PackageInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
            }
        }.getOrNull() ?: return emptyList()

        val requested = info.requestedPermissions ?: return emptyList()
        val flags = info.requestedPermissionsFlags ?: IntArray(requested.size)
        return requested.mapIndexed { index, permission ->
            val granted = index < flags.size &&
                (flags[index] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
            val dangerous = runCatching {
                val permissionInfo = pm.getPermissionInfo(permission, 0)
                (permissionInfo.protectionLevel and PermissionInfo.PROTECTION_MASK_BASE) ==
                    PermissionInfo.PROTECTION_DANGEROUS
            }.getOrDefault(false)
            PackagePermission(permission, granted, dangerous)
        }.sortedWith(compareByDescending<PackagePermission> { it.granted }.thenBy { it.name })
    }

    private fun iconBitmap(drawable: Drawable): Bitmap {
        val width = 96
        val height = 96
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val oldBounds = drawable.bounds
        drawable.setBounds(0, 0, width, height)
        drawable.draw(canvas)
        drawable.bounds = oldBounds
        return bitmap
    }
}
