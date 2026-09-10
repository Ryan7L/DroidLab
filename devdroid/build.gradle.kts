plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.crayon.devdroid"
    compileSdk {
        version = release(36)
    }
    
    defaultConfig {
        applicationId = "com.crayon.devdroid"
        minSdk = 24
        targetSdk = 36
        versionCode = 100
        versionName = "1.0.0"
        
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    
    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    
    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.core.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    
    implementation(libs.titlebar)
    implementation(libs.layer)
//    implementation(libs.dialogx)后期将layer 切换为 dialogX
}