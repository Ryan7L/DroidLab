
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
include (":basic:core")
include (":basic:utils")
include (":basic:ui")
include (":basic:res")
include (":basic:l10n")
include (":component:ad")
