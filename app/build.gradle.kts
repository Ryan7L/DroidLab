import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.legacy.kapt)
    id ("kotlin-parcelize")
    // id("bugly")
}

// ===================== 读取 local.properties =====================
val properties = Properties()
val localPropertiesFile = rootProject.file("local.properties")

if (localPropertiesFile.exists()) {
    properties.load(localPropertiesFile.inputStream())
}

fun prop(key: String, default: String = ""): String {
    return properties.getProperty(key, default)
}

// ===================== 变量 =====================
val KEYSTORE_FILE = prop("KEYSTORE_FILE", "${rootDir}/demo.jks")
val KEYSTORE_FILE_PASSWORD = prop("KEYSTORE_FILE_PASSWORD", "123456")
val KEYSTORE_ALIAS = prop("KEYSTORE_ALIAS", "demo")
val KEYSTORE_ALIAS_PASSWORD = prop("KEYSTORE_ALIAS_PASSWORD", "123456")

val WANPWD_FORMAT = prop("WANPWD_FORMAT")
val WANPWD_PATTERN = prop("WANPWD_PATTERN")
val WANPWD_TYPE_CREATE_CDKEY = prop("WANPWD_TYPE_CREATE_CDKEY")
val WANPWD_TYPE_QQ = prop("WANPWD_TYPE_QQ")
val WANPWD_TYPE_FESTIVAL = prop("WANPWD_TYPE_FESTIVAL")
val WANPWD_TYPE_USERPAGE = prop("WANPWD_TYPE_USERPAGE")
val WANPWD_TYPE_CDKEY = prop("WANPWD_TYPE_CDKEY")
val WANPWD_TYPE_WEB = prop("WANPWD_TYPE_WEB")
val WANPWD_TYPE_ABOUTME = prop("WANPWD_TYPE_ABOUTME")

val CDKEY_CLASS = prop("CDKEY_CLASS")
val DEVELOPER_ID = prop("DEVELOPER_ID")

val GOOGLE_AD_APP_ID = prop("GOOGLE_AD_APP_ID")
val GOOGLE_AD_UNIT_ID_ARTICLE_LIST_NATIVE_AD =
        prop("GOOGLE_AD_UNIT_ID_ARTICLE_LIST_NATIVE_AD")
val GOOGLE_AD_UNIT_ID_ARTICLE_DETAILS_BOTTOM_BANNER_AD =
        prop("GOOGLE_AD_UNIT_ID_ARTICLE_DETAILS_BOTTOM_BANNER_AD")

// ===================== Android =====================
android {
    namespace = "per.goweii.wanandroid"
    compileSdk = 35

    defaultConfig {
        applicationId = "per.goweii.wanandroid"
        minSdk = 21
        targetSdk = 35
        versionCode = 91
        versionName = "2.3.5"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        multiDexEnabled = true

        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }

        javaCompileOptions {
            annotationProcessorOptions {
                arguments["room.incremental"] = "true"
            }
        }
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    signingConfigs {
        create("release") {
            storeFile = file(KEYSTORE_FILE)
            storePassword = KEYSTORE_FILE_PASSWORD
            keyAlias = KEYSTORE_ALIAS
            keyPassword = KEYSTORE_ALIAS_PASSWORD
        }
        named("debug") {
            storeFile = file(KEYSTORE_FILE)
            storePassword = KEYSTORE_FILE_PASSWORD
            keyAlias = KEYSTORE_ALIAS
            keyPassword = KEYSTORE_ALIAS_PASSWORD
        }
    }

    buildTypes {
        getByName("release") {
            isDebuggable = false
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("release")

            proguardFiles(
                    getDefaultProguardFile("proguard-android-optimize.txt"),
                    "${rootDir}/proguard-rules.pro",
                    "proguard-rules.pro"
            )

            bundle {
                language {
                    enableSplit = false
                }
            }
        }

        getByName("debug") {
            isDebuggable = true
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("debug")

            proguardFiles(
                    getDefaultProguardFile("proguard-android-optimize.txt"),
                    "${rootDir}/proguard-rules.pro",
                    "proguard-rules.pro"
            )

            bundle {
                language {
                    enableSplit = false
                }
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    flavorDimensions += "applicationId"

    productFlavors {
        create("normal") {
            dimension = "applicationId"
            applicationId = "com.goweii.wanandroid"
            buildConfigField("boolean", "ENABLE_IN_APP_UPDATE", "true")
            extra["enableInAppUpdate"] = true
        }
        create("google") {
            dimension = "applicationId"
            applicationId = "com.cuizhen.wanandroid"
            buildConfigField("boolean", "ENABLE_IN_APP_UPDATE", "false")
            extra["enableInAppUpdate"] = false
        }
    }

    productFlavors.all {
        manifestPlaceholders["GOOGLE_AD_APP_ID"] = GOOGLE_AD_APP_ID
        val enableInAppUpdate = extra["enableInAppUpdate"] as Boolean  // 读取

        manifestPlaceholders["REQUEST_INSTALL_PACKAGES_PERMISSION"] =
            if (enableInAppUpdate) "android.permission.REQUEST_INSTALL_PACKAGES"
            else "android.permission.INTERNET"
        buildConfigField("String", "WANPWD_FORMAT", "\"$WANPWD_FORMAT\"")
        buildConfigField("String", "WANPWD_PATTERN", "\"$WANPWD_PATTERN\"")
        buildConfigField("String", "WANPWD_TYPE_QQ", "\"$WANPWD_TYPE_QQ\"")
        buildConfigField("String", "WANPWD_TYPE_FESTIVAL", "\"$WANPWD_TYPE_FESTIVAL\"")
        buildConfigField("String", "WANPWD_TYPE_USERPAGE", "\"$WANPWD_TYPE_USERPAGE\"")
        buildConfigField("String", "WANPWD_TYPE_CDKEY", "\"$WANPWD_TYPE_CDKEY\"")
        buildConfigField("String", "WANPWD_TYPE_WEB", "\"$WANPWD_TYPE_WEB\"")
        buildConfigField("String", "WANPWD_TYPE_ABOUTME", "\"$WANPWD_TYPE_ABOUTME\"")
        buildConfigField("String", "WANPWD_TYPE_CREATE_CDKEY", "\"$WANPWD_TYPE_CREATE_CDKEY\"")
        buildConfigField("String", "CDKEY_CLASS", "\"$CDKEY_CLASS\"")
        buildConfigField("String", "DEVELOPER_ID", "\"$DEVELOPER_ID\"")
        buildConfigField(
                "String",
                "GOOGLE_AD_UNIT_ID_ARTICLE_LIST_NATIVE_AD",
                "\"$GOOGLE_AD_UNIT_ID_ARTICLE_LIST_NATIVE_AD\""
        )
        buildConfigField(
                "String",
                "GOOGLE_AD_UNIT_ID_ARTICLE_DETAILS_BOTTOM_BANNER_AD",
                "\"$GOOGLE_AD_UNIT_ID_ARTICLE_DETAILS_BOTTOM_BANNER_AD\""
        )
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    lint {
        abortOnError = false
        disable.add("NullSafeMutableLiveData")
    }

    resourcePrefix = ""

    androidResources {
        generateLocaleConfig = true
    }

//    applicationVariants.all {
//        outputs.all {
//            val variant = this@all
//            val name =
//                    "${variant.applicationId}-${variant.versionName}-${variant.versionCode}-${variant.buildType.name}.apk"
//            (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName =
//                    name
//        }
//    }
}

kapt {
    correctErrorTypes = true
}

// ===================== 依赖 =====================
dependencies {
    implementation(libs.androidx.core)
    implementation(libs.androidx.core.ktx)

    implementation(libs.jetbrains.kotlin.reflect)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    kapt(libs.butterknife.compiler)

    implementation(project(":basic:core"))

    implementation(libs.startup.runtime)
    implementation(libs.cardview)
    implementation(libs.flexbox)

    implementation(libs.banner)
    implementation(libs.persistentcookiejar)
    implementation(libs.reveallayout)
    implementation(libs.keyboardcompat)

    implementation(libs.swipelayout)
    implementation(libs.disklrucache)
    implementation(libs.multistateview)
    implementation(libs.heartview)

    implementation(libs.webkit)
    implementation(libs.photoview)

    implementation(libs.room.runtime)
    kapt(libs.room.compiler)
    implementation(libs.room.ktx)

    implementation(libs.jsoup)

    implementation(libs.core)
    implementation(libs.decorator.gesture)
    implementation(libs.decorator.beep)
    implementation(libs.decorator.finder.wechat)
    implementation(libs.decorator.frozen)
    implementation(libs.decorator.vibrate)
    implementation(libs.processor.zxing)

    implementation(libs.lifecycle.runtime.ktx)
    kapt(libs.lifecycle.compiler)

    implementation(libs.palette)
    implementation(libs.cropimageview)
    implementation(libs.biometric)

    implementation(libs.consecutivescroller)

    implementation(project(":component:ad"))
}