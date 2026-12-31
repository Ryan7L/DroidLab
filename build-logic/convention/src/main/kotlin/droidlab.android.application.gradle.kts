import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.kotlin.dsl.getByType
import java.io.StringReader
import java.util.Properties

plugins {
    id("com.android.application")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

val localPropertiesFile = rootProject.layout.projectDirectory.file("local.properties")
val localProps = Properties().apply {
    rootProject.providers.fileContents(localPropertiesFile).asText.getOrNull()?.let {
        load(StringReader(it))
    }
}

extensions.getByType<JavaPluginExtension>().apply {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(ProjectConfig.JVM_TOOLCHAIN))
    }
}

fun prop(key: String, default: String = ""): String =
    localProps.getProperty(key) ?: default

val hasReleaseKeystore = !localProps.getProperty("KEYSTORE_FILE").isNullOrBlank()
val keystoreFile = if (hasReleaseKeystore) localProps.getProperty("KEYSTORE_FILE") else "${rootProject.projectDir}/demo.jks"
val keystoreFilePassword = if (hasReleaseKeystore) localProps.getProperty("KEYSTORE_FILE_PASSWORD") else "123456"
val keystoreAlias = if (hasReleaseKeystore) localProps.getProperty("KEYSTORE_ALIAS") else "demo"
val keystoreAliasPassword = if (hasReleaseKeystore) localProps.getProperty("KEYSTORE_ALIAS_PASSWORD") else "123456"

android {
    compileSdk = ProjectConfig.COMPILE_SDK

    defaultConfig {
        applicationId = ProjectConfig.APPLICATION_ID
        minSdk = ProjectConfig.MIN_SDK
        targetSdk = ProjectConfig.TARGET_SDK
        versionCode = ProjectConfig.VERSION_CODE
        versionName = ProjectConfig.VERSION_NAME
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("boolean", "ENABLE_IN_APP_UPDATE", "true")

        listOf(
            "WANPWD_FORMAT",
            "WANPWD_PATTERN",
            "WANPWD_TYPE_QQ",
            "WANPWD_TYPE_FESTIVAL",
            "WANPWD_TYPE_USERPAGE",
            "WANPWD_TYPE_CDKEY",
            "WANPWD_TYPE_WEB",
            "WANPWD_TYPE_ABOUTME",
            "WANPWD_TYPE_CREATE_CDKEY",
            "CDKEY_CLASS",
            "DEVELOPER_ID",
            "GOOGLE_AD_UNIT_ID_ARTICLE_LIST_NATIVE_AD",
            "GOOGLE_AD_UNIT_ID_ARTICLE_DETAILS_BOTTOM_BANNER_AD",
        ).forEach { name ->
            buildConfigField("String", name, "\"${prop(name)}\"")
        }
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file(keystoreFile)
            storePassword = keystoreFilePassword
            keyAlias = keystoreAlias
            keyPassword = keystoreAliasPassword
        }
        create("release") {
            storeFile = file(keystoreFile)
            storePassword = keystoreFilePassword
            keyAlias = keystoreAlias
            keyPassword = keystoreAliasPassword
        }
    }

    // Official sample app ID: https://developers.google.com/admob/android/quick-start
    val debugGoogleAdAppId = "ca-app-pub-3940256099942544~3347511713"

    buildTypes {
        release {
            // 暂在未配置真实 GOOGLE_AD_APP_ID 时回退至 debug 示例 ID，避免 MobileAdsInitProvider 冷启动因空值崩溃。
            manifestPlaceholders["GOOGLE_AD_APP_ID"] = prop("GOOGLE_AD_APP_ID").ifBlank { debugGoogleAdAppId }
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            manifestPlaceholders["GOOGLE_AD_APP_ID"] = debugGoogleAdAppId
            isDebuggable = true
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    bundle {
        language {
            enableSplit = false
        }
    }

    lint {
        abortOnError = false
    }
}

dependencies {
    "implementation"(libs.findLibrary("androidx-core-ktx").get())
    "implementation"(libs.findLibrary("androidx-activity-ktx").get())
    "implementation"(libs.findLibrary("androidx-fragment-ktx").get())
    "implementation"(libs.findLibrary("kotlinx-coroutines-core").get())
    "implementation"(libs.findLibrary("kotlinx-coroutines-android").get())
    "implementation"(libs.findLibrary("kotlinx-serialization-json").get())
}
