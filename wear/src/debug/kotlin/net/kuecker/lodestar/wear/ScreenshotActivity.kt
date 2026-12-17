package net.kuecker.lodestar.wear

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import net.kuecker.lodestar.kit.wrist.AimWristMessage

/** Debug only: the real Aim page fed one aim message from the "message" extra, kept fresh, for store screenshots. */
class ScreenshotActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val message = AimWristMessage.decode((intent.getStringExtra("message") ?: "").toByteArray())
        setContent {
            var received by remember {
                mutableStateOf(message?.let { WearAimTracker.Received(it, SystemClock.elapsedRealtime()) })
            }
            LaunchedEffect(Unit) {
                while (message != null) {
                    delay(1_000)
                    received = WearAimTracker.Received(message, SystemClock.elapsedRealtime())
                }
            }
            AimScreen(received)
        }
    }
}
