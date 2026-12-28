package com.d1spell.androvanta

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import android.hardware.display.DisplayManager
import android.view.Display
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import com.d1spell.androvanta.core.AccessTuningEngine
import com.d1spell.androvanta.core.DebloatDeviceProfile
import com.d1spell.androvanta.core.DebloatRestoreStore
import com.d1spell.androvanta.core.GeminiDeviceSnapshot
import com.d1spell.androvanta.core.GeminiOptimizationAdvisor
import com.d1spell.androvanta.core.GeminiOptimizationAnalysis
import com.d1spell.androvanta.core.GeminiOptimizationRecommendation
import com.d1spell.androvanta.core.SecureApiKeyStore
import com.d1spell.androvanta.core.MaintenanceAction
import com.d1spell.androvanta.core.TuningToggle
import com.d1spell.androvanta.core.PackageActions
import com.d1spell.androvanta.core.PackagePermission
import com.d1spell.androvanta.core.access.AccessManager
import com.d1spell.androvanta.core.access.AccessKind
import com.d1spell.androvanta.core.access.AccessState
import com.d1spell.androvanta.core.access.PrivilegedShell
import com.d1spell.androvanta.core.access.ShellResult
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ArrowForwardIos
import com.d1spell.androvanta.core.RootProbeResult
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import com.d1spell.androvanta.core.DeviceIdentity
import com.d1spell.androvanta.core.GithubAppUpdateStatus
import com.d1spell.androvanta.core.GithubAppUpdater
import com.d1spell.androvanta.core.InstalledApp
import com.d1spell.androvanta.core.PackageClass
import com.d1spell.androvanta.core.PackageInventory
import com.d1spell.androvanta.core.TuningOperationResult
import com.d1spell.androvanta.core.TuningProfile
import com.d1spell.androvanta.core.TuningResultCode
import com.d1spell.androvanta.ui.AccentPalette
import com.d1spell.androvanta.ui.AndroVantaTheme
import com.d1spell.androvanta.ui.AppLanguage
import com.d1spell.androvanta.ui.AppPreferences
import com.d1spell.androvanta.ui.DebloatScreen
import com.d1spell.androvanta.ui.SmartOptimizationScreen
import com.d1spell.androvanta.ui.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class Destination {
    OVERVIEW,
    PACKAGES,
    DEBLOAT,
    TUNING,
    SETTINGS
}

private enum class PackageFilter {
    ALL, USER, SYSTEM, PROTECTED
}

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val language = AppPreferences.language(newBase)
        val locale = language.localeTag?.let { Locale.forLanguageTag(it) }
            ?: newBase.resources.configuration.locales[0]
        Locale.setDefault(locale)

        val localizedBase = if (language.localeTag == null) {
            newBase
        } else {
            val configuration = Configuration(newBase.resources.configuration).apply {
                setLocale(locale)
                setLocales(LocaleList(locale))
                setLayoutDirection(locale)
            }
            newBase.createConfigurationContext(configuration)
        }
        super.attachBaseContext(localizedBase)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var themeMode by remember { mutableStateOf(AppPreferences.themeMode(this@MainActivity)) }
            var accentPalette by remember { mutableStateOf(AppPreferences.accentPalette(this@MainActivity)) }
            var customPalette by remember { mutableStateOf(AppPreferences.customPalette(this@MainActivity)) }

            AndroVantaTheme(
                themeMode = themeMode,
                accentPalette = accentPalette,
                customPalette = customPalette
            ) {
                AndroVantaApp(
                    themeMode = themeMode,
                    accentPalette = accentPalette,
                    customPalette = customPalette,
                    onCustomPaletteChanged = { selected ->
                        if (AppPreferences.setCustomPalette(this@MainActivity, selected)) {
                            customPalette = selected
                            accentPalette = AccentPalette.CUSTOM
                        }
                    },
                    onThemeModeChanged = { selected ->
                        themeMode = selected
                        AppPreferences.setThemeMode(this@MainActivity, selected)
                    },
                    onAccentPaletteChanged = { selected ->
                        accentPalette = selected
                        AppPreferences.setAccentPalette(this@MainActivity, selected)
                    },
                    onLanguageChanged = { selected ->
                        AppPreferences.setLanguage(this@MainActivity, selected)
                        recreate()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AndroVantaApp(
    themeMode: ThemeMode,
    accentPalette: AccentPalette,
    customPalette: com.d1spell.androvanta.ui.CustomPaletteHex,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onAccentPaletteChanged: (AccentPalette) -> Unit,
    onCustomPaletteChanged: (com.d1spell.androvanta.ui.CustomPaletteHex) -> Unit,
    onLanguageChanged: (AppLanguage) -> Unit
) {
    val context = LocalContext.current
    val debloatApplyResultFormat = stringResource(R.string.debloat_apply_result)
    val debloatRestoreResultFormat = stringResource(R.string.debloat_restore_result)
    val debloatUnsupportedDeviceText = stringResource(
        R.string.debloat_unsupported_device,
        DebloatDeviceProfile.DISPLAY_NAME
    )
    val debloatAccessRequiredText = stringResource(R.string.debloat_access_required)
    val smartOptKeySaveFailedText = stringResource(R.string.smart_opt_key_save_failed)
    val smartOptAddKeyFirstText = stringResource(R.string.smart_opt_add_key_first)
    val smartOptSettingsReadFailedText = stringResource(R.string.smart_opt_settings_read_failed)
    val smartOptAnalysisFailedText = stringResource(R.string.smart_opt_analysis_failed)
    val inventory = remember { PackageInventory(context) }
    val accessManager = remember { AccessManager(context) }
    val accessState by accessManager.state.collectAsState()
    val scope = rememberCoroutineScope()

    var destination by rememberSaveable { mutableStateOf(Destination.OVERVIEW.name) }
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<Int?>(null) }
    var deviceIdentity by remember {
        mutableStateOf(DeviceIdentity("${Build.MANUFACTURER} ${Build.MODEL}", Build.MODEL, Build.DEVICE))
    }
    val debloatProfileSupported = remember(deviceIdentity) {
        DebloatDeviceProfile.isSupported(
            manufacturer = Build.MANUFACTURER,
            model = deviceIdentity.model,
            codename = deviceIdentity.codename,
            sdk = Build.VERSION.SDK_INT,
            hyperOsVersion = deviceIdentity.hyperOsVersion
        )
    }
    var tuningState by remember { mutableStateOf(AccessTuningEngine.savedState(context)) }
    val debloatRestoreStore = remember { DebloatRestoreStore(context) }
    var disabledByAndroVanta by remember { mutableStateOf(debloatRestoreStore.packages()) }
    var isDebloatBusy by remember { mutableStateOf(false) }
    var hasGeminiApiKey by remember { mutableStateOf(SecureApiKeyStore.hasKey(context)) }
    var isAiAnalyzing by remember { mutableStateOf(false) }
    var aiAnalysis by remember { mutableStateOf<GeminiOptimizationAnalysis?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var appUpdateStatus by remember { mutableStateOf<GithubAppUpdateStatus?>(null) }
    var isCheckingForUpdates by remember { mutableStateOf(false) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0) }
    var downloadedUpdateFile by remember { mutableStateOf<File?>(null) }
    var updateInstallPermissionNeeded by remember { mutableStateOf(false) }
    var updateActionError by remember { mutableStateOf<String?>(null) }
    var tuningResult by remember { mutableStateOf<TuningOperationResult?>(null) }
    var maintenanceResult by remember { mutableStateOf<ShellResult?>(null) }
    var isTuningBusy by remember { mutableStateOf(false) }
    val availableRefreshRates = remember(context) { supportedRefreshRates(context) }

    DisposableEffect(accessManager) {
        onDispose { accessManager.close() }
    }

    fun scanPackages() {
        scope.launch {
            isScanning = true
            scanError = null
            try {
                apps = withContext(Dispatchers.IO) { inventory.scan() }
            } catch (_: Exception) {
                scanError = R.string.package_scan_failed
            } finally {
                isScanning = false
            }
        }
    }

    fun checkForAppUpdates() {
        if (isCheckingForUpdates || isDownloadingUpdate) return
        scope.launch {
            isCheckingForUpdates = true
            appUpdateStatus = null
            updateActionError = null
            downloadedUpdateFile = null
            updateInstallPermissionNeeded = false
            try {
                appUpdateStatus = GithubAppUpdater.check(BuildConfig.VERSION_CODE.toLong())
            } catch (error: Exception) {
                appUpdateStatus = GithubAppUpdateStatus.Failed(
                    error.message ?: "Unexpected error while checking GitHub Releases."
                )
            } finally {
                isCheckingForUpdates = false
            }
        }
    }

    fun downloadAppUpdate() {
        val update = (appUpdateStatus as? GithubAppUpdateStatus.Available)?.update ?: return
        if (isDownloadingUpdate) return
        scope.launch {
            isDownloadingUpdate = true
            downloadProgress = 0
            updateActionError = null
            downloadedUpdateFile = null
            try {
                downloadedUpdateFile = GithubAppUpdater.downloadAndVerify(context, update) { progress ->
                    withContext(Dispatchers.Main.immediate) {
                        downloadProgress = progress
                    }
                }
            } catch (error: Exception) {
                updateActionError = error.message ?: "The update could not be downloaded or verified."
            } finally {
                isDownloadingUpdate = false
            }
        }
    }

    fun installDownloadedUpdate() {
        val file = downloadedUpdateFile ?: return
        if (!file.isFile) {
            updateActionError = "The cached update APK is no longer available. Download it again."
            downloadedUpdateFile = null
            return
        }
        if (!context.packageManager.canRequestPackageInstalls()) {
            updateInstallPermissionNeeded = true
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }.onFailure { error ->
                updateActionError = error.message ?: "Could not open Android's unknown-app installation settings."
            }
            return
        }

        updateInstallPermissionNeeded = false
        updateActionError = null
        runCatching {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.updates",
                file
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
        }.onFailure { error ->
            updateActionError = error.message ?: "Could not open Android's package installer."
        }
    }

    fun requestRoot() {
        scope.launch {
            val granted = accessManager.requestRoot()
            accessManager.refresh()
            Toast.makeText(
                context,
                if (granted) "Root access granted." else "Root access was not granted.",
                Toast.LENGTH_SHORT
            ).show()
            if (granted) tuningState = AccessTuningEngine.savedState(context)
        }
    }

    fun connectShizuku() {
        accessManager.refresh()
        if (accessState.shizukuRunning) {
            accessManager.requestShizukuPermission()
        } else {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(AccessManager.SHIZUKU_PACKAGE)
            val intent = launchIntent ?: Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://shizuku.rikka.app/")
            )
            runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure {
                    Toast.makeText(context, "Install and start Shizuku, then connect it using Wireless debugging.", Toast.LENGTH_LONG).show()
                }
        }
    }

    fun runTuning(action: suspend () -> TuningOperationResult) {
        if (isTuningBusy) return
        scope.launch {
            isTuningBusy = true
            tuningResult = null
            maintenanceResult = null
            val result = withContext(Dispatchers.IO) {
                runCatching { action() }.getOrElse { error ->
                    TuningOperationResult(
                        com.d1spell.androvanta.core.TuningResultCode.APPLY_FAILED,
                        error.message ?: "Unexpected tuning error."
                    )
                }
            }
            tuningResult = result
            tuningState = AccessTuningEngine.savedState(context)
            isTuningBusy = false
        }
    }

    fun runMaintenance(action: MaintenanceAction) {
        if (isTuningBusy) return
        val shell = accessManager.shell()
        if (shell == null) {
            Toast.makeText(context, "Shizuku or root access is required.", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            isTuningBusy = true
            maintenanceResult = withContext(Dispatchers.IO) {
                AccessTuningEngine.runMaintenance(shell, action)
            }
            isTuningBusy = false
            Toast.makeText(
                context,
                if (maintenanceResult?.succeeded == true) "Maintenance command completed."
                else maintenanceResult?.output ?: "Maintenance command failed.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun runPackageAction(action: suspend (PrivilegedShell) -> ShellResult) {
        val shell = accessManager.shell()
        if (shell == null) {
            Toast.makeText(context, "Shizuku or root access is required for package changes.", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { action(shell) }.getOrElse {
                    ShellResult(-1, "", it.message ?: "Package operation failed.")
                }
            }
            Toast.makeText(
                context,
                if (result.succeeded) result.output.ifBlank { "Operation completed." }
                else result.output.ifBlank { "Operation failed (exit ${result.exitCode})." },
                Toast.LENGTH_LONG
            ).show()
            if (result.succeeded) scanPackages()
        }
    }

    fun applyDebloat(selectedApps: List<InstalledApp>) {
        if (selectedApps.isEmpty() || isDebloatBusy) return
        if (!debloatProfileSupported || selectedApps.any { it.packageName !in DebloatDeviceProfile.supportedPackages }) {
            Toast.makeText(context, debloatUnsupportedDeviceText, Toast.LENGTH_LONG).show()
            return
        }
        val shell = accessManager.shell()
        if (shell == null) {
            Toast.makeText(context, R.string.debloat_access_required, Toast.LENGTH_LONG).show()
            return
        }
        scope.launch {
            isDebloatBusy = true
            var applied = 0
            var failed = 0
            try {
                val counts = withContext(Dispatchers.IO) {
                    var successCount = 0
                    var failureCount = 0
                    selectedApps.forEach { app ->
                        val result = runCatching {
                            PackageActions.setEnabled(shell, app.packageName, false)
                        }.getOrNull()
                        if (result?.succeeded == true) {
                            debloatRestoreStore.add(app.packageName)
                            successCount++
                        } else {
                            failureCount++
                        }
                    }
                    successCount to failureCount
                }
                applied = counts.first
                failed = counts.second
                disabledByAndroVanta = debloatRestoreStore.packages()
                scanPackages()
                Toast.makeText(
                    context,
                    String.format(Locale.getDefault(), debloatApplyResultFormat, applied, failed),
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                isDebloatBusy = false
            }
        }
    }

    fun restoreDebloat() {
        if (isDebloatBusy || disabledByAndroVanta.isEmpty()) return
        val shell = accessManager.shell()
        if (shell == null) {
            Toast.makeText(context, R.string.debloat_access_required, Toast.LENGTH_LONG).show()
            return
        }
        // Restore is based on the app's local action log, not today's compatibility allowlist.
        // This keeps older disabled packages recoverable if a future version changes its profile.
        val pendingPackages = disabledByAndroVanta.toList()
        if (pendingPackages.isEmpty()) return
        scope.launch {
            isDebloatBusy = true
            var restored = 0
            var failed = 0
            try {
                val counts = withContext(Dispatchers.IO) {
                    var successCount = 0
                    var failureCount = 0
                    pendingPackages.forEach { packageName ->
                        val result = runCatching {
                            PackageActions.setEnabled(shell, packageName, true)
                        }.getOrNull()
                        if (result?.succeeded == true) {
                            debloatRestoreStore.remove(packageName)
                            successCount++
                        } else {
                            failureCount++
                        }
                    }
                    successCount to failureCount
                }
                restored = counts.first
                failed = counts.second
                disabledByAndroVanta = debloatRestoreStore.packages()
                scanPackages()
                Toast.makeText(
                    context,
                    String.format(Locale.getDefault(), debloatRestoreResultFormat, restored, failed),
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                isDebloatBusy = false
            }
        }
    }

    fun saveGeminiApiKey(value: String): Boolean {
        return runCatching {
            SecureApiKeyStore.save(context, value)
            hasGeminiApiKey = true
            aiAnalysis = null
            aiError = null
            true
        }.getOrElse { error ->
            aiError = error.message ?: smartOptKeySaveFailedText
            false
        }
    }

    fun deleteGeminiApiKey() {
        SecureApiKeyStore.delete(context)
        hasGeminiApiKey = false
        aiAnalysis = null
        aiError = null
    }

    fun analyzeWithAi() {
        if (isAiAnalyzing) return
        val apiKey = SecureApiKeyStore.load(context)
        if (apiKey.isNullOrBlank()) {
            hasGeminiApiKey = false
            aiError = smartOptAddKeyFirstText
            return
        }
        val shell = accessManager.shell()
        if (shell == null) {
            aiError = debloatAccessRequiredText
            return
        }
        scope.launch {
            isAiAnalyzing = true
            aiAnalysis = null
            aiError = null
            try {
                val result = withContext(Dispatchers.IO) {
                    val currentSettings = AccessTuningEngine.readCurrentValues(
                        context,
                        shell,
                        GeminiOptimizationAdvisor.requiredSettingKeys
                    ) ?: error(smartOptSettingsReadFailedText)
                    val memoryInfo = ActivityManager.MemoryInfo()
                    context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(memoryInfo)
                    val totalRamMiB = if (memoryInfo.totalMem > 0L) {
                        memoryInfo.totalMem / (1024L * 1024L)
                    } else {
                        0L
                    }
                    GeminiOptimizationAdvisor.analyze(
                        apiKey,
                        GeminiDeviceSnapshot(
                            manufacturer = Build.MANUFACTURER.orEmpty(),
                            model = deviceIdentity.model,
                            codename = deviceIdentity.codename,
                            androidVersion = Build.VERSION.RELEASE.orEmpty(),
                            sdk = Build.VERSION.SDK_INT,
                            totalRamMiB = totalRamMiB,
                            supportedRefreshRates = availableRefreshRates,
                            currentSettings = currentSettings
                        )
                    )
                }
                aiAnalysis = result
            } catch (error: Exception) {
                aiError = error.message ?: smartOptAnalysisFailedText
            } finally {
                isAiAnalyzing = false
            }
        }
    }

    LaunchedEffect(Unit) {
        scanPackages()
        deviceIdentity = withContext(Dispatchers.IO) { DeviceIdentity.read() }
        accessManager.refresh()
        checkForAppUpdates()
    }

    val privileged = accessState.privileged
    val visibleDestinations = remember(privileged) {
        Destination.entries.filter {
            privileged || it != Destination.TUNING
        }
    }
    val requestedDestination = Destination.entries.firstOrNull { it.name == destination }
        ?: Destination.OVERVIEW
    val selectedDestination = if (!privileged && requestedDestination == Destination.TUNING) Destination.OVERVIEW else requestedDestination

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("AndroVanta", fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(R.string.app_subtitle, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                visibleDestinations.forEach { item ->
                    NavigationBarItem(
                        selected = selectedDestination == item,
                        onClick = { destination = item.name },
                        icon = {
                            Icon(
                                imageVector = when (item) {
                                    Destination.OVERVIEW -> Icons.Filled.Home
                                    Destination.PACKAGES -> Icons.Filled.Apps
                                    Destination.DEBLOAT -> Icons.Filled.Android
                                    Destination.TUNING -> Icons.Filled.Tune
                                    Destination.SETTINGS -> Icons.Filled.Settings
                                },
                                contentDescription = null
                            )
                        },
                        label = {
                            Text(
                                stringResource(item.titleResource()),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }
        }
    ) { insets ->
        when (selectedDestination) {
            Destination.OVERVIEW -> OverviewScreen(
                modifier = Modifier.padding(insets),
                accessState = accessState,
                deviceIdentity = deviceIdentity,
                appCount = apps.size,
                isScanning = isScanning,
                onRequestRoot = ::requestRoot,
                onConnectShizuku = ::connectShizuku,
                onRefreshAccess = accessManager::refresh,
                onScan = ::scanPackages,
                onOpenPackages = { destination = Destination.PACKAGES.name }
            )
            Destination.PACKAGES -> PackagesScreen(
                modifier = Modifier.padding(insets),
                apps = apps,
                isScanning = isScanning,
                error = scanError,
                privileged = privileged,
                onScan = ::scanPackages,
                onLoadPermissions = inventory::permissionsFor,
                onSetEnabled = { app, enabled ->
                    runPackageAction { shell ->
                        PackageActions.setEnabled(shell, app.packageName, enabled)
                    }
                },
                onUninstallForUser = { app ->
                    runPackageAction { shell ->
                        PackageActions.uninstallForUser(shell, app.packageName)
                    }
                },
                onSetPermission = { app, permission, grant ->
                    runPackageAction { shell ->
                        PackageActions.setPermission(shell, app.packageName, permission, grant)
                    }
                }
            )
            Destination.DEBLOAT -> DebloatScreen(
                modifier = Modifier.padding(insets),
                apps = apps,
                isScanning = isScanning,
                privileged = privileged,
                supportedDevice = debloatProfileSupported,
                isBusy = isDebloatBusy,
                disabledByAndroVanta = disabledByAndroVanta,
                onRefresh = ::scanPackages,
                onApply = ::applyDebloat,
                onRestore = ::restoreDebloat
            )
            Destination.TUNING -> TuningScreen(
                modifier = Modifier.padding(insets),
                state = tuningState,
                result = tuningResult,
                maintenanceResult = maintenanceResult,
                isBusy = isTuningBusy,
                accessDescription = accessState.accessDescription,
                refreshRates = availableRefreshRates,
                hasAiApiKey = hasGeminiApiKey,
                isAiAnalyzing = isAiAnalyzing,
                aiAnalysis = aiAnalysis,
                aiError = aiError,
                onSaveAiApiKey = ::saveGeminiApiKey,
                onDeleteAiApiKey = ::deleteGeminiApiKey,
                onAnalyzeWithAi = ::analyzeWithAi,
                onReadCurrentValues = { keys ->
                    accessManager.shell()?.let { AccessTuningEngine.readCurrentValues(context, it, keys) }
                },
                onApplyChanges = { changes ->
                    runTuning {
                        accessManager.shell()?.let { AccessTuningEngine.applyBatch(context, it, changes) }
                            ?: TuningOperationResult(com.d1spell.androvanta.core.TuningResultCode.ROOT_REQUIRED)
                    }
                },
                onRunMaintenance = ::runMaintenance,
                onRestore = {
                    runTuning {
                        accessManager.shell()?.let { AccessTuningEngine.restore(context, it) }
                            ?: TuningOperationResult(com.d1spell.androvanta.core.TuningResultCode.ROOT_REQUIRED)
                    }
                }
            )
            Destination.SETTINGS -> SettingsScreen(
                modifier = Modifier.padding(insets),
                language = AppPreferences.language(context),
                themeMode = themeMode,
                accentPalette = accentPalette,
                customPalette = customPalette,
                updateStatus = appUpdateStatus,
                isCheckingForUpdates = isCheckingForUpdates,
                isDownloadingUpdate = isDownloadingUpdate,
                downloadProgress = downloadProgress,
                hasDownloadedUpdate = downloadedUpdateFile != null,
                installPermissionNeeded = updateInstallPermissionNeeded,
                updateActionError = updateActionError,
                onCheckForUpdates = ::checkForAppUpdates,
                onDownloadUpdate = ::downloadAppUpdate,
                onInstallUpdate = ::installDownloadedUpdate,
                onLanguageChanged = onLanguageChanged,
                onThemeModeChanged = onThemeModeChanged,
                onAccentPaletteChanged = onAccentPaletteChanged,
                onCustomPaletteChanged = onCustomPaletteChanged
            )
        }
    }
}

private fun Destination.titleResource(): Int = when (this) {
    Destination.OVERVIEW -> R.string.nav_overview
    Destination.PACKAGES -> R.string.nav_packages
    Destination.DEBLOAT -> R.string.nav_debloat
    Destination.TUNING -> R.string.nav_tuning
    Destination.SETTINGS -> R.string.nav_settings
}

@Composable
private fun OverviewScreen(
    modifier: Modifier = Modifier,
    accessState: AccessState,
    deviceIdentity: DeviceIdentity,
    appCount: Int,
    isScanning: Boolean,
    onRequestRoot: () -> Unit,
    onConnectShizuku: () -> Unit,
    onRefreshAccess: () -> Unit,
    onScan: () -> Unit,
    onOpenPackages: () -> Unit
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.device_snapshot), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(deviceIdentity.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                DeviceDetail(R.string.device_model, deviceIdentity.model)
                DeviceDetail(R.string.device_codename, deviceIdentity.codename)
                DeviceDetail(R.string.android_version, Build.VERSION.RELEASE)
                DeviceDetail(R.string.sdk_version, Build.VERSION.SDK_INT.toString())
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(stringResource(R.string.metric_packages), appCount.toString(), Modifier.weight(1f))
                    MetricTile(stringResource(R.string.metric_android), Build.VERSION.RELEASE, Modifier.weight(1f))
                }
            }
        }

        SectionHeader(R.string.access)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (accessState.privileged) accessState.accessDescription else stringResource(R.string.no_privileged_access),
                    fontWeight = FontWeight.SemiBold,
                    color = if (accessState.privileged) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when {
                        accessState.active == AccessKind.ROOT -> stringResource(R.string.root_access_active)
                        accessState.active == AccessKind.SHIZUKU && accessState.shizukuUid == 0 -> stringResource(R.string.shizuku_root_active)
                        accessState.active == AccessKind.SHIZUKU -> stringResource(R.string.shizuku_shell_active)
                        accessState.shizukuTooOld -> stringResource(R.string.shizuku_too_old)
                        accessState.shizukuRunning && !accessState.shizukuPermission -> stringResource(R.string.shizuku_permission_needed)
                        else -> stringResource(R.string.access_features_hidden)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!accessState.privileged) {
                    Button(onClick = onConnectShizuku, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(
                                if (accessState.shizukuRunning && !accessState.shizukuPermission) R.string.grant_shizuku_permission
                                else R.string.connect_shizuku
                            )
                        )
                    }
                    OutlinedButton(onClick = onRequestRoot, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.request_root_access))
                    }
                    TextButton(onClick = onRefreshAccess, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.refresh_access_status))
                    }
                }
                Text(
                    stringResource(R.string.access_shizuku_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SectionHeader(R.string.quick_access)
        Card(modifier = Modifier.fillMaxWidth(), onClick = onOpenPackages) {
            Row(
                Modifier.padding(16.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.package_inventory), fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.package_inventory_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(stringResource(R.string.open), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        }
        Card(modifier = Modifier.fillMaxWidth(), onClick = onScan) {
            Row(
                Modifier.padding(16.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.refresh_inventory), fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(if (isScanning) R.string.scanning_inventory else R.string.refresh_inventory_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text("↻", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
            }
        }

        SectionHeader(R.string.current_build)
        Text(stringResource(R.string.current_build_description, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private enum class PackageStatusFilter { ALL, ENABLED, DISABLED }
private enum class UadListFilter { ALL, OEM, GOOGLE, AOSP, CARRIER, MISC }
private enum class UadRiskFilter { ALL, RECOMMENDED, ADVANCED, EXPERT, UNSAFE }

@Composable
private fun PackagesScreen(
    modifier: Modifier = Modifier,
    apps: List<InstalledApp>,
    isScanning: Boolean,
    error: Int?,
    privileged: Boolean,
    onScan: () -> Unit,
    onLoadPermissions: suspend (String) -> List<PackagePermission>,
    onSetEnabled: (InstalledApp, Boolean) -> Unit,
    onUninstallForUser: (InstalledApp) -> Unit,
    onSetPermission: (InstalledApp, PackagePermission, Boolean) -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(PackageFilter.ALL.name) }
    var status by rememberSaveable { mutableStateOf(PackageStatusFilter.ALL.name) }
    var catalogue by rememberSaveable { mutableStateOf(UadListFilter.ALL.name) }
    var risk by rememberSaveable { mutableStateOf(UadRiskFilter.ALL.name) }
    var selectedPackageName by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedFilter = PackageFilter.entries.firstOrNull { it.name == filter } ?: PackageFilter.ALL
    val selectedStatus = PackageStatusFilter.entries.firstOrNull { it.name == status } ?: PackageStatusFilter.ALL
    val selectedCatalogue = UadListFilter.entries.firstOrNull { it.name == catalogue } ?: UadListFilter.ALL
    val selectedRisk = UadRiskFilter.entries.firstOrNull { it.name == risk } ?: UadRiskFilter.ALL

    val filteredApps = remember(apps, search, selectedFilter, selectedStatus, selectedCatalogue, selectedRisk) {
        apps.filter { app ->
            val uad = app.uad
            val matchesSearch = search.isBlank() ||
                app.label.contains(search, ignoreCase = true) ||
                app.packageName.contains(search, ignoreCase = true) ||
                uad?.description?.contains(search, ignoreCase = true) == true
            val matchesClass = when (selectedFilter) {
                PackageFilter.ALL -> true
                PackageFilter.USER -> app.classification == PackageClass.USER
                PackageFilter.SYSTEM -> app.classification == PackageClass.SYSTEM
                PackageFilter.PROTECTED -> app.classification == PackageClass.PROTECTED
            }
            val matchesStatus = when (selectedStatus) {
                PackageStatusFilter.ALL -> true
                PackageStatusFilter.ENABLED -> app.enabled
                PackageStatusFilter.DISABLED -> !app.enabled
            }
            val matchesCatalogue = when (selectedCatalogue) {
                UadListFilter.ALL -> true
                UadListFilter.OEM -> uad?.listCode == "o"
                UadListFilter.GOOGLE -> uad?.listCode == "g"
                UadListFilter.AOSP -> uad?.listCode == "a"
                UadListFilter.CARRIER -> uad?.listCode == "c"
                UadListFilter.MISC -> uad?.listCode == "m"
            }
            val matchesRisk = when (selectedRisk) {
                UadRiskFilter.ALL -> true
                UadRiskFilter.RECOMMENDED -> uad?.removalCode == "r"
                UadRiskFilter.ADVANCED -> uad?.removalCode == "a"
                UadRiskFilter.EXPERT -> uad?.removalCode == "e"
                UadRiskFilter.UNSAFE -> uad?.removalCode == "u"
            }
            matchesSearch && matchesClass && matchesStatus && matchesCatalogue && matchesRisk
        }
    }

    val selectedApp = apps.firstOrNull { it.packageName == selectedPackageName }
    Column(
        modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text(stringResource(R.string.search_packages_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                pluralStringResource(R.plurals.packages_count, filteredApps.size, filteredApps.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (isScanning) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                TextButton(onClick = onScan, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                    Text(stringResource(R.string.rescan))
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(vertical = 1.dp)) {
            items(PackageFilter.entries) { item ->
                FilterChip(
                    selected = selectedFilter == item,
                    onClick = { filter = item.name },
                    label = { Text(stringResource(item.labelResource())) }
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(vertical = 1.dp)) {
            items(PackageStatusFilter.entries) { item ->
                FilterChip(
                    selected = selectedStatus == item,
                    onClick = { status = item.name },
                    label = {
                        Text(
                            stringResource(
                                when (item) {
                                    PackageStatusFilter.ALL -> R.string.filter_all_status
                                    PackageStatusFilter.ENABLED -> R.string.filter_enabled
                                    PackageStatusFilter.DISABLED -> R.string.filter_disabled
                                }
                            )
                        )
                    }
                )
            }
            item {
                FilterChip(
                    selected = selectedCatalogue == UadListFilter.ALL,
                    onClick = { catalogue = UadListFilter.ALL.name },
                    label = { Text(stringResource(R.string.filter_all)) }
                )
            }
            items(UadListFilter.entries.drop(1)) { item ->
                FilterChip(
                    selected = selectedCatalogue == item,
                    onClick = { catalogue = item.name },
                    label = {
                        Text(stringResource(when (item) {
                            UadListFilter.OEM -> R.string.uad_oem
                            UadListFilter.GOOGLE -> R.string.uad_google
                            UadListFilter.AOSP -> R.string.uad_aosp
                            UadListFilter.CARRIER -> R.string.uad_carrier
                            UadListFilter.MISC -> R.string.uad_misc
                            UadListFilter.ALL -> R.string.filter_all
                        }))
                    }
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(vertical = 1.dp)) {
            items(UadRiskFilter.entries) { item ->
                FilterChip(
                    selected = selectedRisk == item,
                    onClick = { risk = item.name },
                    label = {
                        Text(stringResource(when (item) {
                            UadRiskFilter.ALL -> R.string.filter_all_risks
                            UadRiskFilter.RECOMMENDED -> R.string.uad_recommended
                            UadRiskFilter.ADVANCED -> R.string.uad_advanced
                            UadRiskFilter.EXPERT -> R.string.uad_expert
                            UadRiskFilter.UNSAFE -> R.string.uad_unsafe
                        }))
                    }
                )
            }
        }

        if (error != null) {
            Text(stringResource(error), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 4.dp))
        }
        if (filteredApps.isEmpty() && !isScanning) {
            Column(
                Modifier.fillMaxWidth().weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(stringResource(R.string.no_matching_packages), fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.try_another_search), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    PackageRow(app = app, onClick = { selectedPackageName = app.packageName })
                }
            }
        }
    }

    selectedApp?.let { app ->
        PackageDetailDialog(
            app = app,
            privileged = privileged,
            onLoadPermissions = onLoadPermissions,
            onDismiss = { selectedPackageName = null },
            onSetEnabled = { enabled -> onSetEnabled(app, enabled) },
            onUninstallForUser = { onUninstallForUser(app) },
            onSetPermission = { permission, grant -> onSetPermission(app, permission, grant) }
        )
    }
}

private fun PackageFilter.labelResource(): Int = when (this) {
    PackageFilter.ALL -> R.string.filter_all
    PackageFilter.USER -> R.string.filter_user
    PackageFilter.SYSTEM -> R.string.filter_system
    PackageFilter.PROTECTED -> R.string.filter_protected
}

@Composable
private fun PackageRow(app: InstalledApp, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (app.icon != null) {
                Image(
                    bitmap = app.icon.asImageBitmap(),
                    contentDescription = app.label,
                    modifier = Modifier.size(42.dp)
                )
            } else {
                Icon(Icons.Filled.Android, contentDescription = null, modifier = Modifier.size(42.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    app.label,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val stateResource = when {
                    app.isSystem && app.enabled -> R.string.package_enabled_system
                    app.isSystem -> R.string.package_disabled_system
                    app.enabled -> R.string.package_enabled_user
                    else -> R.string.package_disabled_user
                }
                Text(stringResource(stateResource), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ClassificationPill(app.classification)
                if (app.uad != null) {
                    Text(
                        stringResource(R.string.uad_data_available),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Icon(Icons.Filled.ArrowForwardIos, contentDescription = stringResource(R.string.package_details), modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PackageDetailDialog(
    app: InstalledApp,
    privileged: Boolean,
    onLoadPermissions: suspend (String) -> List<PackagePermission>,
    onDismiss: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onUninstallForUser: () -> Unit,
    onSetPermission: (PackagePermission, Boolean) -> Unit
) {
    val context = LocalContext.current
    var pendingAction by remember(app.packageName) { mutableStateOf<String?>(null) }
    var showActionConfirm by remember(app.packageName) { mutableStateOf(false) }


    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (app.icon != null) {
                    Image(bitmap = app.icon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(36.dp))
                }
                Text(app.label, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ClassificationPill(app.classification)
                    Text(
                        stringResource(if (app.enabled) R.string.package_state_enabled else R.string.package_state_disabled),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                HorizontalDivider()
                Text(stringResource(R.string.package_description), fontWeight = FontWeight.SemiBold)
                Text(
                    app.uad?.description ?: stringResource(R.string.uad_description_unavailable),
                    style = MaterialTheme.typography.bodySmall
                )
                app.uad?.let { entry ->
                    Text(
                        stringResource(
                            R.string.uad_metadata,
                            uadListLabel(entry.listCode),
                            uadRemovalLabel(entry.removalCode)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (entry.dependencies.isNotEmpty()) {
                        Text(stringResource(R.string.uad_dependencies, entry.dependencies.joinToString()))
                    }
                    if (entry.neededBy.isNotEmpty()) {
                        Text(stringResource(R.string.uad_needed_by, entry.neededBy.joinToString()))
                    }
                    Text(stringResource(R.string.uad_data_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                HorizontalDivider()
                Text(stringResource(R.string.package_metadata_title), fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.package_version, app.versionName ?: stringResource(R.string.package_version_unknown)),
                    style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.package_last_used, app.lastUsedTime?.let { formatLastUsed(it) }
                    ?: stringResource(R.string.package_last_used_unknown)), style = MaterialTheme.typography.bodySmall)
                if (app.lastUsedTime == null) {
                    TextButton(onClick = {
                        runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                    }) { Text(stringResource(R.string.grant_usage_access)) }
                }
                app.uad?.let { entry ->
                    Text(stringResource(R.string.package_recommendation, uadRecommendationLabel(entry.removalCode)),
                        style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.package_cleanup_level, uadRemovalLabel(entry.removalCode)),
                        style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.package_risk, uadRiskLabel(entry.removalCode)),
                        style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
                Text(stringResource(R.string.package_actions_title), fontWeight = FontWeight.SemiBold)
                if (privileged) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                pendingAction = if (app.enabled) "disable" else "enable"
                                showActionConfirm = true
                            },
                            enabled = app.classification != PackageClass.PROTECTED,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(if (app.enabled) R.string.disable_package else R.string.enable_package))
                        }
                        OutlinedButton(
                            onClick = {
                                pendingAction = "uninstall"
                                showActionConfirm = true
                            },
                            enabled = app.classification != PackageClass.PROTECTED,
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.uninstall_for_user)) }
                    }
                    if (app.classification == PackageClass.PROTECTED) {
                        Text(stringResource(R.string.protected_package_action_blocked), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    Text(stringResource(R.string.package_actions_need_access), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.packageName, null))
                        runCatching { context.startActivity(intent) }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.open_android_app_info)) }


            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    )

    if (showActionConfirm && pendingAction != null) {
        val action = pendingAction
        AlertDialog(
            onDismissRequest = { showActionConfirm = false },
            title = { Text(stringResource(R.string.confirm_package_action)) },
            text = {
                Text(
                    when (action) {
                        "disable" -> stringResource(R.string.confirm_disable_package, app.label)
                        "enable" -> stringResource(R.string.confirm_enable_package, app.label)
                        else -> stringResource(R.string.confirm_uninstall_package, app.label)
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showActionConfirm = false
                    when (action) {
                        "disable" -> onSetEnabled(false)
                        "enable" -> onSetEnabled(true)
                        "uninstall" -> onUninstallForUser()
                    }
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showActionConfirm = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun uadListLabel(code: String): String = stringResource(when (code) {
    "o" -> R.string.uad_oem
    "g" -> R.string.uad_google
    "a" -> R.string.uad_aosp
    "c" -> R.string.uad_carrier
    "m" -> R.string.uad_misc
    else -> R.string.uad_unclassified
})

private fun formatLastUsed(timestamp: Long): String =
    DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.getDefault())
        .withZone(ZoneId.systemDefault())
        .format(java.time.Instant.ofEpochMilli(timestamp))

private fun supportedRefreshRates(context: Context): List<Int> = runCatching {
    context.getSystemService(DisplayManager::class.java)
        ?.getDisplay(Display.DEFAULT_DISPLAY)
        ?.supportedModes
        ?.map { it.refreshRate.toInt() }
        ?.filter { it in 30..240 }
        ?.distinct()
        ?.sorted()
        .orEmpty()
}.getOrDefault(emptyList())

@Composable
private fun uadRecommendationLabel(code: String): String = stringResource(when (code) {
    "r" -> R.string.uad_recommendation_remove
    "a" -> R.string.uad_recommendation_advanced
    "e", "u" -> R.string.uad_recommendation_keep
    else -> R.string.uad_recommendation_unknown
})

@Composable
private fun uadRiskLabel(code: String): String = stringResource(when (code) {
    "r" -> R.string.uad_risk_low
    "a" -> R.string.uad_risk_medium
    "e" -> R.string.uad_risk_high
    "u" -> R.string.uad_risk_critical
    else -> R.string.uad_risk_unknown
})

@Composable
private fun uadRemovalLabel(code: String): String = stringResource(when (code) {
    "r" -> R.string.uad_recommended
    "a" -> R.string.uad_advanced
    "e" -> R.string.uad_expert
    "u" -> R.string.uad_unsafe
    else -> R.string.uad_unclassified
})

private data class StagedTweak(
    val key: String,
    val value: String,
    val title: String,
    val description: String
)

@Composable
private fun TuningScreen(
    modifier: Modifier = Modifier,
    state: com.d1spell.androvanta.core.SavedTuningState,
    result: TuningOperationResult?,
    maintenanceResult: ShellResult?,
    isBusy: Boolean,
    accessDescription: String,
    refreshRates: List<Int>,
    onReadCurrentValues: suspend (Set<String>) -> Map<String, String>?,
    onApplyChanges: (Map<String, String>) -> Unit,
    onRunMaintenance: (MaintenanceAction) -> Unit,
    onRestore: () -> Unit,
    hasAiApiKey: Boolean,
    isAiAnalyzing: Boolean,
    aiAnalysis: GeminiOptimizationAnalysis?,
    aiError: String?,
    onSaveAiApiKey: (String) -> Boolean,
    onDeleteAiApiKey: () -> Unit,
    onAnalyzeWithAi: () -> Unit
) {
    val context = LocalContext.current
    var category by rememberSaveable { mutableStateOf("home") }
    var staged by remember { mutableStateOf<Map<String, StagedTweak>>(emptyMap()) }
    var showReview by remember { mutableStateOf(false) }
    var currentValues by remember { mutableStateOf<Map<String, String>?>(null) }
    var isReadingCurrent by remember { mutableStateOf(false) }
    var pendingMaintenance by remember { mutableStateOf<MaintenanceAction?>(null) }
    var showRestoreConfirm by remember { mutableStateOf(false) }

    fun stage(key: String, value: String, title: String, description: String) {
        staged = staged + (key to StagedTweak(key, value, title, description))
    }

    fun stageProfile(profile: TuningProfile, title: String, description: String) {
        val targets = linkedMapOf(
            "window_animation_scale" to profile.animationScale,
            "transition_animation_scale" to profile.animationScale,
            "animator_duration_scale" to profile.animationScale
        )
        profile.batterySaver?.let { targets["battery_saver"] = if (it) "1" else "0" }
        targets.forEach { (key, value) ->
            stage(key, value, title, description)
        }
    }

    fun stageToggle(toggle: TuningToggle, enabled: Boolean, title: String, description: String) {
        val key = "${toggle.namespace}:${toggle.preferenceKey}"
        stage(key, if (enabled) "1" else "0", title, description)
    }

    LaunchedEffect(showReview, staged.keys) {
        if (showReview && staged.isNotEmpty()) {
            isReadingCurrent = true
            currentValues = onReadCurrentValues(staged.keys)
            isReadingCurrent = false
        } else {
            currentValues = null
        }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (category == "home") {
            Text(stringResource(R.string.tuning_profiles), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.tuning_intro), color = MaterialTheme.colorScheme.onSurfaceVariant)
            AssistChip(onClick = {}, enabled = false, label = { Text(accessDescription) })
            TuningCategoryCard(Icons.Filled.Tune, R.string.tuning_category_profiles, R.string.tuning_category_profiles_description) { category = "profiles" }
            TuningCategoryCard(Icons.Filled.Settings, R.string.tuning_category_animations, R.string.tuning_category_animations_description) { category = "animations" }
            TuningCategoryCard(Icons.Filled.Android, R.string.tuning_category_display, R.string.tuning_category_display_description) { category = "display" }
            TuningCategoryCard(Icons.Filled.Apps, R.string.tuning_category_background, R.string.tuning_category_background_description) { category = "background" }
            TuningCategoryCard(Icons.Filled.Settings, R.string.tuning_category_advanced, R.string.tuning_category_advanced_description) { category = "advanced" }
            TuningCategoryCard(Icons.Filled.Android, R.string.tuning_category_maintenance, R.string.tuning_category_maintenance_description) { category = "maintenance" }
            TuningCategoryCard(Icons.Filled.Tune, R.string.tuning_category_smart, R.string.tuning_category_smart_description) { category = "smart" }
        } else {
            TextButton(onClick = { category = "home" }) {
                Text(stringResource(R.string.tuning_back_to_categories))
            }
            Text(stringResource(tuningCategoryTitleResource(category)), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(stringResource(tuningCategoryDescriptionResource(category)), color = MaterialTheme.colorScheme.onSurfaceVariant)
            AssistChip(onClick = {}, enabled = false, label = { Text(accessDescription) })
        }

        when (category) {
            "home" -> Unit
            "profiles" -> {
                TuningProfile.entries.forEach { profile ->
                    val profileTitle = stringResource(profile.titleResource())
                    val profileDescription = stringResource(profile.descriptionResource())
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(profileTitle, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                                if (state.activeProfile == profile.preferenceValue) {
                                    AssistChip(onClick = {}, enabled = false, label = { Text(stringResource(R.string.profile_active)) })
                                }
                            }
                            Text(profileDescription, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = { stageProfile(profile, profileTitle, profileDescription) }, enabled = !isBusy, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.add_to_change_plan))
                            }
                        }
                    }
                }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.restore_original_settings), fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.restore_original_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = { showRestoreConfirm = true }, enabled = state.canRestore && !isBusy, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.restore_original))
                        }
                    }
                }
            }
            "animations" -> {
                val animationsTitle = stringResource(R.string.tweak_animations_title)
                val animationsDescription = stringResource(R.string.tweak_animations_description)
                val batterySaverTitle = stringResource(R.string.tweak_battery_saver_title)
                val batterySaverDescription = stringResource(R.string.tweak_battery_saver_description)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(animationsTitle, fontWeight = FontWeight.SemiBold)
                        Text(animationsDescription, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("1.0" to R.string.animation_scale_1x, "0.5" to R.string.animation_scale_half, "0.0" to R.string.animation_scale_off).forEach { (value, label) ->
                                OutlinedButton(onClick = {
                                    listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale").forEach { key ->
                                        stage(key, value, animationsTitle, animationsDescription)
                                    }
                                }, enabled = !isBusy, modifier = Modifier.weight(1f)) { Text(stringResource(label)) }
                            }
                        }
                    }
                }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(batterySaverTitle, fontWeight = FontWeight.SemiBold)
                        Text(batterySaverDescription, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { stage("battery_saver", "1", batterySaverTitle, batterySaverDescription) }, enabled = !isBusy, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.enable_battery_saver)) }
                            OutlinedButton(onClick = { stage("battery_saver", "0", batterySaverTitle, batterySaverDescription) }, enabled = !isBusy, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.disable_battery_saver)) }
                        }
                    }
                }
            }
            "display" -> {
                val refreshRateTitle = stringResource(R.string.refresh_rate_title)
                val refreshRateDescription = stringResource(R.string.refresh_rate_description)
                val refreshRateDefault = stringResource(R.string.refresh_rate_system_default)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.refresh_rate_title), fontWeight = FontWeight.SemiBold)
                        Text(refreshRateDescription, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = {
                            listOf("system:peak_refresh_rate", "system:min_refresh_rate").forEach { key ->
                                stage(key, "__NULL__", refreshRateDefault, refreshRateDescription)
                            }
                        }, enabled = !isBusy, modifier = Modifier.fillMaxWidth()) { Text(refreshRateDefault) }
                        if (refreshRates.isEmpty()) {
                            Text(stringResource(R.string.refresh_rate_unavailable), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                refreshRates.forEach { rate ->
                                    FilterChip(selected = false, onClick = {
                                        listOf("system:peak_refresh_rate", "system:min_refresh_rate").forEach { key ->
                                            stage(key, rate.toString(), refreshRateTitle, refreshRateDescription)
                                        }
                                    }, enabled = !isBusy, label = { Text("$rate Hz") })
                                }
                            }
                        }
                        Text(stringResource(R.string.refresh_rate_warning), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            "background" -> {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(TuningToggle.MOBILE_DATA_ALWAYS_ON, TuningToggle.WIFI_SCAN_ALWAYS_ENABLED, TuningToggle.BLE_SCAN_ALWAYS_ENABLED).forEach { toggle ->
                            val title = stringResource(toggle.titleResource())
                            val description = stringResource(toggle.descriptionResource())
                            Text(title, fontWeight = FontWeight.Medium)
                            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { stageToggle(toggle, true, title, description) }, enabled = !isBusy, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.enable)) }
                                OutlinedButton(onClick = { stageToggle(toggle, false, title, description) }, enabled = !isBusy, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.disable)) }
                            }
                        }
                    }
                }
            }
            "advanced" -> {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(TuningToggle.WINDOW_BLURS, TuningToggle.HIGH_CONTRAST_TEXT, TuningToggle.DISABLE_HW_OVERLAYS, TuningToggle.ALWAYS_FINISH_ACTIVITIES).forEach { toggle ->
                            val title = stringResource(toggle.titleResource())
                            val description = stringResource(toggle.descriptionResource())
                            Text(title, fontWeight = FontWeight.Medium)
                            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { stageToggle(toggle, true, title, description) }, enabled = !isBusy, modifier = Modifier.weight(1f)) {
                                    Text(stringResource(if (toggle == TuningToggle.WINDOW_BLURS) R.string.disable_blur else R.string.enable))
                                }
                                OutlinedButton(onClick = { stageToggle(toggle, false, title, description) }, enabled = !isBusy, modifier = Modifier.weight(1f)) {
                                    Text(stringResource(if (toggle == TuningToggle.WINDOW_BLURS) R.string.enable_blur else R.string.disable))
                                }
                            }
                        }
                    }
                }
            }
            "maintenance" -> {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.maintenance_title), fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.maintenance_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MaintenanceAction.entries.forEach { action ->
                            OutlinedButton(onClick = { pendingMaintenance = action }, enabled = !isBusy, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(action.titleResource()))
                            }
                        }
                        Text(stringResource(R.string.maintenance_restore_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        maintenanceResult?.let { output ->
                            Text(output.output.ifBlank { "Exit code: ${output.exitCode}" },
                                color = if (output.succeeded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            "smart" -> SmartOptimizationScreen(
                hasApiKey = hasAiApiKey,
                isAnalyzing = isAiAnalyzing,
                analysis = aiAnalysis,
                error = aiError,
                onSaveApiKey = onSaveAiApiKey,
                onDeleteApiKey = onDeleteAiApiKey,
                onAnalyze = onAnalyzeWithAi,
                onAddToPlan = { recommendation, title ->
                    GeminiOptimizationAdvisor.targetsFor(recommendation.actionId).forEach { (key, value) ->
                        stage(key, value, title, recommendation.rationale)
                    }
                }
            )
        }

        if (staged.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.pending_changes_count, staged.size), fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { staged = emptyMap() }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.clear_change_plan)) }
                        Button(onClick = { showReview = true }, enabled = !isBusy, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.review_changes)) }
                    }
                }
            }
        }

        if (isBusy) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.tuning_in_progress))
            }
        }
        if (result != null) {
            val resultResource = when (result.code) {
                TuningResultCode.APPLIED -> R.string.tuning_result_applied
                TuningResultCode.RESTORED -> R.string.tuning_result_restored
                TuningResultCode.NO_RESTORE_POINT -> R.string.tuning_result_no_restore
                TuningResultCode.ROOT_REQUIRED -> R.string.tuning_result_root_required
                TuningResultCode.READ_FAILED -> R.string.tuning_result_read_failed
                TuningResultCode.BATTERY_SAVER_CONFLICT -> R.string.tuning_result_battery_saver_conflict
                TuningResultCode.APPLY_FAILED -> R.string.tuning_result_apply_failed
                TuningResultCode.VERIFY_FAILED -> R.string.tuning_result_verify_failed
                TuningResultCode.ROLLBACK_FAILED -> R.string.tuning_result_rollback_failed
                TuningResultCode.STORAGE_FAILED -> R.string.tuning_result_storage_failed
            }
            val resultText = stringResource(resultResource)
            Text(result.detail?.takeIf(String::isNotBlank)?.let { "$resultText\n$it" } ?: resultText,
                color = if (result.succeeded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall)
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.tuning_safety_note), Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall)
        }
    }

    if (showReview) {
        AlertDialog(
            onDismissRequest = { showReview = false },
            title = { Text(stringResource(R.string.review_changes_title)) },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.review_changes_description), style = MaterialTheme.typography.bodySmall)
                    if (isReadingCurrent) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(stringResource(R.string.reading_current_values))
                        }
                    } else if (currentValues == null) {
                        Text(stringResource(R.string.current_values_unavailable), color = MaterialTheme.colorScheme.error)
                    } else {
                        staged.values.forEach { change ->
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(change.title, fontWeight = FontWeight.SemiBold)
                                    Text(change.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(stringResource(R.string.current_value, displaySettingValue(currentValues?.get(change.key) ?: "—", context)),
                                        style = MaterialTheme.typography.bodySmall)
                                    Text(stringResource(R.string.new_value, displaySettingValue(change.value, context)),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        if (staged.keys.any { it == "global:disable_hw_overlays" || it == "global:always_finish_activities" }) {
                            Text(stringResource(R.string.experimental_batch_warning), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showReview = false
                    onApplyChanges(staged.mapValues { it.value.value })
                    staged = emptyMap()
                }, enabled = !isReadingCurrent && currentValues != null && !isBusy) { Text(stringResource(R.string.apply_changes)) }
            },
            dismissButton = {
                TextButton(onClick = { showReview = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            title = { Text(stringResource(R.string.restore_confirm_title)) },
            text = { Text(stringResource(R.string.restore_confirm_description)) },
            confirmButton = {
                TextButton(onClick = { showRestoreConfirm = false; onRestore() }) { Text(stringResource(R.string.restore_original)) }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    pendingMaintenance?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingMaintenance = null },
            title = { Text(stringResource(R.string.confirm_maintenance_title)) },
            text = { Text(stringResource(action.warningResource())) },
            confirmButton = {
                TextButton(onClick = { pendingMaintenance = null; onRunMaintenance(action) }) { Text(stringResource(R.string.run_now)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingMaintenance = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun TuningCategoryCard(
    icon: ImageVector,
    title: Int,
    description: Int,
    onClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(title), fontWeight = FontWeight.SemiBold)
                Text(stringResource(description), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Filled.ArrowForwardIos, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun tuningCategoryTitleResource(category: String): Int = when (category) {
    "profiles" -> R.string.tuning_category_profiles
    "animations" -> R.string.tuning_category_animations
    "display" -> R.string.tuning_category_display
    "background" -> R.string.tuning_category_background
    "advanced" -> R.string.tuning_category_advanced
    "maintenance" -> R.string.tuning_category_maintenance
    "smart" -> R.string.tuning_category_smart
    else -> R.string.tuning_profiles
}

private fun tuningCategoryDescriptionResource(category: String): Int = when (category) {
    "profiles" -> R.string.tuning_category_profiles_description
    "animations" -> R.string.tuning_category_animations_description
    "display" -> R.string.tuning_category_display_description
    "background" -> R.string.tuning_category_background_description
    "advanced" -> R.string.tuning_category_advanced_description
    "maintenance" -> R.string.tuning_category_maintenance_description
    "smart" -> R.string.tuning_category_smart_description
    else -> R.string.tuning_intro
}

private fun displaySettingValue(value: String, context: Context): String = when (value) {
    "__NULL__" -> context.getString(R.string.refresh_rate_system_default)
    "1" -> context.getString(R.string.enable) + " (1)"
    "0" -> context.getString(R.string.disable) + " (0)"
    else -> value
}

private fun TuningToggle.titleResource(): Int = when (this) {
    TuningToggle.WINDOW_BLURS -> R.string.tweak_window_blur_title
    TuningToggle.MOBILE_DATA_ALWAYS_ON -> R.string.tweak_mobile_data_title
    TuningToggle.WIFI_SCAN_ALWAYS_ENABLED -> R.string.tweak_wifi_scan_title
    TuningToggle.BLE_SCAN_ALWAYS_ENABLED -> R.string.tweak_ble_scan_title
    TuningToggle.HIGH_CONTRAST_TEXT -> R.string.tweak_contrast_title
    TuningToggle.DISABLE_HW_OVERLAYS -> R.string.tweak_hw_overlays_title
    TuningToggle.ALWAYS_FINISH_ACTIVITIES -> R.string.tweak_always_finish_title
}

private fun TuningToggle.descriptionResource(): Int = when (this) {
    TuningToggle.WINDOW_BLURS -> R.string.tweak_window_blur_description
    TuningToggle.MOBILE_DATA_ALWAYS_ON -> R.string.tweak_mobile_data_description
    TuningToggle.WIFI_SCAN_ALWAYS_ENABLED -> R.string.tweak_wifi_scan_description
    TuningToggle.BLE_SCAN_ALWAYS_ENABLED -> R.string.tweak_ble_scan_description
    TuningToggle.HIGH_CONTRAST_TEXT -> R.string.tweak_contrast_description
    TuningToggle.DISABLE_HW_OVERLAYS -> R.string.tweak_hw_overlays_description
    TuningToggle.ALWAYS_FINISH_ACTIVITIES -> R.string.tweak_always_finish_description
}

private fun TuningToggle.isRisky(): Boolean =
    this == TuningToggle.DISABLE_HW_OVERLAYS || this == TuningToggle.ALWAYS_FINISH_ACTIVITIES

private fun TuningToggle.warningResource(): Int = when (this) {
    TuningToggle.DISABLE_HW_OVERLAYS -> R.string.confirm_hw_overlays
    TuningToggle.ALWAYS_FINISH_ACTIVITIES -> R.string.confirm_always_finish_activities
    else -> R.string.experimental_tweaks_note
}

private fun MaintenanceAction.titleResource(): Int = when (this) {
    MaintenanceAction.TRIM_CACHES -> R.string.maintenance_trim_caches
    MaintenanceAction.STORAGE_IDLE_MAINTENANCE -> R.string.maintenance_storage
    MaintenanceAction.BACKGROUND_DEXOPT -> R.string.maintenance_dexopt
}

private fun MaintenanceAction.warningResource(): Int = when (this) {
    MaintenanceAction.TRIM_CACHES -> R.string.confirm_trim_caches
    MaintenanceAction.STORAGE_IDLE_MAINTENANCE -> R.string.confirm_storage_maintenance
    MaintenanceAction.BACKGROUND_DEXOPT -> R.string.confirm_dexopt
}

private fun TuningProfile.titleResource(): Int = when (this) {
    TuningProfile.BALANCED -> R.string.profile_balanced
    TuningProfile.BATTERY -> R.string.profile_battery
    TuningProfile.PERFORMANCE -> R.string.profile_performance
}

private fun TuningProfile.descriptionResource(): Int = when (this) {
    TuningProfile.BALANCED -> R.string.profile_balanced_description
    TuningProfile.BATTERY -> R.string.profile_battery_description
    TuningProfile.PERFORMANCE -> R.string.profile_performance_description
}

private fun profileTitleResource(profile: String): Int = when (profile) {
    TuningProfile.BALANCED.preferenceValue -> R.string.profile_balanced
    TuningProfile.BATTERY.preferenceValue -> R.string.profile_battery
    TuningProfile.PERFORMANCE.preferenceValue -> R.string.profile_performance
    else -> R.string.profile_custom
}

@Composable
private fun DeviceDetail(label: Int, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(label),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}


@Composable
private fun SettingsScreen(
    modifier: Modifier = Modifier,
    language: AppLanguage,
    themeMode: ThemeMode,
    accentPalette: AccentPalette,
    customPalette: com.d1spell.androvanta.ui.CustomPaletteHex,
    updateStatus: GithubAppUpdateStatus?,
    isCheckingForUpdates: Boolean,
    isDownloadingUpdate: Boolean,
    downloadProgress: Int,
    hasDownloadedUpdate: Boolean,
    installPermissionNeeded: Boolean,
    updateActionError: String?,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onLanguageChanged: (AppLanguage) -> Unit,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onAccentPaletteChanged: (AccentPalette) -> Unit,
    onCustomPaletteChanged: (com.d1spell.androvanta.ui.CustomPaletteHex) -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.settings_intro), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }

        SettingsSection(
            title = stringResource(R.string.language_title),
            description = stringResource(R.string.language_description)
        ) {
            SettingsChoice(stringResource(R.string.language_system), language == AppLanguage.SYSTEM) { onLanguageChanged(AppLanguage.SYSTEM) }
            SettingsChoice(stringResource(R.string.language_english), language == AppLanguage.ENGLISH) { onLanguageChanged(AppLanguage.ENGLISH) }
            SettingsChoice(stringResource(R.string.language_russian), language == AppLanguage.RUSSIAN) { onLanguageChanged(AppLanguage.RUSSIAN) }
        }
        Text(stringResource(R.string.language_restart_note), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)

        SettingsSection(
            title = stringResource(R.string.theme_title),
            description = stringResource(R.string.theme_description)
        ) {
            SettingsChoice(stringResource(R.string.theme_system), themeMode == ThemeMode.SYSTEM) { onThemeModeChanged(ThemeMode.SYSTEM) }
            SettingsChoice(stringResource(R.string.theme_light), themeMode == ThemeMode.LIGHT) { onThemeModeChanged(ThemeMode.LIGHT) }
            SettingsChoice(stringResource(R.string.theme_dark), themeMode == ThemeMode.DARK) { onThemeModeChanged(ThemeMode.DARK) }
            SettingsChoice(stringResource(R.string.theme_amoled), themeMode == ThemeMode.AMOLED) { onThemeModeChanged(ThemeMode.AMOLED) }
        }

        SettingsSection(
            title = stringResource(R.string.colors_title),
            description = stringResource(R.string.colors_description)
        ) {
            SettingsChoice(stringResource(R.string.colors_androvanta), accentPalette == AccentPalette.ANDROVANTA) { onAccentPaletteChanged(AccentPalette.ANDROVANTA) }
            SettingsChoice(stringResource(R.string.colors_colorful), accentPalette == AccentPalette.COLORFUL) { onAccentPaletteChanged(AccentPalette.COLORFUL) }
            SettingsChoice(stringResource(R.string.colors_material_you), accentPalette == AccentPalette.MATERIAL_YOU) { onAccentPaletteChanged(AccentPalette.MATERIAL_YOU) }
            SettingsChoice(stringResource(R.string.colors_custom), accentPalette == AccentPalette.CUSTOM) { onAccentPaletteChanged(AccentPalette.CUSTOM) }
        }

        if (accentPalette == AccentPalette.CUSTOM) {
            CustomPaletteEditor(
                palette = customPalette,
                onApply = onCustomPaletteChanged
            )
        }

        if (accentPalette == AccentPalette.MATERIAL_YOU && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            Text(stringResource(R.string.material_you_unavailable), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    stringResource(R.string.app_updates_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(R.string.app_updates_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                when (val status = updateStatus) {
                    null -> Text(
                        stringResource(
                            if (isCheckingForUpdates) R.string.checking_for_updates
                            else R.string.app_update_not_checked
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                    is GithubAppUpdateStatus.UpToDate -> Text(
                        stringResource(R.string.app_up_to_date, status.latestTagName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    is GithubAppUpdateStatus.Available -> Text(
                        stringResource(R.string.app_update_available, status.update.tagName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    is GithubAppUpdateStatus.Failed -> Text(
                        stringResource(R.string.app_update_check_failed, status.message),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (isCheckingForUpdates) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.checking_for_updates), style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedButton(
                    onClick = onCheckForUpdates,
                    enabled = !isCheckingForUpdates && !isDownloadingUpdate,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.check_for_updates))
                }
                if (updateStatus is GithubAppUpdateStatus.Available && !hasDownloadedUpdate && !isDownloadingUpdate) {
                    Button(onClick = onDownloadUpdate, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.download_update))
                    }
                }
                if (isDownloadingUpdate) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            stringResource(R.string.downloading_update, downloadProgress),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                if (hasDownloadedUpdate && !isDownloadingUpdate) {
                    Text(
                        stringResource(R.string.update_download_ready),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Button(onClick = onInstallUpdate, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.install_downloaded_update))
                    }
                }
                if (installPermissionNeeded) {
                    Text(
                        stringResource(R.string.update_unknown_sources_required),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                updateActionError?.let { error ->
                    Text(
                        stringResource(R.string.update_action_failed, error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        HorizontalDivider()
        Text(stringResource(R.string.settings_footer), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.settings_legal_notice), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/D1spell-tech/androvanta/blob/main/LICENSE")))
            }
        }) {
            Text(stringResource(R.string.open_license))
        }
    }
}

@Composable
private fun CustomPaletteEditor(
    palette: com.d1spell.androvanta.ui.CustomPaletteHex,
    onApply: (com.d1spell.androvanta.ui.CustomPaletteHex) -> Unit
) {
    var showEditor by remember { mutableStateOf(false) }
    var selectedField by remember { mutableStateOf("primary") }
    var draft by remember(palette) { mutableStateOf(palette) }
    fun valueFor(field: String, value: com.d1spell.androvanta.ui.CustomPaletteHex): String = when (field) {
        "primary" -> value.primary
        "secondary" -> value.secondary
        "tertiary" -> value.tertiary
        "background" -> value.background
        else -> value.surface
    }
    var hex by remember(selectedField, draft) { mutableStateOf(valueFor(selectedField, draft)) }
    val fields = listOf(
        "primary" to R.string.hex_primary,
        "secondary" to R.string.hex_secondary,
        "tertiary" to R.string.hex_tertiary,
        "background" to R.string.hex_background,
        "surface" to R.string.hex_surface
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.custom_palette_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.custom_palette_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = { showEditor = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.edit_custom_palette))
        }
    }
    if (showEditor) {
        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(stringResource(R.string.custom_palette_title)) },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    fields.forEach { (field, label) ->
                        val colorHex = valueFor(field, draft)
                        val swatch = runCatching {
                            androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(colorHex))
                        }.getOrDefault(MaterialTheme.colorScheme.surfaceVariant)
                        Card(
                            onClick = { selectedField = field; hex = colorHex },
                            colors = CardDefaults.cardColors(
                                containerColor = if (selectedField == field) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                Modifier.padding(10.dp).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(Modifier.size(34.dp), color = swatch, shape = MaterialTheme.shapes.small) {}
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
                                    Text(colorHex.uppercase(), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                    Text(stringResource(R.string.hex_selected_field, stringResource(fields.first { it.first == selectedField }.second)),
                        style = MaterialTheme.typography.labelMedium)
                    OutlinedTextField(
                        value = hex,
                        onValueChange = { hex = it },
                        label = { Text(stringResource(R.string.hex_value)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val valid = hex.matches(Regex("^#[0-9A-Fa-f]{6}$"))
                    if (valid) {
                        val preview = androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(hex))
                        Surface(Modifier.fillMaxWidth().heightIn(min = 44.dp), color = preview, shape = MaterialTheme.shapes.medium) {
                            Text(hex.uppercase(), Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurface)
                        }
                    } else {
                        Text(stringResource(R.string.hex_invalid), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            draft = when (selectedField) {
                                "primary" -> draft.copy(primary = hex.uppercase())
                                "secondary" -> draft.copy(secondary = hex.uppercase())
                                "tertiary" -> draft.copy(tertiary = hex.uppercase())
                                "background" -> draft.copy(background = hex.uppercase())
                                else -> draft.copy(surface = hex.uppercase())
                            }
                        },
                        enabled = valid,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.set_selected_color)) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (draft.isValid()) {
                        onApply(draft)
                        showEditor = false
                    }
                }) { Text(stringResource(R.string.apply_custom_palette)) }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    description: String,
    choices: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            choices()
        }
    }
}

@Composable
private fun SettingsChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) }
    )
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SectionHeader(resource: Int) {
    Text(
        stringResource(resource).uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun RootStatusPill(result: RootProbeResult) {
    val (labelResource, color) = when (result) {
        RootProbeResult.NotChecked -> R.string.root_not_checked_short to MaterialTheme.colorScheme.surfaceVariant
        RootProbeResult.Checking -> R.string.root_checking_short to MaterialTheme.colorScheme.secondaryContainer
        RootProbeResult.Granted -> R.string.root_granted_short to MaterialTheme.colorScheme.tertiaryContainer
        RootProbeResult.Denied -> R.string.root_denied_short to MaterialTheme.colorScheme.surfaceVariant
        is RootProbeResult.Failed -> R.string.root_unavailable_short to MaterialTheme.colorScheme.errorContainer
    }
    Surface(color = color, shape = MaterialTheme.shapes.small) {
        Text(
            stringResource(labelResource),
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun ClassificationPill(classification: PackageClass) {
    val (labelResource, color) = when (classification) {
        PackageClass.PROTECTED -> R.string.classification_protected to MaterialTheme.colorScheme.errorContainer
        PackageClass.SYSTEM -> R.string.classification_system to MaterialTheme.colorScheme.secondaryContainer
        PackageClass.USER -> R.string.classification_user to MaterialTheme.colorScheme.surfaceVariant
    }
    Surface(color = color, shape = MaterialTheme.shapes.small) {
        Text(
            stringResource(labelResource),
            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun rootStatusText(result: RootProbeResult): String = stringResource(
    when (result) {
        RootProbeResult.NotChecked -> R.string.root_not_checked
        RootProbeResult.Checking -> R.string.root_checking
        RootProbeResult.Granted -> R.string.root_granted_description
        RootProbeResult.Denied -> R.string.root_denied_description
        is RootProbeResult.Failed -> R.string.root_failed_description
    }
)
