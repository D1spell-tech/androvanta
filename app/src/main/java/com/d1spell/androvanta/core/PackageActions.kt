package com.d1spell.androvanta.core

import com.d1spell.androvanta.core.access.PrivilegedShell
import com.d1spell.androvanta.core.access.ShellCommands
import com.d1spell.androvanta.core.access.ShellResult

/**
 * Package mutations are limited to explicit, validated Package Manager argv.
 * Protected platform packages are blocked again in the executor, not only in UI.
 */
object PackageActions {
    suspend fun setEnabled(
        shell: PrivilegedShell,
        packageName: String,
        enabled: Boolean,
        userId: Int = 0
    ): ShellResult {
        require(ShellCommands.isValidPackageName(packageName))
        require(packageName !in protectedPackages) { "Protected system package cannot be changed." }
        val command = if (enabled) {
            ShellCommands.enablePackage(packageName, userId)
        } else {
            ShellCommands.disablePackage(packageName, userId)
        }
        val result = shell.run(command)
        if (!result.succeeded) return result
        val expected = if (enabled) "enabled" else "disabled"
        val output = result.output.lowercase()
        return if (output.contains(expected) || output.contains("success")) result
        else result.copy(exitCode = -4, stderr = "Package Manager did not confirm the requested state. ${result.output}")
    }

    suspend fun uninstallForUser(
        shell: PrivilegedShell,
        packageName: String,
        userId: Int = 0
    ): ShellResult {
        require(ShellCommands.isValidPackageName(packageName))
        require(packageName !in protectedPackages) { "Protected system package cannot be uninstalled." }
        return shell.run(ShellCommands.uninstallForUser(packageName, userId)).let { result ->
            if (result.succeeded && result.output.contains("Success", ignoreCase = true)) result
            else if (result.succeeded) result.copy(exitCode = -4, stderr = "Package Manager did not confirm the uninstall.")
            else result
        }
    }

    suspend fun restoreForUser(
        shell: PrivilegedShell,
        packageName: String,
        userId: Int = 0
    ): ShellResult {
        require(ShellCommands.isValidPackageName(packageName))
        require(packageName !in protectedPackages) { "Protected system package cannot be changed." }
        return shell.run(ShellCommands.installExisting(packageName, userId))
    }

    suspend fun setPermission(
        shell: PrivilegedShell,
        packageName: String,
        permission: PackagePermission,
        grant: Boolean,
        userId: Int = 0
    ): ShellResult {
        require(ShellCommands.isValidPackageName(packageName))
        require(permission.name.isNotBlank())
        require(permission.dangerous) { "Only runtime-dangerous permissions can be changed here." }
        val command = if (grant) {
            ShellCommands.grantPermission(packageName, permission.name, userId)
        } else {
            ShellCommands.revokePermission(packageName, permission.name, userId)
        }
        return shell.run(command)
    }

    private val protectedPackages = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.shell",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.providers.telephony",
        "com.android.server.telecom",
        "com.google.android.gms",
        "com.google.android.gsf"
    )
}
