plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.legacy.kapt)

}

android{
    namespace = "com.ryan.droidlab.core"
    compileSdk = 35
    buildToolsVersion = "35.0.0"
    defaultConfig{
        minSdk = 21
        version = 91
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        multiDexEnabled = true
    }
    buildFeatures{
        viewBinding = true
        buildConfig = true
    }
    buildTypes {
        release{
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                    "${rootProject.rootDir}/proguard-rules.pro",
                    "proguard-rules.pro"

            )
        }
        debug{
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                    "${rootProject.rootDir}/proguard-rules.pro",
                    "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    resourcePrefix = project.name + "_"
    lint {
        abortOnError  = false
    }
}

dependencies {
    implementation (libs.androidx.core)
    implementation (libs.androidx.core.ktx)

    implementation (libs.jetbrains.kotlin.reflect)

    implementation (libs.kotlinx.coroutines.core)
    implementation (libs.kotlinx.coroutines.android)

    api (project(":basic:ui"))

    implementation (libs.multidex)

    api (libs.localbroadcastmanager)

//    api (libs.butterknife)
//    kapt( libs.butterknife.compiler)

    api (libs.eventbus)

    api (libs.gson)

    api (libs.glide)
    kapt(libs.glide.compiler)

    api(libs.rxhttp) {
        exclude(group = "com.google.code.gson")
    }

    api(libs.okhttp3.integration) {
        isTransitive = false
    }

    api (libs.anypermission)

    api (libs.swipeback)

//    api (libs.lazyfragment)
}