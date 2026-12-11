package com.stablehand.samplead

import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.sqrt

/**
 * 模拟开屏广告：右上角倒计时跳过 + 摇一摇跳转落地页。
 * 专门用来验证「稳手」的打分与回退是否真的生效。
 */
class SplashAdActivity : ComponentActivity(), SensorEventListener {

    private var sensorManager: SensorManager? = null
    private var lastShakeAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sensorManager = getSystemService(SensorManager::class.java)
        setContent {
            MaterialTheme {
                SplashContent(onSkip = { finish() })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val manager = sensorManager ?: return
        manager.registerListener(
            this,
            manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
            SensorManager.SENSOR_DELAY_GAME,
        )
    }

    override fun onPause() {
        super.onPause()
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val g = sqrt(x * x + y * y + z * z)
        val now = System.currentTimeMillis()
        if (g > SHAKE_THRESHOLD && now - lastShakeAt > 1_200L) {
            lastShakeAt = now
            startActivity(Intent(this, AdLandingActivity::class.java))
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private companion object {
        const val SHAKE_THRESHOLD = 16.0f
    }
}

@Composable
private fun SplashContent(onSkip: () -> Unit) {
    var remaining by remember { mutableIntStateOf(5) }

    LaunchedEffect(Unit) {
        while (remaining > 0) {
            delay(1_000)
            remaining--
        }
        onSkip()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1B1B3A), Color(0xFF3B1E4E), Color(0xFF22131F))
                )
            )
    ) {
        Column(
            Modifier
                .align(Alignment.CenterStart)
                .padding(32.dp)
        ) {
            Text("广告", fontSize = 12.sp, color = Color(0xFFB9A7D6))
            Spacer(Modifier.height(16.dp))
            Text(
                "限时抢购",
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Spacer(Modifier.height(8.dp))
            Text("摇一摇 立即跳转详情", fontSize = 15.sp, color = Color(0xFFD6C7E8))
            Spacer(Modifier.height(28.dp))
            Text(
                "这是一张模拟广告图\n点这里不算摇一摇，回退判定会因为你点过而放弃",
                fontSize = 12.sp,
                color = Color(0xFF8E7FA8),
            )
        }

        TextButton(
            onClick = onSkip,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 40.dp, end = 16.dp)
        ) {
            Text("跳过 $remaining", color = Color.White, fontSize = 14.sp)
        }

        Text(
            "底部广告主信息 · 模拟数据",
            fontSize = 10.sp,
            color = Color(0xFF6F6088),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
        )
    }
}
