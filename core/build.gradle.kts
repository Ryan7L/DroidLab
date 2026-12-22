plugins {
    id("droidlab.android.library")
}

android {
    namespace = "per.goweii.core"
    resourcePrefix = ""
}

dependencies {
    implementation(libs.androidx.multidex)
    api(libs.androidx.appcompat)
    api(libs.androidx.localbroadcastmanager)
    api(libs.androidx.recyclerview)
    api(libs.material)
    api(libs.bundles.smart.refresh)
    api(libs.bravh)
    api(libs.any.layer)
    api(libs.any.permission)
    api(libs.action.bar.ex)
    api(libs.percent.image.view)
    api(libs.roundedimageview)
    api(libs.circleimageview)
    api(libs.magic.indicator)
    api(libs.material.progress.bar)
    api(libs.shadow.layout)
    api(libs.swipe.back)
    api(libs.lazyfragment)
    api(libs.eventbus)
    api(libs.gson)
    api(libs.glide)
    kapt(libs.glide.compiler)
    api(libs.glide.okhttp3) {
        isTransitive = false
    }
    api(libs.rxhttp) {
        exclude(group = "com.google.code.gson")
    }
    api(libs.ponyo.log)
    api(libs.ponyo.crash)
    implementation(libs.bounce.scroll.view)
}
