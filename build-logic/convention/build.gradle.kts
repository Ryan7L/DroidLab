plugins {
    `kotlin-dsl`
}

group = "per.goweii.wanandroid.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(libs.android.gradlePlugin)
    implementation(libs.android.legacy.kapt.gradlePlugin)
    implementation(libs.kotlin.gradlePlugin)
}
