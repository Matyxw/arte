package com.sonorastream.app.presentation.i18n

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.text.format.DateFormat
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.glance.appwidget.updateAll
import com.sonorastream.app.widget.Cut33GlanceWidget
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LocaleOption(
    val languageTag: String?,
    val nativeName: String?
)

object Cut33LocaleHelper {
    const val ACTION_CUT33_LOCALE_CHANGED = "com.sonorastream.app.ACTION_LOCALE_CHANGED"

    val supportedLocaleOptions: List<LocaleOption> = listOf(
        LocaleOption(languageTag = null, nativeName = null),
        LocaleOption(languageTag = "en", nativeName = "English"),
        LocaleOption(languageTag = "es", nativeName = "Español"),
        LocaleOption(languageTag = "pt-BR", nativeName = "Português (Brasil)"),
        LocaleOption(languageTag = "fr", nativeName = "Français"),
        LocaleOption(languageTag = "de", nativeName = "Deutsch"),
        LocaleOption(languageTag = "it", nativeName = "Italiano"),
        LocaleOption(languageTag = "ja", nativeName = "日本語")
    )

    fun currentAppLocaleTag(): String? {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (locales.isEmpty) return null
        val first = locales[0] ?: return null
        val tag = first.toLanguageTag()
        return supportedLocaleOptions.firstOrNull { opt ->
            opt.languageTag != null && (
                opt.languageTag.equals(tag, ignoreCase = true) ||
                    opt.languageTag.substringBefore('-').equals(first.language, ignoreCase = true)
                )
        }?.languageTag ?: tag
    }

    suspend fun applyAppLocaleAndNotify(context: Context, languageTag: String?) {
        val localeList = if (languageTag.isNullOrBlank()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(languageTag)
        }
        AppCompatDelegate.setApplicationLocales(localeList)

        val refreshIntent = Intent(ACTION_CUT33_LOCALE_CHANGED).apply {
            setPackage(context.packageName)
        }
        context.sendBroadcast(refreshIntent)

        runCatching {
            Cut33GlanceWidget().updateAll(context.applicationContext)
        }
    }

    fun countryDisplayName(countryCode: String, locale: Locale): String {
        val normalized = countryCode.trim().uppercase(Locale.ROOT)
        if (normalized.isEmpty()) return ""
        return runCatching {
            Locale.Builder().setRegion(normalized).build().getDisplayCountry(locale)
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: normalized
    }

    fun formatShortDateTime(epochMs: Long, locale: Locale): String {
        val pattern = DateFormat.getBestDateTimePattern(locale, "dMMMjm")
        return SimpleDateFormat(pattern, locale).format(Date(epochMs))
    }

    fun formatShortDate(epochMs: Long, locale: Locale): String {
        val pattern = DateFormat.getBestDateTimePattern(locale, "dMMM")
        return SimpleDateFormat(pattern, locale).format(Date(epochMs))
    }

    fun formatShortDateRange(startEpochMs: Long, endEpochMs: Long, locale: Locale): String {
        val pattern = DateFormat.getBestDateTimePattern(locale, "dMMM")
        val fmt = SimpleDateFormat(pattern, locale)
        return "${fmt.format(Date(startEpochMs))} — ${fmt.format(Date(endEpochMs))}"
    }

    fun formatMonthYear(epochMs: Long, locale: Locale): String {
        val pattern = DateFormat.getBestDateTimePattern(locale, "MMMMMyyyy").let { best ->
            if (best.isBlank()) DateFormat.getBestDateTimePattern(locale, "MMMMyyyy") else best
        }
        return SimpleDateFormat(pattern, locale).format(Date(epochMs))
    }

    fun formatYear(epochMs: Long, locale: Locale): String {
        return SimpleDateFormat("yyyy", locale).format(Date(epochMs))
    }
}

fun Context.cut33ActiveLocale(): Locale {
    val appLocales = AppCompatDelegate.getApplicationLocales()
    if (!appLocales.isEmpty) {
        appLocales[0]?.let { return it }
    }
    val configLocales = resources.configuration.locales
    if (!configLocales.isEmpty) {
        return configLocales[0]
    }
    return Locale.getDefault()
}

fun Context.cut33LocalizedContext(): Context {
    val activeLocale = cut33ActiveLocale()
    val currentConfigLocale = resources.configuration.locales.let {
        if (!it.isEmpty) it[0] else null
    }
    if (currentConfigLocale != null && currentConfigLocale.toLanguageTag() == activeLocale.toLanguageTag()) {
        return this
    }
    val updatedConfig = Configuration(resources.configuration).apply {
        setLocale(activeLocale)
        setLayoutDirection(activeLocale)
    }
    return createConfigurationContext(updatedConfig)
}
