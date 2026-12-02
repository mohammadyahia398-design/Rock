package com.rock.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.rock.app.core.AppCatalog
import com.rock.app.core.EmergencyAccess
import com.rock.app.core.InstalledApp
import com.rock.app.core.LockStore
import com.rock.app.core.Rock
import com.rock.app.guard.AccessibilityStatus
import com.rock.app.guard.GuardController
import com.rock.app.guard.PermissionHelper
import com.rock.app.ui.HoldToConfirmButton
import com.rock.app.ui.InkSwitch
import com.rock.app.ui.LockMeta
import com.rock.app.ui.RockTheme
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    private lateinit var catalog: AppCatalog
    private lateinit var locks: LockStore
    private var apps by mutableStateOf<List<InstalledApp>>(emptyList())
    private var permissions by mutableStateOf<List<PermissionItem>>(emptyList())
    private var emergencyRows by mutableStateOf<List<EmergencyRow>>(emptyList())
    private var emergencyLeft by mutableStateOf(EmergencyAccess.DAILY_LIMIT)
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (::catalog.isInitialized) refresh()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        catalog = AppCatalog(this)
        locks = Rock.locks(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        GuardController.sync(this)
        refresh()
        setContent {
            RockTheme {
                RockHome(
                    apps = apps,
                    permissions = permissions,
                    emergencyLeft = emergencyLeft,
                    emergencyRows = emergencyRows,
                    remainingOf = { pkg -> locks.remainingMillis(pkg) },
                    onSetLock = { pkg, minutes ->
                        locks.setLock(pkg, minutes * 60_000L)
                        LockMeta.saveTotal(this@MainActivity, pkg, minutes * 60_000L)
                        GuardController.sync(this@MainActivity)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::catalog.isInitialized) refresh()
    }

    private fun refresh() {
        apps = catalog.launchableApps()
        permissions = buildPermissions()
        val emergency = Rock.emergency(this)
        emergencyLeft = emergency.usesLeft()
        val format = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        emergencyRows = emergency.history(5).map {
            EmergencyRow(labelFor(it.packageName), format.format(Date(it.timeMillis)))
        }
    }

    @Suppress("DEPRECATION")
    private fun labelFor(pkg: String): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    private fun buildPermissions(): List<PermissionItem> {
        val autoLaunchDone = PermissionHelper.autoLaunchConfirmed(this)
        return listOf(
            PermissionItem(
                title = "Accessibility service",
                hint = "Detects when a locked app opens. Settings > Accessibility > Installed apps > Rock.",
                granted = AccessibilityStatus.isEnabled(this),
                action = "Open settings",
                onClick = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            ),
            PermissionItem(
                title = "Notifications",
                hint = "Needed for the persistent guard notification and the urgent alert.",
                granted = PermissionHelper.notificationsEnabled(this),
                action = "Open settings",
                onClick = { PermissionHelper.openNotificationSettings(this) }
            ),
            PermissionItem(
                title = "Battery: unrestricted",
                hint = "Choose Allow. On HONOR also: Settings > Battery > App launch > Rock > Manage manually, then enable all three switches.",
                granted = PermissionHelper.batteryUnrestricted(this),
                action = "Allow",
                onClick = { PermissionHelper.openBatterySettings(this) }
            ),
            PermissionItem(
                title = "Auto-launch",
                hint = "Lets Rock start after a restart. Android cannot verify this, so confirm it yourself.",
                granted = autoLaunchDone,
                action = "Open settings",
                onClick = { PermissionHelper.openAutoLaunchSettings(this) },
                secondaryLabel = if (autoLaunchDone) "Unmark" else "I did this",
                onSecondary = {
                    PermissionHelper.setAutoLaunchConfirmed(this, !autoLaunchDone)
                    refresh()
                }
            )
        )
    }
}

internal data class EmergencyRow(val appName: String, val whenText: String)

internal data class PermissionItem(
    val title: String,
    val hint: String,
    val granted: Boolean,
    val action: String,
    val onClick: () -> Unit,
    val secondaryLabel: String? = null,
    val onSecondary: () -> Unit = {}
)

private val DURATION_PRESETS = listOf(
    15L to "15 min",
    30L to "30 min",
    60L to "1 h",
    180L to "3 h",
    480L to "8 h",
    1440L to "1 day"
)

private fun formatMinutes(total: Long): String {
    val days = total / 1440
    val hours = (total % 1440) / 60
    val mins = total % 60
    val parts = buildList {
        if (days > 0) add(if (days == 1L) "1 day" else "$days days")
        if (hours > 0) add("$hours h")
        if (mins > 0) add("$mins min")
    }
    return parts.joinToString(" ").ifEmpty { "0 min" }
}

private fun formatRemaining(millis: Long): String =
    formatMinutes(((millis + 59_999L) / 60_000L).coerceAtLeast(1L))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RockHome(
    apps: List<InstalledApp>,
    permissions: List<PermissionItem>,
    emergencyLeft: Int,
    emergencyRows: List<EmergencyRow>,
    remainingOf: (String) -> Long,
    onSetLock: (String, Long) -> Unit
) {
    val selected = remember { mutableStateListOf<String>() }
    var presetMinutes by remember { mutableStateOf(60L) }
    var customMode by remember { mutableStateOf(false) }
    var customText by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }
    var version by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            tick++
        }
    }

    val minutes: Long? =
        if (customMode) customText.toLongOrNull()?.coerceIn(1L, 10080L) else presetMinutes
    val lockedCount = remember(tick, version, apps) {
        apps.count { remainingOf(it.packageName) > 0L }
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Rock", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Take back your time",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            AnimatedVisibility(
                visible = selected.isNotEmpty(),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(16.dp)
                    ) {
                        val count = selected.size
                        val noun = if (count == 1) "app" else "apps"
                        HoldToConfirmButton(
                            label = if (minutes == null) {
                                "Enter a duration"
                            } else {
                                "Hold to lock $count $noun · ${formatMinutes(minutes)}"
                            },
                            enabled = minutes != null,
                            onConfirmed = {
                                minutes?.let { m ->
                                    selected.toList().forEach { pkg -> onSetLock(pkg, m) }
                                    selected.clear()
                                    version++
                                }
                            }
                        )
                        Text(
                            "Hold for about a second so a stray tap never starts a lock.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        )
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = 8.dp,
                end = 16.dp,
                bottom = 24.dp + navBottom
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "summary") {
                SurfaceCard(container = MaterialTheme.colorScheme.primaryContainer) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(
                                when (lockedCount) {
                                    0 -> "No apps locked"
                                    1 -> "1 app locked"
                                    else -> "$lockedCount apps locked"
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                "Pick apps, choose a duration, then hold to lock.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
            item(key = "permissions") {
                PermissionsCard(permissions)
            }
            item(key = "duration") {
                SurfaceCard {
                    Column(Modifier.padding(16.dp)) {
                        Text("Lock duration", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DURATION_PRESETS.forEach { (m, label) ->
                                FilterChip(
                                    selected = !customMode && presetMinutes == m,
                                    onClick = {
                                        customMode = false
                                        presetMinutes = m
                                    },
                                    label = { Text(label) }
                                )
                            }
                            FilterChip(
                                selected = customMode,
                                onClick = { customMode = true },
                                label = { Text("Custom") }
                            )
                        }
                        AnimatedVisibility(visible = customMode) {
                            OutlinedTextField(
                                value = customText,
                                onValueChange = { customText = it.filter(Char::isDigit).take(5) },
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                                singleLine = true,
                                label = { Text("Minutes") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                supportingText = { Text("1 to 10,080 minutes (7 days)") }
                            )
                        }
                    }
                }
            }
            item(key = "apps-header") {
                Column {
                    Text("Your apps", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Turn on the apps you want to lock.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(apps, key = { it.packageName }) { app ->
                val pkg = app.packageName
                val remainingMs = remember(tick, version, pkg) { remainingOf(pkg) }
                val isLocked = remainingMs > 0L
                val isSelected = pkg in selected
                SurfaceCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .toggleable(
                                value = isLocked || isSelected,
                                enabled = !isLocked,
                                role = Role.Switch,
                                onValueChange = { on ->
                                    if (on) selected.add(pkg) else selected.remove(pkg)
                                }
                            )
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                app.label,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                when {
                                    isLocked -> "Locked · ${formatRemaining(remainingMs)} left"
                                    isSelected -> "Selected"
                                    else -> pkg
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        InkSwitch(
                            checked = isLocked || isSelected,
                            onCheckedChange = null,
                            enabled = !isLocked
                        )
                    }
                }
            }
            item(key = "emergency") {
                SurfaceCard {
                    Column(Modifier.padding(16.dp)) {
                        Text("Emergency access", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "$emergencyLeft of ${EmergencyAccess.DAILY_LIMIT} left in the last 24 hours. Each grant lasts 5 minutes, with 15 minutes between grants, opens only the app you chose, and is used only if the app opens.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (emergencyRows.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text("Recent uses", style = MaterialTheme.typography.titleSmall)
                            emergencyRows.forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        row.appName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        row.whenText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SurfaceCard(
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        content = content
    )
}

@Composable
private fun PermissionsCard(permissions: List<PermissionItem>) {
    val ready = permissions.count { it.granted }
    val total = permissions.size
    val allReady = total > 0 && ready == total
    var expanded by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (total == 0) 0f else ready.toFloat() / total,
        animationSpec = tween(400),
        label = "setup-progress"
    )

    SurfaceCard {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (allReady) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = if (allReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (allReady) "Setup complete" else "Finish setup",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "$ready of $total ready",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (allReady) {
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(if (expanded) "Hide" else "Review")
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            AnimatedVisibility(visible = !allReady || expanded) {
                Column {
                    permissions.forEach { p -> PermissionRow(p) }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(p: PermissionItem) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (p.granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (p.granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                p.title,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            Text(
                if (p.granted) "Ready" else "Needs attention",
                style = MaterialTheme.typography.labelMedium,
                color = if (p.granted) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                }
            )
        }
        if (!p.granted) {
            Text(
                p.hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 30.dp, top = 4.dp)
            )
        }
        if (!p.granted || p.secondaryLabel != null) {
            Row(
                modifier = Modifier.padding(start = 22.dp, top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!p.granted) {
                    Button(onClick = p.onClick) { Text(p.action) }
                }
                if (p.secondaryLabel != null) {
                    TextButton(onClick = p.onSecondary) { Text(p.secondaryLabel) }
                }
            }
        }
    }
}
