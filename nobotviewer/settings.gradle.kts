pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

rootProject.name = "nobotviewer"

includeBuild("../nobotlib") {
    name = "nobot"
}
