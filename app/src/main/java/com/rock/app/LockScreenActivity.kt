package com.rock.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rock.app.core.AppCatalog
import com.rock.app.core.Rock
import com.rock.app.ui.HoldToConfirmButton
import com.rock.app.ui.LockMeta
import com.rock.app.ui.RockTheme
import com.rock.app.ui.TideProgress
import kotlinx.coroutines.delay

class LockScreenActivity : ComponentActivity() {
    private var blockedPackage by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        blockedPackage = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        val emergency = Rock.emergency(this)
        val locks = Rock.locks(this)
        val catalog = AppCatalog(this)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })

        setContent {
            RockTheme {
                var tick by remember { mutableLongStateOf(0L) }
                var message by remember(blockedPackage) { mutableStateOf<String?>(null) }
                LaunchedEffect(Unit) {
                    while (true) {
                        delay(1000)
                        tick++
                    }
                }
                val pkg = blockedPackage
                val remainingMs = remember(tick, pkg) { locks.remainingMillis(pkg) }
                val remaining = remainingMs / 1000L
                val cooldown = remember(tick) { emergency.cooldownRemainingMillis() / 1000L }
                val usesLeft = remember(tick) { emergency.usesLeft() }
                val limitWait = remember(tick) { emergency.limitResetRemainingMillis() / 1000L }
                val appName = remember(pkg) { labelFor(pkg) }
                val totalMs = remember(pkg) { LockMeta.total(this@LockScreenActivity, pkg) }
                val fraction = when {
                    remainingMs <= 0L -> 0f
                    totalMs <= 0L -> 1f
                    else -> remainingMs.toFloat() / maxOf(totalMs, remainingMs).toFloat()
                }

                Surface(color = MaterialTheme.colorScheme.background) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .systemBarsPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "$appName is locked",
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(24.dp))
                        TideProgress(
                            fraction = fraction,
                            modifier = Modifier
                                .size(240.dp)
                                .semantics {
                                    contentDescription = if (remaining > 0) {
                                        "Lock ends in ${formatTime(remaining)}"
                                    } else {
                                        "Lock period finished"
                                    }
                                }
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    if (remaining > 0) formatClock(remaining) else "Done",
                                    style = MaterialTheme.typography.displaySmall
                                )
                                Text(
                                    if (remaining > 0) "left" else "Lock finished",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                        Text(
                            "This app is unavailable while your focus timer is running.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(32.dp))
                        if (remaining > 0) {
                            HoldToConfirmButton(
                                label = when {
                                    usesLeft == 0 ->
                                        "No emergency access left today · back in ${formatTime(limitWait)}"
                                    cooldown > 0 -> "Emergency available in ${formatTime(cooldown)}"
                                    else -> "Hold for emergency access · 5 min ($usesLeft left today)"
                                },
                                enabled = pkg.isNotBlank() && cooldown == 0L && usesLeft > 0,
                                onConfirmed = {
                                    when {
                                        pkg.isBlank() -> message = "Unknown app."
                                        !emergency.start(pkg) ->
                                            message = if (emergency.usesLeft() == 0) {
                                                "No emergency access left in the last 24 hours."
                                            } else {
                                                "Emergency access is cooling down: ${formatTime(cooldown)} left."
                                            }
                                        !catalog.launch(pkg) -> {
                                            emergency.cancel(pkg)
                                            message = "Could not open this app. Emergency time was not used."
                                        }
                                        else -> finish()
                                    }
                                }
                            )
                        } else if (pkg.isNotBlank()) {
                            Button(
                                onClick = {
                                    if (catalog.launch(pkg)) finish()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Open $appName") }
                        }
                        message?.let {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                it,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { goHome() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Go to home screen") }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        blockedPackage = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
    }

    /** Never return to the blocked app: always go to the launcher. */
    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }

    @Suppress("DEPRECATION")
    private fun labelFor(pkg: String): String {
        if (pkg.isBlank()) return "This app"
        return runCatching {
            val pm = packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)
    }

    private fun formatTime(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m ${s}s"
    }

    private fun formatClock(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) {
            "%d:%02d:%02d".format(h, m, s)
        } else {
            "%02d:%02d".format(m, s)
        }
    }

    companion object {
        const val EXTRA_PACKAGE = "blocked_package"
    }
}
