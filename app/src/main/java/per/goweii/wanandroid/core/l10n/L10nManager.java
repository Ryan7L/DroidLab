package per.goweii.wanandroid.core.l10n;

import android.content.Context;
import android.content.res.XmlResourceParser;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.LocaleManagerCompat;
import androidx.core.os.LocaleListCompat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import per.goweii.wanandroid.R;

public class L10nManager {
    private static final String ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android";

    @Nullable
    public static Locale getApplicationLocale() {
        LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        if (!locales.isEmpty()) {
            return locales.get(0);
        }
        return null;
    }

    @Nullable
    public static Locale getSystemLocale(@NonNull Context context) {
        LocaleListCompat locales = LocaleManagerCompat.getSystemLocales(context);
        if (!locales.isEmpty()) {
            return locales.get(0);
        }
        return null;
    }

    public static void setApplicationLocales(@Nullable String languageCode) {
        LocaleListCompat appLocale;
        if (languageCode == null || languageCode.isEmpty()) {
            appLocale = LocaleListCompat.getEmptyLocaleList();
        } else {
            appLocale = LocaleListCompat.forLanguageTags(languageCode);
        }
        AppCompatDelegate.setApplicationLocales(appLocale);
    }

    public static void setApplicationLocales(@Nullable Locale locale) {
        LocaleListCompat appLocale;
        if (locale == null) {
            appLocale = LocaleListCompat.getEmptyLocaleList();
        } else {
            appLocale = LocaleListCompat.create(locale);
        }
        AppCompatDelegate.setApplicationLocales(appLocale);
    }

    /**
     * Compare two locales safely by language and optional country, ignoring script differences
     * (e.g. zh-Hans-CN returned by Android 13+ system settings vs zh-CN from locale_config.xml).
     */
    public static boolean isSameLocale(@Nullable Locale a, @Nullable Locale b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        if (!TextUtils.equals(a.getLanguage(), b.getLanguage())) {
            return false;
        }
        String countryA = a.getCountry();
        String countryB = b.getCountry();
        if (TextUtils.isEmpty(countryA) || TextUtils.isEmpty(countryB)) {
            return true;
        }
        return TextUtils.equals(countryA, countryB);
    }

    @NonNull
    public static String getDisplayName(@NonNull Locale locale) {
        return TextUtils.isEmpty(locale.getCountry())
                ? locale.getDisplayLanguage()
                : locale.getDisplayName();
    }

    @NonNull
    public static String getNativeDisplayName(@NonNull Locale locale) {
        return TextUtils.isEmpty(locale.getCountry())
                ? locale.getDisplayLanguage(locale)
                : locale.getDisplayName(locale);
    }

    @NonNull
    public static List<Locale> getSupportedLocales(@NonNull Context context) {
        try (XmlResourceParser parser = context.getResources().getXml(R.xml.locale_config)) {
            final List<Locale> locales = new ArrayList<>();
            int event = parser.next();
            while (event != XmlResourceParser.END_DOCUMENT) {
                if (parser.getEventType() == XmlResourceParser.START_TAG) {
                    if ("locale".equals(parser.getName())) {
                        String name = parser.getAttributeValue(ANDROID_NAMESPACE, "name");
                        if (!TextUtils.isEmpty(name)) {
                            locales.add(Locale.forLanguageTag(name));
                        }
                    }
                }
                event = parser.next();
            }
            return locales;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return Collections.emptyList();
    }
}
