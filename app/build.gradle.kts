plugins {
    id("droidlab.android.application")
}

android {
    namespace = "per.goweii.wanandroid"

    defaultConfig {
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }
        javaCompileOptions {
            annotationProcessorOptions {
                arguments["room.incremental"] = "true"
            }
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
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("junit:junit:4.13.2")

    implementation(libs.androidx.startup)
    implementation(libs.androidx.cardview)
    implementation(libs.flexbox)
    implementation(libs.banner)
    implementation(libs.persistent.cookie.jar)
    implementation(libs.reveal.layout)
    implementation(libs.keyboard.compat)
    implementation(libs.swipelayout) {
        artifact {
            type = "aar"
        }
    }
    implementation(libs.disklrucache)
    implementation(libs.multi.state.view)
    implementation(libs.heart.view)
    implementation(libs.androidx.webkit)
    implementation(libs.photo.view)
    implementation(libs.androidx.room.runtime)
    kapt(libs.androidx.room.compiler)
    implementation(libs.androidx.room.ktx)
    implementation(libs.jsoup)
    implementation(libs.bundles.codex)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    kapt(libs.androidx.lifecycle.compiler)
    implementation(libs.androidx.palette)
    implementation(libs.crop.image.view)
    implementation(libs.androidx.biometric)
    implementation(libs.okhttp)
    implementation(libs.okhttp.sse)
    implementation(libs.consecutive.scroller)
    implementation(libs.play.services.ads)
    implementation(libs.readability4j)
    implementation(libs.flexmark.all)
}
