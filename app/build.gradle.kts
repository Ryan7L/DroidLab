import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.legacy.kapt)
    id ("kotlin-parcelize")
    alias(libs.plugins.kotlin.serialization)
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
    namespace = "com.ryan.wanandroid"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.ryan.wanandroid"
        minSdk = 24
        targetSdk = 36
        versionCode = 91
        versionName = "2.3.5"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }

        javaCompileOptions {
            annotationProcessorOptions {
                arguments["room.incremental"] = "true"
            }
        }

        buildConfigField("String", "WANPWD_FORMAT", "\"$WANPWD_FORMAT\"")
        buildConfigField("String", "WANPWD_PATTERN", "\"$WANPWD_PATTERN\"")
        buildConfigField("String", "WANPWD_TYPE_QQ", "\"$WANPWD_TYPE_QQ\"")
        buildConfigField("String", "WANPWD_TYPE_USERPAGE", "\"$WANPWD_TYPE_USERPAGE\"")
        buildConfigField("String", "WANPWD_TYPE_CDKEY", "\"$WANPWD_TYPE_CDKEY\"")
        buildConfigField("String", "WANPWD_TYPE_WEB", "\"$WANPWD_TYPE_WEB\"")
        buildConfigField("String", "WANPWD_TYPE_ABOUTME", "\"$WANPWD_TYPE_ABOUTME\"")
        buildConfigField("String", "WANPWD_TYPE_CREATE_CDKEY", "\"$WANPWD_TYPE_CREATE_CDKEY\"")
        buildConfigField("String", "CDKEY_CLASS", "\"$CDKEY_CLASS\"")
        buildConfigField("String", "DEVELOPER_ID", "\"$DEVELOPER_ID\"")
        buildConfigField("String", "GOOGLE_AD_UNIT_ID_ARTICLE_LIST_NATIVE_AD", "\"$GOOGLE_AD_UNIT_ID_ARTICLE_LIST_NATIVE_AD\"")
        buildConfigField("String", "GOOGLE_AD_UNIT_ID_ARTICLE_DETAILS_BOTTOM_BANNER_AD", "\"$GOOGLE_AD_UNIT_ID_ARTICLE_DETAILS_BOTTOM_BANNER_AD\"")
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
        dataBinding = false
    }

    signingConfigs {
        create("config") {
            storeFile = file(KEYSTORE_FILE)
            storePassword = KEYSTORE_FILE_PASSWORD
            keyAlias = KEYSTORE_ALIAS
            keyPassword = KEYSTORE_ALIAS_PASSWORD
        }
    }

    buildTypes {
        all {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("config")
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
        getByName("release") {
            isDebuggable = false
        }
        getByName("debug") {
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    flavorDimensions += "applicationId"

    productFlavors {
        create("wanandroid") {
            dimension = "applicationId"
            applicationId = "com.ryan.wanandroid"
            buildConfigField("boolean", "ENABLE_IN_APP_UPDATE", "false")
        }
//        create("devdroid") {
//            dimension = "applicationId"
//            applicationId = "com.crayon.devdroid"
//            buildConfigField("boolean", "ENABLE_IN_APP_UPDATE", "false")
//        }
    }

    productFlavors.all {
        manifestPlaceholders["GOOGLE_AD_APP_ID"] = GOOGLE_AD_APP_ID
        manifestPlaceholders["REQUEST_INSTALL_PACKAGES_PERMISSION"] = "android.permission.REQUEST_INSTALL_PACKAGES"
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

    androidResources {
        generateLocaleConfig = true
    }
}
kotlin {
    jvmToolchain(17)
}
kapt {
    correctErrorTypes = true
}
configurations.all {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-android-extensions-runtime")
}
// ===================== 依赖 =====================
dependencies {
    implementation(libs.androidx.core)
    implementation(libs.androidx.core.ktx)
    implementation(libs.constraintlayout)
    implementation(libs.kotlin.reflect)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.startup.runtime)
    implementation(libs.cardview)
    implementation(libs.flexbox)
    implementation(libs.banner)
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
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.jsoup)
    implementation(libs.codex.core)
    implementation(libs.codex.decorator.gesture)
    implementation(libs.codex.decorator.beep)
    implementation(libs.codex.decorator.finder.wechat)
    implementation(libs.codex.decorator.frozen)
    implementation(libs.codex.decorator.vibrate)
    implementation(libs.codex.processor.zxing)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    kapt(libs.androidx.lifecycle.compiler)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.lifecycle.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.reactivestreams.ktx)
    implementation(libs.palette)
    implementation(libs.cropimageview)
    implementation(libs.biometric)
    implementation(libs.consecutivescroller)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.glide)
    kapt(libs.glide.compiler)
    implementation(libs.glide.okhttp3.integration) {
        isTransitive = false
    }
    implementation(libs.xxpermissions)
    implementation(libs.xlog)
    implementation(platform(libs.okhttp.bom))
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.persistentcookiejar)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.appcompat)
    implementation(libs.play.services.ads)
    implementation(libs.localbroadcastmanager)
    implementation(libs.eventbus)
    implementation(libs.gson)
    
    implementation(libs.rxhttp) {
        exclude(group = "com.google.code.gson")
    }
    
    implementation(libs.swipeback)
    implementation(libs.material)
    implementation(libs.brvah2)
    implementation(libs.brvah4)
    implementation(libs.recyclerview)
    implementation(libs.anylayer)
    implementation(libs.percentimageview)
    implementation(libs.roundedimageview)
    implementation(libs.circleimageview)
    implementation(libs.magicindicator)
    implementation(libs.materialprogressbar)
    implementation(libs.shadowlayout)
    implementation(libs.actionbarex)
    implementation(libs.refresh.layout.kernel)
    implementation(libs.refresh.header.classics)
    implementation(libs.refresh.footer.classics)
    implementation(libs.titlebar)
    implementation("com.github.goweii:Layer:1.0.7") {
        // 排除旧 maven 坐标的 VisualEffect，AnyLayer 已引入新版 per.goweii.visualeffect
        exclude(group = "com.github.goweii.VisualEffect")
    }
}