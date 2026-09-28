plugins {
    alias(libs.plugins.android.application)
    id ("kotlin-parcelize")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.legacy.kapt)
}

android {
    namespace = "com.crayon.droidlab"
    compileSdk {
        version = release(37)
    }
    
    defaultConfig {
        applicationId = "com.crayon.droidlab"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        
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
    implementation(devLibs.androidx.core.ktx)
    implementation(devLibs.appcompat)
    implementation(devLibs.material)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.constraintlayout)
    implementation(libs.androidx.core.splashscreen)
    testImplementation(devLibs.junit)
    androidTestImplementation(devLibs.androidx.espresso.core)
    androidTestImplementation(devLibs.androidx.junit)
    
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
    implementation("com.elvishew:xlog:1.11.1")
    //noinspection UseTomlInstead
    implementation("androidx.security:security-crypto:1.1.0")
    //noinspection UseTomlInstead
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.0")
    //noinspection UseTomlInstead
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
    //noinspection UseTomlInstead
    implementation("androidx.lifecycle:lifecycle-viewmodel-savedstate:2.11.0")
    //noinspection UseTomlInstead
    kapt("androidx.lifecycle:lifecycle-compiler:2.11.0")
    //noinspection UseTomlInstead
    implementation("androidx.lifecycle:lifecycle-service:2.11.0")
    //noinspection UseTomlInstead
    implementation("androidx.lifecycle:lifecycle-process:2.11.0")
    //noinspection UseTomlInstead
    implementation("androidx.startup:startup-runtime:1.2.0")
    //noinspection UseTomlInstead
    implementation("io.github.cymchad:BaseRecyclerViewAdapterHelper4:4.4.1")
    //noinspection UseTomlInstead
    implementation("com.github.getActivity:TitleBar:10.8")
    //noinspection UseTomlInstead
    implementation("com.github.Kennyc1012:MultiStateView:1.3.2")
    //noinspection UseTomlInstead
    implementation("io.github.scwang90:refresh-footer-classics:3.0.0-alpha")
    //noinspection UseTomlInstead
    implementation("io.github.scwang90:refresh-header-classics:3.0.0-alpha")
    //noinspection UseTomlInstead
    implementation("io.github.scwang90:refresh-layout-kernel:3.0.0-alpha")
    //noinspection UseTomlInstead
    implementation("com.makeramen:roundedimageview:2.3.0")
    implementation(libs.cropimageview)
    implementation(libs.heartview){
        exclude(
            group = "org.jetbrains.kotlin",
            module = "kotlin-android-extensions-runtime"
        )
    }
    
    
}