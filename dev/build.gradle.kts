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
        applicationId = "com.crayon.droidlab"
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
//        create("wanandroid") {
//            dimension = "applicationId"
//            applicationId = "com.ryan.wanandroid"
//            buildConfigField("boolean", "ENABLE_IN_APP_UPDATE", "false")
//        }
        create("devdroid") {
            dimension = "applicationId"
            applicationId = "com.crayon.devdroid"
            buildConfigField("boolean", "ENABLE_IN_APP_UPDATE", "false")
        }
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
    //noinspection UseTomlInstead
    implementation("androidx.core:core:1.19.1")
    //noinspection UseTomlInstead
    implementation("androidx.core:core-ktx:1.19.1")
    //noinspection UseTomlInstead
    implementation("androidx.constraintlayout:constraintlayout:2.2.2")
    //noinspection UseTomlInstead
    implementation("org.jetbrains.kotlin:kotlin-reflect:2.3.21")
    //noinspection UseTomlInstead
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    //noinspection UseTomlInstead
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    //noinspection UseTomlInstead
    implementation("androidx.startup:startup-runtime:1.2.0")
    //noinspection UseTomlInstead
    implementation("androidx.cardview:cardview:1.0.0")
    //noinspection UseTomlInstead
    implementation("com.google.android.flexbox:flexbox:3.0.0")
    //noinspection UseTomlInstead
    implementation("io.github.youth5201314:banner:2.2.3")
    //noinspection UseTomlInstead
    implementation("com.github.goweii:RevealLayout:1.3.4")
    //noinspection UseTomlInstead
    implementation("com.github.goweii:KeyboardCompat:1.0.0")
    //noinspection UseTomlInstead
    implementation("com.daimajia.swipelayout:library:1.2.0")
    //noinspection UseTomlInstead
    implementation("com.jakewharton:disklrucache:2.0.2")
    //noinspection UseTomlInstead
    implementation("com.github.Kennyc1012:MultiStateView:1.3.2")
    //noinspection UseTomlInstead
    implementation("com.github.goweii:HeartView:1.0.0")
    //noinspection UseTomlInstead
    implementation("androidx.webkit:webkit:1.17.1")
    //noinspection UseTomlInstead
    implementation("com.github.chrisbanes:PhotoView:2.1.3")
    //noinspection UseTomlInstead
    implementation("androidx.room:room-runtime:2.8.5")
    //noinspection UseTomlInstead
    kapt("androidx.room:room-compiler:2.8.5")
    //noinspection UseTomlInstead
    implementation("androidx.room:room-ktx:2.8.5")
    //noinspection UseTomlInstead
    implementation("androidx.datastore:datastore-preferences:1.2.1")
    //noinspection UseTomlInstead
    implementation("org.jsoup:jsoup:1.23.2")
    //noinspection UseTomlInstead
    implementation("per.goweii.codex:core:1.0.0")
    //noinspection UseTomlInstead
    implementation("per.goweii.codex:decorator-gesture:1.0.0")
    //noinspection UseTomlInstead
    implementation("per.goweii.codex:decorator-beep:1.0.0")
    //noinspection UseTomlInstead
    implementation("per.goweii.codex:decorator-finder-wechat:1.0.0")
    //noinspection UseTomlInstead
    implementation("per.goweii.codex:decorator-frozen:1.0.0")
    //noinspection UseTomlInstead
    implementation("per.goweii.codex:decorator-vibrate:1.0.0")
    //noinspection UseTomlInstead
    implementation("per.goweii.codex:processor-zxing:1.0.0")
    //noinspection UseTomlInstead
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
    //noinspection UseTomlInstead
    kapt("androidx.lifecycle:lifecycle-compiler:2.11.0")
    //noinspection UseTomlInstead
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.0")
    
    //noinspection UseTomlInstead
    implementation("androidx.lifecycle:lifecycle-viewmodel-savedstate:2.11.0")
    //noinspection UseTomlInstead
    implementation("androidx.lifecycle:lifecycle-service:2.11.0")
    //noinspection UseTomlInstead
    implementation("androidx.lifecycle:lifecycle-process:2.11.0")
    //noinspection UseTomlInstead
    implementation("androidx.lifecycle:lifecycle-reactivestreams-ktx:2.11.0")
    //noinspection UseTomlInstead
    implementation("androidx.palette:palette:1.0.0")
    //noinspection UseTomlInstead
    implementation("com.github.goweii:CropImageView:1.2.1")
    //noinspection UseTomlInstead
    implementation("androidx.biometric:biometric:1.4.0-alpha07")
    //noinspection UseTomlInstead
    implementation("com.github.donkingliang:ConsecutiveScroller:4.6.4")
    //noinspection UseTomlInstead
    implementation("androidx.fragment:fragment-ktx:1.9.1")
    //noinspection UseTomlInstead
    implementation("androidx.activity:activity-ktx:1.13.0")
    //noinspection UseTomlInstead
    implementation("com.github.bumptech.glide:glide:5.0.9")
    //noinspection UseTomlInstead
    kapt("com.github.bumptech.glide:compiler:5.0.9")
    //noinspection UseTomlInstead
    implementation("com.github.bumptech.glide:okhttp3-integration:5.0.9") {
        isTransitive = false
    }
    //noinspection UseTomlInstead
    implementation("com.github.getActivity:XXPermissions:28.3")
    //noinspection UseTomlInstead
    implementation("com.elvishew:xlog:1.11.1")
    //noinspection UseTomlInstead
    implementation(platform("com.squareup.okhttp3:okhttp-bom:5.5.0"))
    //noinspection UseTomlInstead
    implementation("com.squareup.okhttp3:okhttp")
    //noinspection UseTomlInstead
    implementation("com.squareup.okhttp3:logging-interceptor")
    //noinspection UseTomlInstead
    implementation("com.squareup.retrofit2:retrofit:3.0.0")
    //noinspection UseTomlInstead
    implementation("com.squareup.retrofit2:converter-kotlinx-serialization:3.0.0")
    //noinspection UseTomlInstead
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    //noinspection UseTomlInstead
    implementation("com.github.franmontiel:PersistentCookieJar:v1.0.1")
    //noinspection UseTomlInstead
    implementation("androidx.core:core-splashscreen:1.2.0")
    //noinspection UseTomlInstead
    implementation("androidx.appcompat:appcompat:1.8.0")
    //noinspection UseTomlInstead
    implementation("com.google.android.gms:play-services-ads:25.5.0")
    //noinspection UseTomlInstead
    implementation("androidx.localbroadcastmanager:localbroadcastmanager:1.1.0")
    //noinspection UseTomlInstead
    implementation("org.greenrobot:eventbus:3.3.1")
    //noinspection UseTomlInstead
    implementation("com.google.code.gson:gson:2.14.0")

    //noinspection UseTomlInstead
    implementation("com.github.goweii:RxHttp:2.2.12") {
        exclude(group = "com.google.code.gson")
    }

    //noinspection UseTomlInstead
    implementation("com.github.goweii:SwipeBack:3.1.0-beta")
    //noinspection UseTomlInstead
    implementation("com.google.android.material:material:1.14.0")
    //noinspection UseTomlInstead
    implementation("com.github.CymChad:BaseRecyclerViewAdapterHelper:2.9.50")
    //noinspection UseTomlInstead
    implementation("io.github.cymchad:BaseRecyclerViewAdapterHelper4:4.4.1")
    //noinspection UseTomlInstead
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    //noinspection UseTomlInstead
    implementation("com.github.goweii:AnyLayer:5.0.0-alpha02")
    //noinspection UseTomlInstead
    implementation("com.github.goweii:PercentImageView:1.0.2")
    //noinspection UseTomlInstead
    implementation("com.makeramen:roundedimageview:2.3.0")
    //noinspection UseTomlInstead
    implementation("de.hdodenhof:circleimageview:3.1.0")
    //noinspection UseTomlInstead
    implementation("com.github.hackware1993:MagicIndicator:1.7.0")
    //noinspection UseTomlInstead
    implementation("me.zhanghai.android.materialprogressbar:library:1.6.1")
    //noinspection UseTomlInstead
    implementation("com.github.lihangleo2:ShadowLayout:3.4.5")
    //noinspection UseTomlInstead
    implementation("com.github.goweii:ActionBarEx:3.3.0")
    //noinspection UseTomlInstead
    implementation("io.github.scwang90:refresh-layout-kernel:3.0.0-alpha")
    //noinspection UseTomlInstead
    implementation("io.github.scwang90:refresh-header-classics:3.0.0-alpha")
    //noinspection UseTomlInstead
    implementation("io.github.scwang90:refresh-footer-classics:3.0.0-alpha")
    //noinspection UseTomlInstead
    implementation("com.github.getActivity:TitleBar:10.8")
    implementation("com.github.goweii:Layer:1.0.7") {
        // 排除旧 maven 坐标的 VisualEffect，AnyLayer 已引入新版 per.goweii.visualeffect
        exclude(group = "com.github.goweii.VisualEffect")
    }
    //noinspection UseTomlInstead
    implementation("androidx.security:security-crypto:1.1.0")
}