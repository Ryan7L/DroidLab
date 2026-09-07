plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.legacy.kapt)
    
}

android{
    namespace = "com.ryan.wanandroid.res"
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
    resourcePrefix = ""
    lint {
        abortOnError  = false
    }
}

dependencies {

   
}