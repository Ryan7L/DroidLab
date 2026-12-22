plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.scwang.smart.refresh.layout.kernel"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = false
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }
}

dependencies {
    api(libs.androidx.core.ktx)
    compileOnly(libs.material)
    compileOnly(libs.androidx.recyclerview)
    compileOnly(libs.androidx.viewpager2)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(libs.material)
    testImplementation(libs.androidx.recyclerview)
    testImplementation(libs.androidx.viewpager2)
}
