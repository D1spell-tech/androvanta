package com.d1spell.androvanta

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.d1spell.androvanta.core.InstalledApp
import com.d1spell.androvanta.core.PackageClass
import com.d1spell.androvanta.core.PackageInventory
import com.d1spell.androvanta.core.RootAccess
import com.d1spell.androvanta.core.RootProbeResult
import com.d1spell.androvanta.ui.AndroVantaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Destination(val title: String, val marker: String) {
    OVERVIEW("Overview", "OV"),
    PACKAGES("Packages", "PK"),
    TUNING("Tuning", "TN"),
    HISTORY("History", "HI")
}

private enum class PackageFilter(val label: String) {
    ALL("All"), USER("User"), SYSTEM("System"), PROTECTED("Protected")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AndroVantaTheme {
                AndroVantaApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AndroVantaApp() {
    val context = LocalContext.current
    val inventory = remember { PackageInventory(context) }
    val scope = rememberCoroutineScope()

    var destination by rememberSaveable { mutableStateOf(Destination.OVERVIEW.name) }
    var rootState by remember { mutableStateOf<RootProbeResult>(RootProbeResult.NotChecked) }
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }

    fun scanPackages() {
        scope.launch {
            isScanning = true
            scanError = null
            try {
                apps = inventory.scan()
            } catch (e: Exception) {
                scanError = e.message ?: "Package inventory could not be read."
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

    LaunchedEffect(Unit) {
        scanPackages()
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
                            "Android system toolkit · 0.1.0",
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
                            Surface(
                                color = if (selectedDestination == item) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    Color.Transparent
                                },
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    item.marker,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        label = { Text(item.title) }
                    )
                }
            }
        }
    ) { insets ->
        when (selectedDestination) {
            Destination.OVERVIEW -> OverviewScreen(
                modifier = Modifier.padding(insets),
                rootState = rootState,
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
            Destination.TUNING -> TuningScreen(Modifier.padding(insets))
            Destination.HISTORY -> HistoryScreen(Modifier.padding(insets))
        }
    }
}

@Composable
private fun OverviewScreen(
    modifier: Modifier = Modifier,
    rootState: RootProbeResult,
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
                Text("DEVICE SNAPSHOT", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(
                    "\${Build.MANUFACTURER} \${Build.MODEL}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "\${Build.VERSION.RELEASE} · API \${Build.VERSION.SDK_INT} · \${Build.DEVICE}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Packages", appCount.toString(), Modifier.weight(1f))
                    MetricTile("Android", Build.VERSION.RELEASE, Modifier.weight(1f))
                }
            }
        }

        SectionHeader("Access")
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Root shell", fontWeight = FontWeight.SemiBold)
                        Text(
                            rootStatusText(rootState),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    RootStatusPill(rootState)
                }
                if (rootState is RootProbeResult.Failed) {
                    Text(rootState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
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
                    Text(if (rootState is RootProbeResult.Checking) "Checking…" else "Check root access")
                }
                Text(
                    "The app only checks for UID 0. No root changes are made in this build.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SectionHeader("Quick access")
        Card(modifier = Modifier.fillMaxWidth(), onClick = onOpenPackages) {
            Row(
                Modifier.padding(16.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Package inventory", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Search installed apps and inspect their system status.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text("Open  →", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        }
        Card(modifier = Modifier.fillMaxWidth(), onClick = onScan) {
            Row(
                Modifier.padding(16.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Refresh inventory", fontWeight = FontWeight.SemiBold)
                    Text(
                        if (isScanning) "Scanning package manager…" else "Refresh the read-only app list.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text("↻", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
            }
        }

        SectionHeader("Current build")
        Text(
            "AndroVanta 0.1.0 is a foundation release. Package inventory and root detection are read-only. " +
                "Kernel tuning, package changes, systemless removal and restore will be enabled only after " +
                "the shared plan / verify / rollback engine is implemented.",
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
    error: String?,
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
            label = { Text("Search name or package ID") },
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
                    label = { Text(item.label) }
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "\${filteredApps.size} packages",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (isScanning) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Button(onClick = onScan) { Text("Rescan") }
            }
        }
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
        }
        if (filteredApps.isEmpty() && !isScanning) {
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("No matching packages", fontWeight = FontWeight.SemiBold)
                Text("Try another search or filter.", color = MaterialTheme.colorScheme.onSurfaceVariant)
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

@Composable
private fun PackageRow(app: InstalledApp) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
            Text(
                (if (app.enabled) "Enabled" else "Disabled") +
                    if (app.isSystem) " · system package" else " · user-installed",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TuningScreen(modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Tuning profiles", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            "Profiles are being designed around detected capabilities, not a one-size-fits-all list of sysfs writes.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        listOf(
            "Balanced" to "Prioritise stability and predictable responsiveness.",
            "Battery" to "Reduce avoidable background work without breaking notifications.",
            "Performance" to "Tune only supported, measurable bottlenecks."
        ).forEach { (name, description) ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        AssistChip(onClick = {}, enabled = false, label = { Text("Planned") })
                    }
                    Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "Safety rule: AndroVanta will not modify thermal limits, voltage tables, overclock controls, " +
                    "or paths owned by the active Power HAL. A profile must probe, snapshot, apply and verify each change.",
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun HistoryScreen(modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Change history", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(
            "No changes have been applied by this build.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                "The shared engine will record the original state, result, verification status and rollback action " +
                    "for every change. Until that is available, this app remains read-only.",
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun RootStatusPill(result: RootProbeResult) {
    val (label, color) = when (result) {
        RootProbeResult.NotChecked -> "Not checked" to MaterialTheme.colorScheme.surfaceVariant
        RootProbeResult.Checking -> "Checking" to MaterialTheme.colorScheme.secondaryContainer
        RootProbeResult.Granted -> "Root granted" to Color(0xFF174B40)
        RootProbeResult.Denied -> "No root" to MaterialTheme.colorScheme.surfaceVariant
        is RootProbeResult.Failed -> "Unavailable" to MaterialTheme.colorScheme.errorContainer
    }
    Surface(color = color, shape = MaterialTheme.shapes.small) {
        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ClassificationPill(classification: PackageClass) {
    val color = when (classification) {
        PackageClass.PROTECTED -> MaterialTheme.colorScheme.errorContainer
        PackageClass.SYSTEM -> MaterialTheme.colorScheme.secondaryContainer
        PackageClass.USER -> MaterialTheme.colorScheme.surfaceVariant
    }
    Surface(color = color, shape = MaterialTheme.shapes.small) {
        Text(
            classification.label,
            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall
        )
    }
}

private fun rootStatusText(result: RootProbeResult): String = when (result) {
    RootProbeResult.NotChecked -> "Root manager has not been queried."
    RootProbeResult.Checking -> "Waiting for the root manager response."
    RootProbeResult.Granted -> "The root manager granted UID 0."
    RootProbeResult.Denied -> "No root grant was returned."
    is RootProbeResult.Failed -> "The check did not complete."
}
