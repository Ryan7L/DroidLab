include(":basic:net")

pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/jcenter")
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/jcenter")
        maven("https://jitpack.io")
        maven("https://maven.aliyun.com/repository/jcenter")
        maven {
            url = uri("http://maven.aliyun.com/nexus/content/repositories/releases/")
            name = "aliyun"
            isAllowInsecureProtocol = true
        }
        maven("https://gitee.com/goweii/maven-repository/raw/master/releases/")
    }
}
include (":app")
//include (":basic:core")
//include (":basic:utils")
//include (":basic:ui")
include (":basic:res")
//include (":basic:l10n")
//include (":basic:ad")
