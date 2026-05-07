plugins {
    alias(libs.plugins.android.library)
}

android{
    namespace = "com.ryan.droidlab.ui"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    defaultConfig{
        minSdk = 21
        version = 91
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        multiDexEnabled = true
    }
    buildFeatures{
        viewBinding = true
        buildConfig = true
    }
    buildTypes {
        release{
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),

                "${rootProject.rootDir}/proguard-rules.pro",
                "proguard-rules.pro"

            )
        }
        debug{
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),

                "${rootProject.rootDir}/proguard-rules.pro",
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    resourcePrefix = project.name + "_"
    lint {
        abortOnError  = false
    }
}
dependencies {
    implementation (libs.mars.xlog)
    implementation (libs.androidx.core)
    implementation (libs.androidx.core.ktx)

    implementation (libs.kotlin.reflect)

    implementation (libs.kotlinx.coroutines.core)
    implementation (libs.kotlinx.coroutines.android)

    api (project(":basic:utils"))
    api (project(":basic:res"))
    api (project(":basic:l10n"))

    api (libs.material)

    api (libs.refresh.layout.kernel)
    api (libs.refresh.header.classics)
//    api (libs.refresh.header.two.level)
//    api (libs.refresh.footer.classics)

    api (libs.brvah2)
    implementation(libs.brvah4)

    api (libs.recyclerview)

    api (libs.anylayer)
    api (libs.actionbarex)

    api (libs.percentimageview)
    api (libs.roundedimageview)
    api (libs.circleimageview)

    api (libs.magicindicator)

    api (libs.materialprogressbar)

    api (libs.shadowlayout)

    implementation (libs.bouncescrollview)
}