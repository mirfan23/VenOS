package com.vendsar.venos.weather

import android.net.Uri
import android.os.Bundle
import android.os.Process
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test

class XiaomiWeatherProbeTest {
    @Test
    fun inspectReadOnlyWeatherContract() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assertEquals("com.vendsar.venos", context.packageName)
        assertEquals(context.applicationInfo.uid, Process.myUid())
        val report = mutableListOf("uid=${Process.myUid()}")
        for (authority in listOf("weather", "weatherinfo")) {
            val provider = context.packageManager.resolveContentProvider(authority, 0)
            report += "$authority resolved=${provider?.packageName} read=${provider?.readPermission}"
        }
        // Jalur kontrol yang tidak dikenali UriMatcher. Jika pemanggil lolos pemeriksaan paket, provider melempar
        // UnsupportedOperationException. Cursor null berarti query ditolak sebelum URI dicocokkan.
        val paths = listOf(
            "weather/selected_city", "weather/weather", "weather/daily_weather",
            "weather/all_weather", "weather/background", "weatherinfo/alert", "weatherinfo/aqi",
            "weather/venos_unmatched_control",
        )
        for (path in paths) {
            val uri = Uri.parse("content://$path")
            val result = try {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    "rows=${cursor.count} columns=${cursor.columnNames.joinToString()}"
                } ?: "null cursor"
            } catch (error: RuntimeException) {
                "${error.javaClass.simpleName}: ${error.message}"
            }
            report += "$uri $result"
        }
        instrumentation.sendStatus(0, Bundle().apply {
            putString("stream", "\n${report.joinToString("\n")}\n")
        })
    }
}
