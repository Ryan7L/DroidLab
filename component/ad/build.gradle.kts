plugins {
    alias(libs.plugins.android.library)
}

android{
    namespace = "per.goweii.component.ad"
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
    implementation( libs.androidx.core.ktx)
    implementation (libs.androidx.core)
    implementation( libs.jetbrains.kotlin.reflect)
    implementation(libs.lifecycle.runtime.ktx)
    implementation( libs.kotlinx.coroutines.core)
    implementation( libs.kotlinx.coroutines.android)

    api (project(":basic:utils"))

    api (libs.play.services.ads)
}
