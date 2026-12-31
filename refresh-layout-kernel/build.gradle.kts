plugins {
    id("droidlab.android.library")
}

android {
    namespace = "com.scwang.smart.refresh.layout.kernel"
}

dependencies {
    api(libs.androidx.core.ktx)
    compileOnly(libs.material)
    compileOnly(libs.androidx.recyclerview)
    compileOnly(libs.androidx.viewpager2)

    testImplementation(libs.material)
    testImplementation(libs.androidx.recyclerview)
    testImplementation(libs.androidx.viewpager2)
}
