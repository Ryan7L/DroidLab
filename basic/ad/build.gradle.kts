plugins {
    alias(libs.plugins.android.library)
}

android{
    namespace = "com.ryan.droidlab.ad"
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
    implementation( libs.androidx.core.ktx)
    implementation (libs.androidx.core)
    implementation(libs.kotlin.reflect)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation( libs.kotlinx.coroutines.core)
    implementation( libs.kotlinx.coroutines.android)

    api (project(":basic:utils"))

    api (libs.play.services.ads)
}
