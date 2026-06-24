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
   
    api (libs.appcompat)
    api(libs.glide.okhttp3.integration) {
        isTransitive = false
    }
    
    api (libs.glide)
    kapt(libs.glide.compiler)
    
    
    api (libs.anypermission)

    

//    api (libs.lazyfragment)
}