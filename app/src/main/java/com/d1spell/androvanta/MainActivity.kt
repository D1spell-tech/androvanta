package com.d1spell.androvanta

import android.app.Activity
import android.content.Context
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import com.d1spell.androvanta.core.DeviceIdentity
import com.d1spell.androvanta.core.InstalledApp
import com.d1spell.androvanta.core.PackageClass
import com.d1spell.androvanta.core.PackageInventory
import com.d1spell.androvanta.core.RootAccess
import com.d1spell.androvanta.core.RootProbeResult
import com.d1spell.androvanta.core.SavedTuningState
import com.d1spell.androvanta.core.TuningEngine
import com.d1spell.androvanta.core.TuningOperationResult
import com.d1spell.androvanta.core.TuningProfile
import com.d1spell.androvanta.core.TuningResultCode
import com.d1spell.androvanta.ui.AccentPalette
import com.d1spell.androvanta.ui.AndroVantaTheme
import com.d1spell.androvanta.ui.AppLanguage
import com.d1spell.androvanta.ui.AppPreferences
import com.d1spell.androvanta.ui.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class Destination {
    OVERVIEW,
    PACKAGES,
    TUNING,
    HISTORY,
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

            AndroVantaTheme(
                themeMode = themeMode,
                accentPalette = accentPalette
            ) {
                AndroVantaApp(
                    themeMode = themeMode,
                    accentPalette = accentPalette,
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
    onThemeModeChanged: (ThemeMode) -> Unit,
    onAccentPaletteChanged: (AccentPalette) -> Unit,
    onLanguageChanged: (AppLanguage) -> Unit
) {
    val context = LocalContext.current
    val inventory = remember { PackageInventory(context) }
    val scope = rememberCoroutineScope()

    var destination by rememberSaveable { mutableStateOf(Destination.OVERVIEW.name) }
    var rootState by remember { mutableStateOf<RootProbeResult>(RootProbeResult.NotChecked) }
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<Int?>(null) }
    var deviceIdentity by remember {
        mutableStateOf(DeviceIdentity("${Build.MANUFACTURER} ${Build.MODEL}", Build.MODEL, Build.DEVICE))
    }
    var tuningState by remember { mutableStateOf(TuningEngine.savedState(context)) }
    var tuningResult by remember { mutableStateOf<TuningOperationResult?>(null) }
    var isTuningBusy by remember { mutableStateOf(false) }

    fun scanPackages() {
        scope.launch {
            isScanning = true
            scanError = null
            try {
                apps = inventory.scan()
            } catch (_: Exception) {
                scanError = R.string.package_scan_failed
            } finally {
                isScanning = false
            }
        }
    }

    fun checkRoot() {
        scope.launch {
            rootState = RootProbeResult.Checking
            rootState = withContext(Dispatchers.IO) { RootAccess.probe() }
        }
    }

    fun runTuning(action: () -> TuningOperationResult) {
        if (isTuningBusy) return
        scope.launch {
            isTuningBusy = true
            tuningResult = null
            val result = withContext(Dispatchers.IO) {
                try {
                    action()
                } catch (error: Exception) {
                    TuningOperationResult(
                        TuningResultCode.APPLY_FAILED,
                        error.message ?: "Unexpected tuning error."
                    )
                }
            }
            tuningResult = result
            tuningState = TuningEngine.savedState(context)
            isTuningBusy = false
        }
    }

    LaunchedEffect(Unit) {
        scanPackages()
        deviceIdentity = withContext(Dispatchers.IO) { DeviceIdentity.read() }
    }

    val selectedDestination = Destination.entries.firstOrNull { it.name == destination }
        ?: Destination.OVERVIEW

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
                Destination.entries.forEach { item ->
                    NavigationBarItem(
                        selected = selectedDestination == item,
                        onClick = { destination = item.name },
                        icon = {
                            Icon(
                                imageVector = when (item) {
                                    Destination.OVERVIEW -> Icons.Filled.Home
                                    Destination.PACKAGES -> Icons.Filled.Apps
                                    Destination.TUNING -> Icons.Filled.Tune
                                    Destination.HISTORY -> Icons.Filled.History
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
                rootState = rootState,
                deviceIdentity = deviceIdentity,
                appCount = apps.size,
                isScanning = isScanning,
                onCheckRoot = ::checkRoot,
                onScan = ::scanPackages,
                onOpenPackages = { destination = Destination.PACKAGES.name }
            )
            Destination.PACKAGES -> PackagesScreen(
                modifier = Modifier.padding(insets),
                apps = apps,
                isScanning = isScanning,
                error = scanError,
                onScan = ::scanPackages
            )
            Destination.TUNING -> TuningScreen(
                modifier = Modifier.padding(insets),
                state = tuningState,
                result = tuningResult,
                isBusy = isTuningBusy,
                onApplyProfile = { profile -> runTuning { TuningEngine.applyProfile(context, profile) } },
                onSetAnimationScale = { scale -> runTuning { TuningEngine.setAnimationScale(context, scale) } },
                onSetBatterySaver = { enabled -> runTuning { TuningEngine.setBatterySaver(context, enabled) } },
                onRestore = { runTuning { TuningEngine.restore(context) } }
            )
            Destination.HISTORY -> HistoryScreen(
                modifier = Modifier.padding(insets),
                state = tuningState
            )
            Destination.SETTINGS -> SettingsScreen(
                modifier = Modifier.padding(insets),
                language = AppPreferences.language(context),
                themeMode = themeMode,
                accentPalette = accentPalette,
                onLanguageChanged = onLanguageChanged,
                onThemeModeChanged = onThemeModeChanged,
                onAccentPaletteChanged = onAccentPaletteChanged
            )
        }
    }
}

private fun Destination.titleResource(): Int = when (this) {
    Destination.OVERVIEW -> R.string.nav_overview
    Destination.PACKAGES -> R.string.nav_packages
    Destination.TUNING -> R.string.nav_tuning
    Destination.HISTORY -> R.string.nav_history
    Destination.SETTINGS -> R.string.nav_settings
}

@Composable
private fun OverviewScreen(
    modifier: Modifier = Modifier,
    rootState: RootProbeResult,
    deviceIdentity: DeviceIdentity,
    appCount: Int,
    isScanning: Boolean,
    onCheckRoot: () -> Unit,
    onScan: () -> Unit,
    onOpenPackages: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.device_snapshot),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    deviceIdentity.displayName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                DeviceDetail(R.string.device_model, deviceIdentity.model)
                DeviceDetail(R.string.device_codename, deviceIdentity.codename)
                DeviceDetail(R.string.android_version, Build.VERSION.RELEASE)
                DeviceDetail(R.string.sdk_version, Build.VERSION.SDK_INT.toString())
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        stringResource(R.string.metric_packages),
                        appCount.toString(),
                        Modifier.weight(1f)
                    )
                    MetricTile(
                        stringResource(R.string.metric_android),
                        Build.VERSION.RELEASE,
                        Modifier.weight(1f)
                    )
                }
            }
        }

        SectionHeader(R.string.access)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.root_shell), fontWeight = FontWeight.SemiBold)
                        Text(
                            rootStatusText(rootState),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    RootStatusPill(rootState)
                }
                Button(
                    onClick = onCheckRoot,
                    enabled = rootState !is RootProbeResult.Checking,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (rootState is RootProbeResult.Checking) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.size(8.dp))
                    }
                    Text(
                        stringResource(
                            if (rootState is RootProbeResult.Checking) {
                                R.string.checking_root
                            } else {
                                R.string.check_root
                            }
                        )
                    )
                }
                Text(
                    stringResource(R.string.root_read_only_note),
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
                    Text(
                        stringResource(R.string.package_inventory_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    stringResource(R.string.open),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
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
                        stringResource(
                            if (isScanning) R.string.scanning_inventory
                            else R.string.refresh_inventory_description
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text("↻", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
            }
        }

        SectionHeader(R.string.current_build)
        Text(
            stringResource(R.string.current_build_description, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PackagesScreen(
    modifier: Modifier = Modifier,
    apps: List<InstalledApp>,
    isScanning: Boolean,
    error: Int?,
    onScan: () -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(PackageFilter.ALL.name) }
    val selectedFilter = PackageFilter.entries.firstOrNull { it.name == filter } ?: PackageFilter.ALL

    val filteredApps = remember(apps, search, selectedFilter) {
        apps.filter { app ->
            val matchesSearch = search.isBlank() ||
                app.label.contains(search, ignoreCase = true) ||
                app.packageName.contains(search, ignoreCase = true)
            val matchesFilter = when (selectedFilter) {
                PackageFilter.ALL -> true
                PackageFilter.USER -> app.classification == PackageClass.USER
                PackageFilter.SYSTEM -> app.classification == PackageClass.SYSTEM
                PackageFilter.PROTECTED -> app.classification == PackageClass.PROTECTED
            }
            matchesSearch && matchesFilter
        }
    }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text(stringResource(R.string.search_packages_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PackageFilter.entries.forEach { item ->
                FilterChip(
                    selected = selectedFilter == item,
                    onClick = { filter = item.name },
                    label = { Text(stringResource(item.labelResource())) }
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                pluralStringResource(R.plurals.packages_count, filteredApps.size, filteredApps.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (isScanning) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Button(onClick = onScan) { Text(stringResource(R.string.rescan)) }
            }
        }
        if (error != null) {
            Text(stringResource(error), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
        }
        if (filteredApps.isEmpty() && !isScanning) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(stringResource(R.string.no_matching_packages), fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.try_another_search),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    PackageRow(app)
                }
            }
        }
    }
}

private fun PackageFilter.labelResource(): Int = when (this) {
    PackageFilter.ALL -> R.string.filter_all
    PackageFilter.USER -> R.string.filter_user
    PackageFilter.SYSTEM -> R.string.filter_system
    PackageFilter.PROTECTED -> R.string.filter_protected
}

@Composable
private fun PackageRow(app: InstalledApp) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    app.label,
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                ClassificationPill(app.classification)
            }
            Text(
                app.packageName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val stateResource = when {
                app.isSystem && app.enabled -> R.string.package_enabled_system
                app.isSystem -> R.string.package_disabled_system
                app.enabled -> R.string.package_enabled_user
                else -> R.string.package_disabled_user
            }
            Text(
                stringResource(stateResource),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TuningScreen(
    modifier: Modifier = Modifier,
    state: SavedTuningState,
    result: TuningOperationResult?,
    isBusy: Boolean,
    onApplyProfile: (TuningProfile) -> Unit,
    onSetAnimationScale: (String) -> Unit,
    onSetBatterySaver: (Boolean) -> Unit,
    onRestore: () -> Unit
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            stringResource(R.string.tuning_profiles),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            stringResource(R.string.tuning_intro),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (state.activeProfile != null) {
            AssistChip(
                onClick = {},
                enabled = false,
                label = {
                    Text(
                        stringResource(
                            R.string.active_profile,
                            stringResource(profileTitleResource(state.activeProfile))
                        )
                    )
                }
            )
        }

        TuningProfile.entries.forEach { profile ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(profile.titleResource()),
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.SemiBold
                        )
                        if (state.activeProfile == profile.preferenceValue) {
                            AssistChip(
                                onClick = {},
                                enabled = false,
                                label = { Text(stringResource(R.string.profile_active)) }
                            )
                        }
                    }
                    Text(
                        stringResource(profile.descriptionResource()),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = { onApplyProfile(profile) },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.apply_profile))
                    }
                }
            }
        }

        SectionHeader(R.string.individual_tweaks)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stringResource(R.string.tweak_animations_title),
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(R.string.tweak_animations_description),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSetAnimationScale("1.0") },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.animation_scale_1x)) }
                    Button(
                        onClick = { onSetAnimationScale("0.5") },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.animation_scale_half)) }
                    Button(
                        onClick = { onSetAnimationScale("0.0") },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.animation_scale_off)) }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stringResource(R.string.tweak_battery_saver_title),
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(R.string.tweak_battery_saver_description),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSetBatterySaver(true) },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.enable_battery_saver)) }
                    Button(
                        onClick = { onSetBatterySaver(false) },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.disable_battery_saver)) }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stringResource(R.string.restore_original_settings),
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(R.string.restore_original_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onRestore,
                    enabled = state.canRestore && !isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.restore_original))
                }
            }
        }

        if (isBusy) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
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
                TuningResultCode.APPLY_FAILED -> R.string.tuning_result_apply_failed
                TuningResultCode.VERIFY_FAILED -> R.string.tuning_result_verify_failed
                TuningResultCode.ROLLBACK_FAILED -> R.string.tuning_result_rollback_failed
                TuningResultCode.STORAGE_FAILED -> R.string.tuning_result_storage_failed
            }
            Text(
                buildString {
                    append(stringResource(resultResource))
                    result.detail?.takeIf { it.isNotBlank() }?.let {
                        append("\n")
                        append(it)
                    }
                },
                color = if (result.succeeded) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                stringResource(R.string.tuning_safety_note),
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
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

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            stringResource(R.string.tuning_profiles),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            stringResource(R.string.tuning_intro),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val profiles = listOf(
            R.string.profile_balanced to R.string.profile_balanced_description,
            R.string.profile_battery to R.string.profile_battery_description,
            R.string.profile_performance to R.string.profile_performance_description
        )
        profiles.forEach { (nameResource, descriptionResource) ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(nameResource),
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.SemiBold
                        )
                        AssistChip(
                            onClick = {},
                            enabled = false,
                            label = { Text(stringResource(R.string.planned)) }
                        )
                    }
                    Text(
                        stringResource(descriptionResource),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                stringResource(R.string.safety_rule),
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun HistoryScreen(
    modifier: Modifier = Modifier,
    state: SavedTuningState
) {
    Column(
        modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            stringResource(R.string.change_history),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        if (state.activeProfile == null && !state.canRestore) {
            Text(
                stringResource(R.string.no_changes_applied),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            if (state.activeProfile != null) {
                Text(
                    stringResource(
                        R.string.active_profile,
                        stringResource(profileTitleResource(state.activeProfile))
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (state.canRestore) {
                Text(
                    stringResource(R.string.restore_point_available),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.history_description),
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun SettingsScreen(
    modifier: Modifier = Modifier,
    language: AppLanguage,
    themeMode: ThemeMode,
    accentPalette: AccentPalette,
    onLanguageChanged: (AppLanguage) -> Unit,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onAccentPaletteChanged: (AccentPalette) -> Unit
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                stringResource(R.string.settings_intro),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        SettingsSection(
            title = stringResource(R.string.language_title),
            description = stringResource(R.string.language_description)
        ) {
            SettingsChoice(
                label = stringResource(R.string.language_system),
                selected = language == AppLanguage.SYSTEM,
                onClick = { onLanguageChanged(AppLanguage.SYSTEM) }
            )
            SettingsChoice(
                label = stringResource(R.string.language_english),
                selected = language == AppLanguage.ENGLISH,
                onClick = { onLanguageChanged(AppLanguage.ENGLISH) }
            )
            SettingsChoice(
                label = stringResource(R.string.language_russian),
                selected = language == AppLanguage.RUSSIAN,
                onClick = { onLanguageChanged(AppLanguage.RUSSIAN) }
            )
        }
        Text(
            stringResource(R.string.language_restart_note),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall
        )

        SettingsSection(
            title = stringResource(R.string.theme_title),
            description = stringResource(R.string.theme_description)
        ) {
            SettingsChoice(
                label = stringResource(R.string.theme_system),
                selected = themeMode == ThemeMode.SYSTEM,
                onClick = { onThemeModeChanged(ThemeMode.SYSTEM) }
            )
            SettingsChoice(
                label = stringResource(R.string.theme_light),
                selected = themeMode == ThemeMode.LIGHT,
                onClick = { onThemeModeChanged(ThemeMode.LIGHT) }
            )
            SettingsChoice(
                label = stringResource(R.string.theme_dark),
                selected = themeMode == ThemeMode.DARK,
                onClick = { onThemeModeChanged(ThemeMode.DARK) }
            )
            SettingsChoice(
                label = stringResource(R.string.theme_amoled),
                selected = themeMode == ThemeMode.AMOLED,
                onClick = { onThemeModeChanged(ThemeMode.AMOLED) }
            )
        }

        SettingsSection(
            title = stringResource(R.string.colors_title),
            description = stringResource(R.string.colors_description)
        ) {
            SettingsChoice(
                label = stringResource(R.string.colors_androvanta),
                selected = accentPalette == AccentPalette.ANDROVANTA,
                onClick = { onAccentPaletteChanged(AccentPalette.ANDROVANTA) }
            )
            SettingsChoice(
                label = stringResource(R.string.colors_colorful),
                selected = accentPalette == AccentPalette.COLORFUL,
                onClick = { onAccentPaletteChanged(AccentPalette.COLORFUL) }
            )
            SettingsChoice(
                label = stringResource(R.string.colors_material_you),
                selected = accentPalette == AccentPalette.MATERIAL_YOU,
                onClick = { onAccentPaletteChanged(AccentPalette.MATERIAL_YOU) }
            )
        }

        if (accentPalette == AccentPalette.MATERIAL_YOU && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            Text(
                stringResource(R.string.material_you_unavailable),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }

        HorizontalDivider()
        Text(
            stringResource(R.string.settings_footer),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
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
