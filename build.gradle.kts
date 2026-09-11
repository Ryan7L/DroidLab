plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.legacy.kapt) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    
//    alias(devLibs.plugins.android.application) apply false
//    alias(devLibs.plugins.kotlin.serialization) apply false
}
tasks.register<Delete>("clean") {
    description = "清理构建"
    delete(rootProject.layout.buildDirectory)
}
