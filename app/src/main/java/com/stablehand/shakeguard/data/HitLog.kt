package com.stablehand.shakeguard.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class HitRecord(
    val time: Long,
    val pkg: String,
    val text: String,
    val latencyMs: Long,
    /** 「跳过」或「回退」 */
    val action: String,
)

/**
 * 本地环形日志：最多 [MAX] 条，超出丢最旧的。只存六个字段，不联网，不落外部存储。
 */
object HitLog {

    private const val PREFS = "hit_log"
    private const val KEY = "records"
    private const val MAX = 500

    private lateinit var prefs: SharedPreferences

    private val _records = MutableStateFlow<List<HitRecord>>(emptyList())
    val records: StateFlow<List<HitRecord>> = _records.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (this::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _records.value = readAll()
    }

    @Synchronized
    fun add(context: Context, record: HitRecord) {
        if (!this::prefs.isInitialized) init(context)
        val next = (listOf(record) + _records.value).take(MAX)
        _records.value = next
        writeAll(next)
    }

    @Synchronized
    fun clear(context: Context) {
        if (!this::prefs.isInitialized) init(context)
        _records.value = emptyList()
        writeAll(emptyList())
    }

    fun todayCount(): Int {
        val start = startOfToday()
        return _records.value.count { it.time >= start }
    }

    private fun startOfToday(): Long {
        val cal = java.util.Calendar.getInstance()
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun exportText(): String {
        val fmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())
        val header = "稳手 · 命中记录导出（共 ${_records.value.size} 条）\n" +
            "时间 | 应用 | 命中文案 | 耗时 | 动作\n"
        val body = _records.value.joinToString("\n") {
            "${fmt.format(Date(it.time))} | ${it.pkg} | ${it.text} | ${it.latencyMs}ms | ${it.action}"
        }
        return if (_records.value.isEmpty()) header + "（暂无记录）" else header + body
    }

    private fun readAll(): List<HitRecord> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONArray(i)
                    add(
                        HitRecord(
                            time = o.getLong(0),
                            pkg = o.getString(1),
                            text = o.getString(2),
                            latencyMs = o.getLong(3),
                            action = o.getString(4),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeAll(list: List<HitRecord>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONArray().apply {
                    put(it.time); put(it.pkg); put(it.text); put(it.latencyMs); put(it.action)
                }
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }
}
