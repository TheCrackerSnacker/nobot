pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

rootProject.name = "nobotviewer"

includeBuild("../nobotcore") {
    name = "nobot"
}
