package per.goweii.wanandroid.core.l10n

import android.content.Context
import android.content.res.XmlResourceParser
import android.text.TextUtils
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.LocaleManagerCompat
import androidx.core.os.LocaleListCompat
import per.goweii.wanandroid.R
import java.util.Locale

/**
 * 应用内多语言管理（原 `L10nManager.java` 的 Kotlin 化，保留 `@JvmStatic` 兼容）。
 */
object L10nManager {
    private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"

    @JvmStatic
    fun getApplicationLocale(): Locale? {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (!locales.isEmpty) {
            return locales[0]
        }
        return null
    }

    @JvmStatic
    fun getSystemLocale(context: Context): Locale? {
        val locales = LocaleManagerCompat.getSystemLocales(context)
        if (!locales.isEmpty) {
            return locales[0]
        }
        return null
    }

    @JvmStatic
    fun setApplicationLocales(languageCode: String?) {
        val appLocale: LocaleListCompat = if (languageCode == null || languageCode.isEmpty()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(languageCode)
        }
        AppCompatDelegate.setApplicationLocales(appLocale)
    }

    @JvmStatic
    fun setApplicationLocales(locale: Locale?) {
        val appLocale: LocaleListCompat = if (locale == null) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.create(locale)
        }
        AppCompatDelegate.setApplicationLocales(appLocale)
    }

    /**
     * Compare two locales safely by language and optional country, ignoring script differences
     * (e.g. zh-Hans-CN returned by Android 13+ system settings vs zh-CN from locale_config.xml).
     */
    @JvmStatic
    fun isSameLocale(a: Locale?, b: Locale?): Boolean {
        if (a === b) return true
        if (a == null || b == null) return false
        if (!TextUtils.equals(a.language, b.language)) {
            return false
        }
        val countryA = a.country
        val countryB = b.country
        if (TextUtils.isEmpty(countryA) || TextUtils.isEmpty(countryB)) {
            return true
        }
        return TextUtils.equals(countryA, countryB)
    }

    @JvmStatic
    fun getDisplayName(locale: Locale): String =
        if (TextUtils.isEmpty(locale.country)) locale.displayLanguage else locale.displayName

    @JvmStatic
    fun getNativeDisplayName(locale: Locale): String =
        if (TextUtils.isEmpty(locale.country)) {
            locale.getDisplayLanguage(locale)
        } else {
            locale.getDisplayName(locale)
        }

    @JvmStatic
    fun getSupportedLocales(context: Context): List<Locale> {
        try {
            context.resources.getXml(R.xml.locale_config).use { parser ->
                val locales = ArrayList<Locale>()
                var event = parser.next()
                while (event != XmlResourceParser.END_DOCUMENT) {
                    if (parser.eventType == XmlResourceParser.START_TAG) {
                        if ("locale" == parser.name) {
                            val name = parser.getAttributeValue(ANDROID_NAMESPACE, "name")
                            if (!TextUtils.isEmpty(name)) {
                                locales.add(Locale.forLanguageTag(name))
                            }
                        }
                    }
                    event = parser.next()
                }
                return locales
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return emptyList()
    }
}
