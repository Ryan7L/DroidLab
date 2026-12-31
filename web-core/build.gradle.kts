plugins {
    id("droidlab.android.library")
}

android {
    namespace = "com.crayon.web"
}

dependencies {
    api(libs.androidx.core.ktx)
    api(libs.androidx.webkit)
    api(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.jsoup)
}
