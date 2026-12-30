plugins {
    id("droidlab.android.application")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "per.goweii.wanandroid"

    defaultConfig {
        ndk {
            abiFilters += listOf("arm64-v8a")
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
    implementation(libs.androidx.viewpager2)
    implementation(libs.androidx.customview)
    implementation(libs.androidx.transition)
    implementation(libs.androidx.dynamicanimation)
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

    // Modern Stack: OkHttp, Retrofit, Coil 3, XXPermissions, BRVAH 4
    implementation(libs.okhttp)
    implementation(libs.okhttp.sse)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.bundles.retrofit)
    implementation(libs.bundles.coil)
    implementation(libs.bundles.xxpermissions)
    implementation(libs.bravh4)

    // UI & Widgets
    implementation(project(":refresh-layout-kernel"))
    implementation(project(":refresh-layout-ktx"))
    implementation(libs.roundedimageview)
    implementation(libs.banner)
    implementation(libs.reveal.layout)
    implementation(libs.heart.view)

    // Parsing & Tools
    implementation(libs.jsoup)
    implementation(libs.xlog)
    implementation(libs.ponyo.log)
    implementation(libs.ponyo.crash)
    implementation(libs.bundles.codex)

    implementation(project(":web-core"))
}
