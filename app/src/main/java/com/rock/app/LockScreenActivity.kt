package com.rock.app

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import com.rock.app.core.EmergencyAccess
import com.rock.app.core.LockStore
import kotlinx.coroutines.delay

class LockScreenActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val blockedPackage = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        val emergency = EmergencyAccess(this)
        val locks = LockStore(this)
        val catalog = AppCatalog(this)

        setContent {
            MaterialTheme {
                var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                var message by remember { mutableStateOf<String?>(null) }
                LaunchedEffect(Unit) {
                    while (true) {
                        now = System.currentTimeMillis()
                        delay(1000)
                    }
                }
                val expiry = locks.expiry(blockedPackage) ?: now
                val remaining = ((expiry - now).coerceAtLeast(0L) / 1000L)
                val emergencyRemaining = ((emergency.nextAvailableAt() - now).coerceAtLeast(0L) / 1000L)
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
                        Text(if (remaining > 0) "Lock ends in ${remaining / 60}m ${remaining % 60}s" else "Lock period finished")
                        Spacer(Modifier.height(24.dp))
                        Button(onClick = {
                            if (emergency.start()) {
                                val opened = catalog.launch(blockedPackage)
                                if (!opened) message = "Could not open this app."
                                finish()
                            } else {
                                message = "Emergency access is cooling down: ${emergencyRemaining / 60}m ${emergencyRemaining % 60}s left."
                            }
                        }) {
                            Text("Emergency: open for 5 minutes")
                        }
                        message?.let {
                            Spacer(Modifier.height(12.dp))
                            Text(it, color = MaterialTheme.colorScheme.error)
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { finish() }) { Text("Back") }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_PACKAGE = "blocked_package"
    }
}
