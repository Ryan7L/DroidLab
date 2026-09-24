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
        maven("https://jitpack.io")
        maven("https://gitee.com/goweii/maven-repository/raw/master/releases/")
        maven("https://s01.oss.sonatype.org/content/groups/public")
    }
    versionCatalogs{
        create("devLibs"){
            from(files("gradle/devLibs.versions.toml"))
        }
    }
    
}
include(":app")
include(":droidlab")
include(":dev")
