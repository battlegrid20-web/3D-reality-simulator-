package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.ads.UnityAdsManager
import com.example.ui.StrikeCamApp
import com.example.ui.theme.StrikeCamTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        CrashReporter.install(applicationContext)
        super.onCreate(savedInstanceState)
        runCatching { enableEdgeToEdge() }
        UnityAdsManager.initialize(applicationContext)

        setContent {
            StrikeCamTheme {
                var pendingCrashLog by remember {
                    mutableStateOf(CrashReporter.readLastCrash(this@MainActivity))
                }
                StrikeCamApp()
                val crashText = pendingCrashLog
                if (!crashText.isNullOrBlank()) {
                    AlertDialog(
                        onDismissRequest = {
                            CrashReporter.clearLastCrash(this@MainActivity)
                            pendingCrashLog = null
                        },
                        title = { Text("Previous Crash Log") },
                        text = {
                            Text(
                                text = crashText,
                                fontSize = 11.sp,
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("StrikeCam Crash", crashText))
                                Toast.makeText(this@MainActivity, "Crash log copied", Toast.LENGTH_SHORT).show()
                            }) {
                                Text("Copy")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                CrashReporter.clearLastCrash(this@MainActivity)
                                pendingCrashLog = null
                            }) {
                                Text("Dismiss")
                            }
                        }
                    )
                }
            }
        }

        // Apply immersive full-screen landscape bars safely after decorView is attached
        window.decorView.post {
            runCatching {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }
}
