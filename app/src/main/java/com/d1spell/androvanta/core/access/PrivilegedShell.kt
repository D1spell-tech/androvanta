/*
 * Portions of the command-array shell interface and Package Manager command
 * builders are adapted from cyb3rl00m/prune-debloater (GPL-3.0):
 * https://github.com/cyb3rl00m/prune-debloater
 *
 * AndroVanta modifications Copyright (C) 2026 D1spell-tech.
 * SPDX-License-Identifier: GPL-3.0-only
 * Source history and attribution: THIRD_PARTY_NOTICES.md.
 * Full distribution license: LICENSE.
 */

package com.d1spell.androvanta.core.access

data class ShellResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String
) {
    val output: String
        get() = listOf(stdout.trim(), stderr.trim()).filter(String::isNotEmpty).joinToString("\n")

    val succeeded: Boolean
        get() = exitCode == 0 && !output.contains("Failure", ignoreCase = true) &&
            !output.contains("Exception", ignoreCase = true) &&
            !output.contains("Permission Denial", ignoreCase = true)
}

enum class AccessKind {
    NONE,
    SHIZUKU,
    ROOT
}

interface PrivilegedShell {
    val kind: AccessKind
    /** UID 2000 is the Android shell user; UID 0 is root. */
    val uid: Int
    suspend fun run(argv: List<String>, timeoutMs: Long = 60_000): ShellResult
}

object ShellCommands {
    fun quote(value: String): String {
        if (value.isNotEmpty() && value.all { it.isLetterOrDigit() || it in "._-+/=:@%," }) {
            return value
        }
        return "'" + value.replace("'", "'\\''") + "'"
    }

    fun toShell(argv: List<String>): String = argv.joinToString(" ", transform = ::quote)

    private val packagePattern = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)*$")

    fun isValidPackageName(value: String): Boolean =
        value.length in 1..255 && packagePattern.matches(value)

    fun disablePackage(packageName: String, userId: Int): List<String> {
        require(isValidPackageName(packageName))
        require(userId in 0..9999)
        return listOf("pm", "disable-user", "--user", userId.toString(), packageName)
    }

    fun enablePackage(packageName: String, userId: Int): List<String> {
        require(isValidPackageName(packageName))
        require(userId in 0..9999)
        return listOf("pm", "enable", "--user", userId.toString(), packageName)
    }

    fun uninstallForUser(packageName: String, userId: Int): List<String> {
        require(isValidPackageName(packageName))
        require(userId in 0..9999)
        return listOf("pm", "uninstall", "-k", "--user", userId.toString(), packageName)
    }

    fun installExisting(packageName: String, userId: Int): List<String> {
        require(isValidPackageName(packageName))
        require(userId in 0..9999)
        return listOf("pm", "install-existing", "--user", userId.toString(), packageName)
    }

    fun grantPermission(packageName: String, permission: String, userId: Int): List<String> {
        require(isValidPackageName(packageName))
        require(permission.matches(Regex("^[A-Za-z][A-Za-z0-9_.]*$")))
        require(userId in 0..9999)
        return listOf("pm", "grant", "--user", userId.toString(), packageName, permission)
    }

    fun revokePermission(packageName: String, permission: String, userId: Int): List<String> {
        require(isValidPackageName(packageName))
        require(permission.matches(Regex("^[A-Za-z][A-Za-z0-9_.]*$")))
        require(userId in 0..9999)
        return listOf("pm", "revoke", "--user", userId.toString(), packageName, permission)
    }
}
