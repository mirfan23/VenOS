package com.vendsar.venos

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vendsar.venos.studio.StudioCard

internal enum class VenosLanguage(val tag: String, val label: Int) {
    Device("", R.string.language_device),
    Indonesian("id", R.string.language_indonesian),
    English("en", R.string.language_english);

    companion object {
        private fun preferences(context: Context) = context.getSharedPreferences("app_language", Context.MODE_PRIVATE)

        fun selected(context: Context): VenosLanguage {
            val tag = if (Build.VERSION.SDK_INT >= 33) {
                val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
                if (locales.isEmpty) "" else locales[0].language
            } else preferences(context).getString("tag", "").orEmpty()
            return entries.firstOrNull { it.tag == tag } ?: Device
        }

        fun activityContext(context: Context): Context {
            if (Build.VERSION.SDK_INT >= 33) return context
            val tag = selected(context).tag
            if (tag.isEmpty()) return context
            val override = Configuration()
            override.setLocales(LocaleList.forLanguageTags(tag))
            return context.createConfigurationContext(override)
        }

        fun apply(activity: MainActivity, language: VenosLanguage) {
            if (selected(activity) == language) return
            if (Build.VERSION.SDK_INT >= 33) {
                activity.getSystemService(LocaleManager::class.java).applicationLocales =
                    LocaleList.forLanguageTags(language.tag)
            } else {
                preferences(activity).edit().putString("tag", language.tag).apply()
                activity.recreate()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VenosLanguageSettings(apply: (VenosLanguage) -> Unit) {
    StudioCard {
        Text(stringResource(R.string.language_title), style = MaterialTheme.typography.titleMedium)
        val current = VenosLanguage.selected(LocalContext.current)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VenosLanguage.entries.forEach { language ->
                FilterChip(
                    selected = language == current,
                    onClick = { apply(language) },
                    label = { Text(stringResource(language.label)) },
                )
            }
        }
    }
}
