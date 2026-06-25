import java.util.Properties
// Kotlin DSL
configurations.all {
    exclude(group = "com.github.goweii.VisualEffect")
}
// ===================== 插件声明 =====================
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.legacy.kapt)
    alias(libs.plugins.kotlin.serialization)
    id("kotlin-parcelize")
    // id("bugly") // 暂时禁用 Bugly 插件
}

// ===================== 读取 local.properties =====================
// local.properties 用于存放本地敏感配置（签名、广告 ID 等），不应提交到 Git
val properties = Properties()
val localPropertiesFile = rootProject.file("local.properties")

if (localPropertiesFile.exists()) {
    properties.load(localPropertiesFile.inputStream())
}

/**
 * 从 local.properties 中读取配置项
 * @param key     配置键名
 * @param default 默认值，未配置时使用（默认为空字符串）
 */
fun prop(key: String, default: String = ""): String {
    return properties.getProperty(key, default)
}

// ===================== 签名配置变量 =====================
val KEYSTORE_FILE          = prop("KEYSTORE_FILE", "${rootDir}/demo.jks") // 签名文件路径
val KEYSTORE_FILE_PASSWORD = prop("KEYSTORE_FILE_PASSWORD", "123456")     // 签名文件密码
val KEYSTORE_ALIAS         = prop("KEYSTORE_ALIAS", "demo")               // 签名别名
val KEYSTORE_ALIAS_PASSWORD= prop("KEYSTORE_ALIAS_PASSWORD", "123456")    // 签名别名密码

// ===================== 万能码相关配置 =====================
val WANPWD_FORMAT            = prop("WANPWD_FORMAT")
val WANPWD_PATTERN           = prop("WANPWD_PATTERN")
val WANPWD_TYPE_CREATE_CDKEY = prop("WANPWD_TYPE_CREATE_CDKEY")
val WANPWD_TYPE_QQ           = prop("WANPWD_TYPE_QQ")
val WANPWD_TYPE_FESTIVAL     = prop("WANPWD_TYPE_FESTIVAL")
val WANPWD_TYPE_USERPAGE     = prop("WANPWD_TYPE_USERPAGE")
val WANPWD_TYPE_CDKEY        = prop("WANPWD_TYPE_CDKEY")
val WANPWD_TYPE_WEB          = prop("WANPWD_TYPE_WEB")
val WANPWD_TYPE_ABOUTME      = prop("WANPWD_TYPE_ABOUTME")

// ===================== 开发者与兑换码配置 =====================
val CDKEY_CLASS  = prop("CDKEY_CLASS")   // 兑换码逻辑实现类
val DEVELOPER_ID = prop("DEVELOPER_ID")  // 开发者 ID

// ===================== Google 广告配置 =====================
val GOOGLE_AD_APP_ID = prop("GOOGLE_AD_APP_ID")  // AdMob 应用 ID（需在 Manifest 声明）
val GOOGLE_AD_UNIT_ID_ARTICLE_LIST_NATIVE_AD =          // 文章列表页原生广告单元 ID
    prop("GOOGLE_AD_UNIT_ID_ARTICLE_LIST_NATIVE_AD")
val GOOGLE_AD_UNIT_ID_ARTICLE_DETAILS_BOTTOM_BANNER_AD = // 文章详情页底部 Banner 广告单元 ID
    prop("GOOGLE_AD_UNIT_ID_ARTICLE_DETAILS_BOTTOM_BANNER_AD")

// ===================== Android 构建配置 =====================
android {
    namespace        = "com.ryan.wanandroid"
    compileSdk       = 36
    buildToolsVersion= "36.0.0"

    // ---- 默认配置 ----
    defaultConfig {
        applicationId = "com.ryan.wanandroid"
        minSdk        = 24
        targetSdk     = 36
        versionCode   = 91
        versionName   = "2.3.5"
        ndkVersion    = "26.1.10909125"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        multiDexEnabled = true // 方法数超 65535 时启用 MultiDex

        ndk {
            //noinspection ChromeOsAbiSupport
            // 只保留 arm64-v8a，减少 APK 体积；如需兼容 32 位设备可添加 armeabi-v7a
            abiFilters += listOf("arm64-v8a")
        }

        javaCompileOptions {
            annotationProcessorOptions {
                // 开启 Room 增量注解处理，加快编译速度
                arguments["room.incremental"] = "true"
            }
        }
    }

    // ---- 构建功能开关 ----
    buildFeatures {
        viewBinding = true  // 启用 ViewBinding，替代 findViewById
        buildConfig = true  // 启用 BuildConfig，用于注入编译期常量
    }

    // ---- 签名配置 ----
    signingConfigs {
        // Release 签名：使用 local.properties 中的正式签名
        create("release") {
            storeFile     = file(KEYSTORE_FILE)
            storePassword = KEYSTORE_FILE_PASSWORD
            keyAlias      = KEYSTORE_ALIAS
            keyPassword   = KEYSTORE_ALIAS_PASSWORD
        }
        // Debug 签名：与 Release 使用同一签名，方便调试时保持一致性
        named("debug") {
            storeFile     = file(KEYSTORE_FILE)
            storePassword = KEYSTORE_FILE_PASSWORD
            keyAlias      = KEYSTORE_ALIAS
            keyPassword   = KEYSTORE_ALIAS_PASSWORD
        }
    }

    // ---- 构建类型 ----
    buildTypes {
        // Release 构建：关闭混淆（如需上线建议开启 isMinifyEnabled）
        getByName("release") {

            isDebuggable    = false
            isMinifyEnabled = false  // 混淆开关，上线建议设为 true
            isShrinkResources = false // 资源压缩，isMinifyEnabled=true 时才生效
            signingConfig   = signingConfigs.getByName("release")

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "${rootDir}/proguard-rules.pro", // 全局混淆规则
                "proguard-rules.pro"             // 模块级混淆规则
            )

            bundle {
                language {
                    enableSplit = false // 禁止按语言拆分 AAB，确保离线场景语言完整
                }
            }
        }

        // Debug 构建：保留调试符号，不混淆
        getByName("debug") {
            isDebuggable    = true
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig   = signingConfigs.getByName("debug")

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "${rootDir}/proguard-rules.pro",
                "proguard-rules.pro"
            )

            bundle {
                language {
                    enableSplit = false
                }
            }
        }
    }

    // ---- 编译 Java 版本 ----
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // ---- 渠道维度声明 ----
    // 使用 applicationId 维度区分国内版（normal）和 Google Play 版（google）
    flavorDimensions += "applicationId"

    // ---- 渠道配置 ----
    productFlavors {
        // 国内渠道：开启应用内更新功能
        create("normal") {
            dimension     = "applicationId"
            applicationId = "com.ryan.wanandroid"
            buildConfigField("boolean", "ENABLE_IN_APP_UPDATE", "true")
            extra["enableInAppUpdate"] = true
        }
        // Google Play 渠道：关闭应用内更新（Google Play 有自己的更新机制）
        create("google") {
            dimension     = "applicationId"
            applicationId = "com.ryan.droidlab"
            buildConfigField("boolean", "ENABLE_IN_APP_UPDATE", "false")
            extra["enableInAppUpdate"] = false
        }
    }

    // ---- 所有渠道的公共配置 ----
    productFlavors.all {
        // 将广告 App ID 注入 AndroidManifest.xml
        manifestPlaceholders["GOOGLE_AD_APP_ID"] = GOOGLE_AD_APP_ID

        val enableInAppUpdate = extra["enableInAppUpdate"] as Boolean

        // 根据是否开启应用内更新，动态注入对应权限占位符
        // normal 渠道需要安装权限；google 渠道用 INTERNET 权限占位（避免 Manifest 报错）
        manifestPlaceholders["REQUEST_INSTALL_PACKAGES_PERMISSION"] =
            if (enableInAppUpdate) "android.permission.REQUEST_INSTALL_PACKAGES"
            else "android.permission.INTERNET"

        // 万能码相关字段注入到 BuildConfig，运行时读取
        buildConfigField("String", "WANPWD_FORMAT",            "\"$WANPWD_FORMAT\"")
        buildConfigField("String", "WANPWD_PATTERN",           "\"$WANPWD_PATTERN\"")
        buildConfigField("String", "WANPWD_TYPE_QQ",           "\"$WANPWD_TYPE_QQ\"")
        buildConfigField("String", "WANPWD_TYPE_FESTIVAL",     "\"$WANPWD_TYPE_FESTIVAL\"")
        buildConfigField("String", "WANPWD_TYPE_USERPAGE",     "\"$WANPWD_TYPE_USERPAGE\"")
        buildConfigField("String", "WANPWD_TYPE_CDKEY",        "\"$WANPWD_TYPE_CDKEY\"")
        buildConfigField("String", "WANPWD_TYPE_WEB",          "\"$WANPWD_TYPE_WEB\"")
        buildConfigField("String", "WANPWD_TYPE_ABOUTME",      "\"$WANPWD_TYPE_ABOUTME\"")
        buildConfigField("String", "WANPWD_TYPE_CREATE_CDKEY", "\"$WANPWD_TYPE_CREATE_CDKEY\"")

        // 开发者与兑换码配置注入
        buildConfigField("String", "CDKEY_CLASS",  "\"$CDKEY_CLASS\"")
        buildConfigField("String", "DEVELOPER_ID", "\"$DEVELOPER_ID\"")

        // 广告单元 ID 注入到 BuildConfig，便于运行时获取
        buildConfigField(
            "String",
            "GOOGLE_AD_UNIT_ID_ARTICLE_LIST_NATIVE_AD",
            "\"$GOOGLE_AD_UNIT_ID_ARTICLE_LIST_NATIVE_AD\""
        )
        buildConfigField(
            "String",
            "GOOGLE_AD_UNIT_ID_ARTICLE_DETAILS_BOTTOM_BANNER_AD",
            "\"$GOOGLE_AD_UNIT_ID_ARTICLE_DETAILS_BOTTOM_BANNER_AD\""
        )
    }

    // ---- 打包配置 ----
    packaging {
        jniLibs {
            // false = 使用压缩打包（APK 体积更小）；true = 不压缩，安装后直接内存映射执行
            useLegacyPackaging = false
        }
    }

    // ---- Lint 配置 ----
    lint {
        abortOnError = false               // Lint 报错时不中断构建
        disable.add("NullSafeMutableLiveData") // 屏蔽 LiveData 空安全误报
    }

    resourcePrefix = "" // 不限制资源名称前缀

    androidResources {
        generateLocaleConfig = true // 自动生成 locale_config.xml，支持按需语言下载
    }
    ndkVersion = "26.1.10909125"
}

// ===================== Kotlin 编译配置 =====================
kotlin {
    jvmToolchain(17) // 指定 JVM 工具链版本，与 compileOptions 保持一致
}

// ===================== KAPT 配置 =====================
kapt {
    correctErrorTypes = true // 修复注解处理器中的类型错误推断问题，提升 KAPT 兼容性
}

// ===================== 全局依赖排除 =====================
configurations.all {
    // 排除已废弃的 kotlin-android-extensions-runtime，避免与 kotlin-parcelize 冲突
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-android-extensions-runtime")
}

// ===================== SO 文件来源追踪 =====================
// 在 mergeXxxNativeLibs Task 执行前，打印所有参与合并的 .so 文件路径
// 通过路径可判断来源：本地 jniLibs / CMake 编译产物 / AAR 依赖
// 执行方式：./gradlew mergeDebugNativeLibs 或 mergeNormalDebugNativeLibs（多 flavor 时）
allprojects {
    tasks.configureEach {
        if (name.contains("NativeLibs")) {
            doFirst {
                println("------------------- find so files start -------------------")
                inputs.files.forEach { file -> printDir(file) }
                println("------------------- find so files end -------------------")
            }
        }
    }
}

/**
 * 递归遍历目录，打印所有 .so 文件的绝对路径
 * @param file 当前文件或目录
 */
fun printDir(file: File?) {
    if (file == null) return
    when {
        file.isDirectory -> file.listFiles()?.forEach { printDir(it) }
        file.absolutePath.endsWith(".so") -> println("find so file: ${file.absolutePath}")
    }
}

// ===================== 依赖声明 =====================
dependencies {
    // ---- AndroidX 核心 ----
    implementation(libs.androidx.core)
    implementation(libs.androidx.core.ktx)

    // ---- Kotlin ----
    implementation(libs.kotlin.reflect)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    // ---- 项目内模块 ----
//    implementation(project(":basic:core"))
//    implementation(project(":basic:ad"))
//    implementation(project(":basic:net"))

    // ---- AndroidX 组件 ----
    implementation(libs.startup.runtime)         // App Startup 初始化框架
    implementation(libs.cardview)
    implementation(libs.flexbox)
    implementation(libs.webkit)
    implementation(libs.palette)                 // 图片调色板
    implementation(libs.biometric)               // 生物识别
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    kapt(libs.androidx.lifecycle.compiler)
    api (libs.materialprogressbar)

    // ---- UI 组件 ----
    implementation(libs.banner)                  // 轮播图
    implementation(libs.reveallayout)            // 揭示动画布局
    implementation(libs.keyboardcompat)          // 键盘兼容
    implementation(libs.swipelayout)             // 侧滑布局
    implementation(libs.multistateview)          // 多状态视图
    implementation(libs.heartview)               // 点赞动画
    implementation(libs.consecutivescroller)     // 嵌套滚动容器
    implementation(libs.cropimageview)           // 图片裁剪
    api (libs.material)
    // ---- 网络 & 数据 ----
    implementation(libs.persistentcookiejar)     // 持久化 Cookie
    implementation(libs.kotlinx.serialization.json)

    // ---- 本地存储 ----
    implementation(libs.disklrucache)            // 磁盘 LRU 缓存
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    kapt(libs.room.compiler)
    api (libs.roundedimageview)
    api (libs.circleimageview)

    // ---- 图片 ----
    implementation(libs.photoview)               // 手势缩放图片
    api (libs.anypermission)
    // ---- 工具 ----
    implementation(libs.jsoup)                   // HTML 解析
    implementation(libs.mars.xlog)               // 腾讯 Mars 日志库（含 .so）
    implementation(libs.brvah4)                  // BaseRecyclerViewAdapterHelper
    api (libs.shadowlayout)
    api (libs.percentimageview)

    // ---- 二维码扫描（Codex）----
    implementation(libs.codex.core)
    implementation(libs.codex.decorator.gesture)
    implementation(libs.codex.decorator.beep)
    implementation(libs.codex.decorator.finder.wechat)
    implementation(libs.codex.decorator.frozen)
    implementation(libs.codex.decorator.vibrate)
    implementation(libs.codex.processor.zxing)
    
    implementation(libs.androidx.lifecycle.process)
    
    api(libs.glide.okhttp3.integration) {
        isTransitive = false
    }
    
    api (libs.glide)
    kapt(libs.glide.compiler)
    api (libs.play.services.ads)
    api (libs.appcompat)
    implementation (libs.mars.xlog)
    implementation (libs.androidx.core)
    implementation (libs.androidx.core.ktx)
    
    implementation (libs.kotlin.reflect)
    
    implementation (libs.kotlinx.coroutines.core)
    implementation (libs.kotlinx.coroutines.android)

//    api (project(":basic:res"))
    
//    implementation (libs.multidex)
    
    api (libs.localbroadcastmanager)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    kapt(libs.androidx.lifecycle.compiler)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.lifecycle.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.reactivestreams.ktx)
    
    api (libs.eventbus)
    
    api (libs.gson)
    
    api(libs.rxhttp) {
        exclude(group = "com.google.code.gson")
    }
    api (libs.swipeback)
    implementation (libs.mars.xlog)
    implementation (libs.androidx.core)
    implementation (libs.androidx.core.ktx)
    
    implementation (libs.kotlin.reflect)
    
    implementation (libs.kotlinx.coroutines.core)
    implementation (libs.kotlinx.coroutines.android)
    
    api (libs.ponyo.log)
    api(libs.anylayer)
    api (libs.actionbarex)
    api (libs.magicindicator)
    api (libs.brvah2)
    implementation(libs.brvah4)
    api (libs.refresh.layout.kernel)
    api (libs.refresh.header.classics)
    api (libs.refresh.footer.classics)
    
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    implementation(platform(libs.okhttp.bom))
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.alicloud.android.httpdns)
    implementation(libs.persistentcookiejar)
//    implementation(libs.titlebar)
    
    implementation(libs.layer)
}