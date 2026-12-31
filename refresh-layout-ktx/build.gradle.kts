plugins {
    id("droidlab.android.library")
}

android {
    namespace = "com.scwang.smart.refresh.layout.ktx"
}

dependencies {
    api(project(":refresh-layout-kernel"))
    api(libs.kotlinx.coroutines.android)
    api(libs.androidx.lifecycle.runtime.ktx)

    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
