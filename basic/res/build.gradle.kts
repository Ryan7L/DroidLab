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
    implementation (libs.androidx.core)
    implementation (libs.androidx.core.ktx)

    implementation (libs.kotlin.reflect)

    implementation (libs.kotlinx.coroutines.core)
    implementation (libs.kotlinx.coroutines.android)
    
    api (libs.appcompat)
    
    api (libs.play.services.ads)
    
    api (libs.localbroadcastmanager)
    api(libs.androidx.lifecycle.runtime.ktx)
    kapt(libs.androidx.lifecycle.compiler)
    api(libs.androidx.lifecycle.viewmodel.ktx)
    api(libs.androidx.lifecycle.livedata.ktx)
    api(libs.androidx.lifecycle.lifecycle.viewmodel.savedstate)
    api(libs.androidx.lifecycle.service)
    api(libs.androidx.lifecycle.process)
    api(libs.androidx.lifecycle.reactivestreams.ktx)
    
    api (libs.eventbus)
    
    api (libs.gson)
    
    
    api(libs.rxhttp) {
        exclude(group = "com.google.code.gson")
    }
    
    api (libs.anypermission)
    
    api (libs.swipeback)
    api (libs.material)
    
    api (libs.refresh.layout.kernel)
    api (libs.refresh.header.classics)
    api (libs.refresh.header.two.level)
    api (libs.refresh.footer.classics)
    
    api (libs.brvah2)
    api(libs.brvah4)
    
    api (libs.recyclerview)
    
    api (libs.anylayer)
    
    api (libs.percentimageview)
    api (libs.roundedimageview)
    api (libs.circleimageview)
    
    api (libs.magicindicator)
    
    api (libs.materialprogressbar)
    
    api (libs.shadowlayout)
    
    api (libs.bouncescrollview)
    api (libs.ponyo.log)
    api (libs.ponyo.crash)
    api (libs.actionbarex)
    api(libs.rxhttp) {
        exclude(group = "com.google.code.gson")
    }
   
}