package com.ryan.wanandroid.common.utils

import android.content.Context
import android.content.res.XmlResourceParser
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.LocaleManagerCompat
import androidx.core.os.LocaleListCompat
import com.ryan.wanandroid.R
import java.util.Locale

object L10nManager {

    private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"

    @JvmStatic
    fun getApplicationLocale(): Locale? {
        val locales = AppCompatDelegate.getApplicationLocales()
        return if (!locales.isEmpty) locales[0] else null
    }

    @JvmStatic
    fun getSystemLocale(context: Context): Locale? {
        val locales = LocaleManagerCompat.getSystemLocales(context)
        return if (!locales.isEmpty) locales[0] else null
    }

    @JvmStatic
    fun setApplicationLocales(languageCode: String?) {
        val appLocale = if (languageCode.isNullOrEmpty()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(languageCode)
        }
        AppCompatDelegate.setApplicationLocales(appLocale)
    }

    @JvmStatic
    fun setApplicationLocales(locale: Locale?) {
        val appLocale = if (locale == null) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.create(locale)
        }
        AppCompatDelegate.setApplicationLocales(appLocale)
    }

    @JvmStatic
    fun getSupportedLocales(context: Context): List<Locale> {
        return try {
            context.resources.getXml(R.xml.locale_config).use { parser ->
                val locales = mutableListOf<Locale>()
                var event = parser.next()
                while (event != XmlResourceParser.END_DOCUMENT) {
                    if (parser.eventType == XmlResourceParser.START_TAG && parser.name == "locale") {
                        val name = parser.getAttributeValue(ANDROID_NAMESPACE, "name")
                        if (name != null) {
                            locales.add(Locale.forLanguageTag(name))
                        }
                    }
                    event = parser.next()
                }
                locales
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
}