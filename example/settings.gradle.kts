pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        maven("https://repo.clojars.org")
    }
}

includeBuild("../nobotcore")
