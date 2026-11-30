package com.rock.app

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rock.app.core.AppCatalog
import com.rock.app.core.InstalledApp
import com.rock.app.core.LockStore

class MainActivity : ComponentActivity() {
    private lateinit var catalog: AppCatalog
    private lateinit var locks: LockStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        catalog = AppCatalog(this)
        locks = LockStore(this)
        render()
    }

    override fun onResume() {
        super.onResume()
        if (::catalog.isInitialized) render()
    }

    private fun render() {
        val apps = catalog.launchableApps()
        val activeLocks = locks.lockedPackages()
        setContent {
            MaterialTheme {
                RockHome(
                    apps = apps,
                    initiallyLocked = activeLocks,
                    usageAccessGranted = hasUsageAccess(),
                    onOpenUsageSettings = {
                        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    },
                    onOpenAccessibilitySettings = {
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                    onSetLock = { pkg, duration ->
                        locks.setLock(pkg, duration * 60_000L)
                    },
                    onUnlock = { pkg -> locks.unlock(pkg) }
                )
            }
        }
    }

    private fun hasUsageAccess(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        return appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            packageName
        ) == AppOpsManager.MODE_ALLOWED
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RockHome(
    apps: List<InstalledApp>,
    initiallyLocked: Set<String>,
    usageAccessGranted: Boolean,
    onOpenUsageSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onSetLock: (String, Long) -> Unit,
    onUnlock: (String) -> Unit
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
                        Spacer(Modifier.height(8.dp))
                        Text(if (usageAccessGranted) "Usage access: granted" else "Usage access: not required for the accessibility guard, but useful for diagnostics.")
                        Button(onClick = onOpenUsageSettings) { Text("Usage access settings") }
                        Button(onClick = onOpenAccessibilitySettings) { Text("Enable Rock accessibility service") }
                        Text(
                            "Rock must be enabled in Accessibility settings to detect blocked apps.",
                            style = MaterialTheme.typography.bodySmall
                        )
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
                                if (checked && duration != null) {
                                    onSetLock(app.packageName, duration)
                                    if (app.packageName !in locked) locked.add(app.packageName)
                                } else if (!checked) {
                                    onUnlock(app.packageName)
                                    locked.remove(app.packageName)
                                }
                            },
                            enabled = !isLocked || true
                        )
                    }
                }
            }
            item {
                Text(
                    "Emergency access: 5 minutes, with one new grant every 15 minutes. The emergency timer is shared across all locked apps.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
