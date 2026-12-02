package com.rock.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.rock.app.core.AppCatalog
import com.rock.app.core.InstalledApp
import com.rock.app.core.LockStore
import com.rock.app.core.Rock
import com.rock.app.guard.AccessibilityStatus
import com.rock.app.guard.GuardController
import com.rock.app.guard.PermissionHelper

class MainActivity : ComponentActivity() {
    private lateinit var catalog: AppCatalog
    private lateinit var locks: LockStore
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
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
        render()
    }

    override fun onResume() {
        super.onResume()
        if (::catalog.isInitialized) render()
    }

    private fun render() {
        val apps = catalog.launchableApps()
        val activeLocks = locks.lockedPackages()
        val autoLaunchDone = PermissionHelper.autoLaunchConfirmed(this)
        val permissions = listOf(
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
                    render()
                }
            )
        )
        setContent {
            MaterialTheme {
                RockHome(
                    apps = apps,
                    initiallyLocked = activeLocks,
                    permissions = permissions,
                    onSetLock = { pkg, duration ->
                        locks.setLock(pkg, duration * 60_000L)
                        GuardController.sync(this)
                    }
                )
            }
        }
    }
}

private data class PermissionItem(
    val title: String,
    val hint: String,
    val granted: Boolean,
    val action: String,
    val onClick: () -> Unit,
    val secondaryLabel: String? = null,
    val onSecondary: () -> Unit = {}
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RockHome(
    apps: List<InstalledApp>,
    initiallyLocked: Set<String>,
    permissions: List<PermissionItem>,
    onSetLock: (String, Long) -> Unit
) {
    val locked = remember(initiallyLocked) { mutableStateListOf<String>().apply { addAll(initiallyLocked) } }
    var durationMinutes by remember { mutableStateOf("60") }
    val duration = durationMinutes.toLongOrNull()?.coerceIn(1L, 10080L)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("ROCK")
                        Text(
                            "Take back your time",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text("Focus Lock", style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.height(6.dp))
                        Text("Select the apps you want to block. Each selected app stays locked for the duration you set.")
                    }
                }
            }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Lock duration (minutes)", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = durationMinutes,
                            onValueChange = { durationMinutes = it.filter(Char::isDigit).take(5) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            supportingText = { Text("1 to 10,080 minutes (7 days)") }
                        )
                    }
                }
            }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Permissions", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Rock needs all four to keep working after a restart.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        permissions.forEach { p ->
                            Spacer(Modifier.height(14.dp))
                            Text(p.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (p.granted) "Ready" else "Needs attention",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (p.granted) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.error
                            )
                            Text(
                                p.hint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(onClick = p.onClick) { Text(p.action) }
                                if (p.secondaryLabel != null) {
                                    TextButton(onClick = p.onSecondary) { Text(p.secondaryLabel) }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Text("Your apps", style = MaterialTheme.typography.titleLarge)
                Text("Turn on the switch to lock an app now.", style = MaterialTheme.typography.bodySmall)
            }
            items(apps, key = { it.packageName }) { app ->
                val isLocked = app.packageName in locked
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (isLocked) "Locked until timer ends" else app.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isLocked,
                            onCheckedChange = { checked ->
                                if (checked && duration != null && !isLocked) {
                                    onSetLock(app.packageName, duration)
                                    if (app.packageName !in locked) locked.add(app.packageName)
                                }
                            },
                            enabled = !isLocked
                        )
                    }
                }
            }
            item {
                Text(
                    "Emergency access: 5 minutes, with one new grant every 15 minutes. Each grant opens only the app you chose, and is used only if the app opens.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
