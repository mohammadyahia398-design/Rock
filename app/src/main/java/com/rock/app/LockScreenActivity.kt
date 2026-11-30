package com.rock.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rock.app.core.AppCatalog
import com.rock.app.core.Rock
import kotlinx.coroutines.delay

class LockScreenActivity : ComponentActivity() {
    private var blockedPackage by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        blockedPackage = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        val emergency = Rock.emergency(this)
        val locks = Rock.locks(this)
        val catalog = AppCatalog(this)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })

        setContent {
            MaterialTheme {
                var tick by remember { mutableLongStateOf(0L) }
                var message by remember(blockedPackage) { mutableStateOf<String?>(null) }
                LaunchedEffect(Unit) {
                    while (true) {
                        delay(1000)
                        tick++
                    }
                }
                val pkg = blockedPackage
                val remaining = remember(tick, pkg) { locks.remainingMillis(pkg) / 1000L }
                val cooldown = remember(tick) { emergency.cooldownRemainingMillis() / 1000L }
                Surface {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(28.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("App locked", style = MaterialTheme.typography.headlineLarge)
                        Spacer(Modifier.height(12.dp))
                        Text("This app is unavailable while your focus timer is running.")
                        Spacer(Modifier.height(12.dp))
                        Text(if (remaining > 0) "Lock ends in ${formatTime(remaining)}" else "Lock period finished")
                        Spacer(Modifier.height(24.dp))
                        Button(onClick = {
                            when {
                                pkg.isBlank() -> message = "Unknown app."
                                !emergency.start(pkg) ->
                                    message = "Emergency access is cooling down: ${formatTime(cooldown)} left."
                                !catalog.launch(pkg) -> {
                                    emergency.cancel(pkg)
                                    message = "Could not open this app. Emergency time was not used."
                                }
                                else -> finish()
                            }
                        }) {
                            Text("Emergency: open this app for 5 minutes")
                        }
                        message?.let {
                            Spacer(Modifier.height(12.dp))
                            Text(it, color = MaterialTheme.colorScheme.error)
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { goHome() }) { Text("Go to home screen") }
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

    private fun formatTime(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m ${s}s"
    }

    companion object {
        const val EXTRA_PACKAGE = "blocked_package"
    }
}
