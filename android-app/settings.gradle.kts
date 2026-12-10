pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    // 컴퓨터에 JDK 17이 없으면 Gradle이 받아 와요 (app 모듈의 jvmToolchain(17))
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // 카카오 SDK (com.kakao.sdk:v2-user)
        maven("https://devrepo.kakao.com/nexus/content/groups/public/")
    }
}

rootProject.name = "kkulevel"
include(":app")
