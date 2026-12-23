plugins {
    id("droidlab.android.application")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "per.goweii.wanandroid"

    defaultConfig {
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }
    }

    packaging {
        resources {
            excludes += listOf(
                "META-INF/LICENSE-LGPL-2.1.txt",
                "META-INF/LICENSE-LGPL-3.txt",
                "META-INF/LICENSE-W3C-TEST",
                "META-INF/DEPENDENCIES",
            )
        }
        jniLibs {
            useLegacyPackaging = true
        }
    }

    lint {
        disable += "NullSafeMutableLiveData"
    }

    resourcePrefix = ""
}

dependencies {
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.runner)
    androidTestImplementation(libs.junit)

    // AndroidX & Lifecycle
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.cardview)
    implementation(libs.androidx.palette)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.startup)
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Material & Google
    implementation(libs.material)
    implementation(libs.flexbox)
    implementation(libs.play.services.ads)

    // Modern Stack: OkHttp, Retrofit, Glide (Java APT), XXPermissions, BRVAH 4
    implementation(libs.okhttp)
    implementation(libs.okhttp.sse)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.bundles.retrofit)
    implementation(libs.glide)
    annotationProcessor(libs.glide.compiler)
    implementation(libs.glide.okhttp3) {
        isTransitive = false
    }
    implementation(libs.bundles.xxpermissions)
    implementation(libs.bravh4)

    // Legacy (to be retired during feature MVVM migration)
    implementation(libs.bravh)
    implementation(libs.eventbus)
    implementation(libs.gson)
    implementation(libs.rxhttp) {
        exclude(group = "com.google.code.gson")
    }
    implementation(libs.disklrucache)

    // UI & Widgets
    implementation(project(":refresh-layout-kernel"))
    implementation(project(":refresh-layout-ktx"))
    implementation(libs.any.layer)
    implementation(libs.action.bar.ex)
    implementation(libs.percent.image.view)
    implementation(libs.roundedimageview)
    implementation(libs.circleimageview)
    implementation(libs.crop.image.view)
    implementation(libs.magic.indicator)
    implementation(libs.photo.view)
    implementation(libs.material.progress.bar)
    implementation(libs.banner)
    implementation(libs.reveal.layout)
    implementation(libs.keyboard.compat)
    implementation(libs.swipelayout) {
        artifact {
            type = "aar"
        }
    }
    implementation(libs.multi.state.view)
    implementation(libs.swipe.back)
    implementation(libs.lazyfragment)
    implementation(libs.heart.view)
    implementation(libs.shadow.layout)
    implementation(libs.bounce.scroll.view)

    // Parsing & Tools
    implementation(libs.jsoup)
    implementation(libs.xlog)
    implementation(libs.ponyo.log)
    implementation(libs.ponyo.crash)
    implementation(libs.bundles.codex)

    implementation(project(":web-core"))
}
