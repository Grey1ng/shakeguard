package com.stablehand.shakeguard.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.stablehand.shakeguard.BuildConfig
import com.stablehand.shakeguard.config.ConfigRepository
import com.stablehand.shakeguard.config.GuardConfig
import com.stablehand.shakeguard.data.HitLog
import com.stablehand.shakeguard.sensor.SensorShutter

private const val SCREEN_HOME = 0
private const val SCREEN_BLOCK_LIST = 1
private const val SCREEN_LOG = 2

@Composable
fun AppRoot() {
    val context = LocalContext.current
    val repo = remember { ConfigRepository.get(context) }
    val config by repo.config.collectAsState()
    val logs by HitLog.records.collectAsState()

    var screen by rememberSaveable { mutableStateOf(SCREEN_HOME) }
    var serviceEnabled by remember { mutableStateOf(isServiceEnabled(context)) }
    var shutterGranted by remember { mutableStateOf(SensorShutter.hasPermission(context)) }
    var showShutterHelp by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        serviceEnabled = isServiceEnabled(context)
        shutterGranted = SensorShutter.hasPermission(context)
        onPauseOrDispose { }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (screen) {
            SCREEN_BLOCK_LIST -> BlockListScreen(onBack = { screen = SCREEN_HOME })
            SCREEN_LOG -> LogScreen(
                logs = logs,
                onBack = { screen = SCREEN_HOME },
                onClear = { HitLog.clear(context) },
            )

            else -> HomeScreen(
                config = config,
                serviceEnabled = serviceEnabled,
                shutterGranted = shutterGranted,
                todayCount = logs.count { it.time >= startOfToday() },
                totalCount = logs.size,
                onToggleEnabled = { enabled ->
                    if (enabled && !serviceEnabled) {
                        context.startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } else {
                        repo.update { it.copy(enabled = enabled) }
                    }
                },
                onOpenAccessibility = {
                    context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
                onToggleShutter = { enabled ->
                    if (enabled) {
                        if (SensorShutter.hasPermission(context)) {
                            repo.update { it.copy(shutterEnabled = true) }
                        } else {
                            showShutterHelp = true
                        }
                    } else {
                        repo.update { it.copy(shutterEnabled = false) }
                    }
                },
                onWindowChange = { millis -> repo.update { it.copy(windowMillis = millis) } },
                onToggleFallback = { enabled -> repo.update { it.copy(fallbackEnabled = enabled) } },
                onOpenBlockList = { screen = SCREEN_BLOCK_LIST },
                onOpenLog = { screen = SCREEN_LOG },
                onOpenAbout = { showAbout = true },
            )
        }
    }

    if (showShutterHelp) {
        ShutterHelpDialog(onDismiss = { showShutterHelp = false })
    }
    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
}

@Composable
private fun HomeScreen(
    config: GuardConfig,
    serviceEnabled: Boolean,
    shutterGranted: Boolean,
    todayCount: Int,
    totalCount: Int,
    onToggleEnabled: (Boolean) -> Unit,
    onOpenAccessibility: () -> Unit,
    onToggleShutter: (Boolean) -> Unit,
    onWindowChange: (Long) -> Unit,
    onToggleFallback: (Boolean) -> Unit,
    onOpenBlockList: () -> Unit,
    onOpenLog: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 56.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "稳手",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "开屏「摇一摇」拦截 · 全程本地运行",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        StatusCard(
            serviceEnabled = serviceEnabled,
            enabled = config.enabled,
            todayCount = todayCount,
            onOpenAccessibility = onOpenAccessibility,
        )

        SectionCard {
            ToggleRow(
                title = "自动跳过",
                subtitle = if (serviceEnabled) "在开屏窗口内识别并点击「跳过」" else "需要先开启无障碍服务",
                checked = config.enabled && serviceEnabled,
                onCheckedChange = { onToggleEnabled(it) },
            )
            Divider()
            ToggleRow(
                title = "误触回退",
                subtitle = "被摇进落地页时自动退回上一页；你自己点过就不动",
                checked = config.fallbackEnabled,
                onCheckedChange = onToggleFallback,
                enabled = true,
            )
        }

        SectionCard {
            ToggleRow(
                title = "传感器屏蔽",
                subtitle = if (shutterGranted) {
                    "窗口内瞬时关闭加速度计，让摇一摇收不到数据"
                } else {
                    "需要一次性 ADB 授权，点此查看命令"
                },
                checked = config.shutterEnabled && shutterGranted,
                onCheckedChange = { onToggleShutter(it) },
                badge = if (shutterGranted) "已授权" else "未授权",
            )
        }

        SectionCard {
            Text("生效窗口", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(
                "应用切到前台后，只在这段时间内动手，之后完全静默",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GuardConfig.WINDOW_OPTIONS.forEach { millis ->
                    ChoiceChip(
                        text = "${millis / 1000} 秒",
                        selected = config.windowMillis == millis,
                        onClick = { onWindowChange(millis) },
                    )
                }
            }
        }

        SectionCard {
            NavRow("不干预清单", "内置系统·支付·输入法", onOpenBlockList)
            Divider()
            NavRow("命中记录", if (totalCount == 0) "暂无" else "共 $totalCount 条", onOpenLog)
            Divider()
            NavRow("关于与免责声明", "", onOpenAbout)
        }

        Text(
            "v${BuildConfig.VERSION_NAME} · GPL-3.0 · 不联网",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
private fun StatusCard(
    serviceEnabled: Boolean,
    enabled: Boolean,
    todayCount: Int,
    onOpenAccessibility: () -> Unit,
) {
    val active = serviceEnabled && enabled
    val accent = when {
        active -> MaterialTheme.colorScheme.primary
        serviceEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.error
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        active -> "正在保护"
                        serviceEnabled -> "服务已开启，功能已暂停"
                        else -> "未开启无障碍服务"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (active) "开屏广告出现时，跳过按钮通常在你反应过来之前就被点掉了" else "开启后才能真正生效",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "今日拦截 $todayCount 次",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                if (!serviceEnabled) {
                    Button(onClick = onOpenAccessibility) { Text("去开启") }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), content = content)
    }
}

@Composable
private fun Divider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 12.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    badge: String? = null,
    enabled: Boolean = true,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (badge != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun NavRow(title: String, trailing: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.weight(1f))
        if (trailing.isNotEmpty()) {
            Text(
                trailing,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(6.dp))
        }
        Text("›", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ShutterHelpDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val command = "adb shell pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("开启传感器屏蔽") },
        text = {
            Column {
                Text(
                    "这是一次性授权，插一次电脑执行即可，之后永久有效。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        command,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "手机需开启「USB 调试」，电脑需装 adb。执行后回到本页面，开关会自己变成「已授权」。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { clipboard.setText(AnnotatedString(command)) }) { Text("复制命令") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("关于稳手") },
        text = {
            Column {
                Text(
                    "稳手只做两件事：把开屏广告的「跳过」提前点掉；在你被摇进落地页时退回来。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "它不修改、不注入、不 hook 任何第三方应用，不请求网络权限，不收集任何数据。所有记录只存在本机。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "本工具用于减少误触，请自行判断使用场景；因使用产生的任何后果由使用者承担。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("知道了") } },
    )
}

private fun startOfToday(): Long {
    val cal = java.util.Calendar.getInstance()
    cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
    cal.set(java.util.Calendar.MINUTE, 0)
    cal.set(java.util.Calendar.SECOND, 0)
    cal.set(java.util.Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}
