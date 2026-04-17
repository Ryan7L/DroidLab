plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.legacy.kapt)

}

android{
    namespace = "com.ryan.droidlab.core"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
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
    implementation (libs.mars.xlog)
    implementation (libs.androidx.core)
    implementation (libs.androidx.core.ktx)

    implementation (libs.kotlin.reflect)

    implementation (libs.kotlinx.coroutines.core)
    implementation (libs.kotlinx.coroutines.android)

    api (project(":basic:ui"))

    implementation (libs.multidex)

    api (libs.localbroadcastmanager)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    kapt(libs.androidx.lifecycle.compiler)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.lifecycle.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.reactivestreams.ktx)

    api (libs.eventbus)

    api (libs.gson)

    api (libs.glide)
    kapt(libs.glide.compiler)

    api(libs.rxhttp) {
        exclude(group = "com.google.code.gson")
    }

    api(libs.glide.okhttp3.integration) {
        isTransitive = false
    }

    api (libs.anypermission)

    api (libs.swipeback)

//    api (libs.lazyfragment)
}