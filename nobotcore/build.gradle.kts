import java.io.File

plugins {
    id("eclipse")
}

val wpilibYear = "2027_alpha7"
val operatingSystem = System.getProperty("os.name").lowercase()
val wpilibHome = when {
    operatingSystem.contains("win") -> File(
        System.getenv("PUBLIC") ?: "C:\\Users\\Public",
        "wpilib/$wpilibYear",
    )
    operatingSystem.contains("linux") -> {
        val xdgDataHome = System.getenv("XDG_DATA_HOME")
            ?.takeIf { it.isNotBlank() && File(it).isAbsolute }
            ?: File(System.getProperty("user.home"), ".local/share").path
        File(xdgDataHome, "wpilib/$wpilibYear")
    }
    else -> File(System.getProperty("user.home"), ".wpilib/$wpilibYear")
}

allprojects {
    group = "dev.flanegan.nobot"
    version = "1.0.0"

    repositories {
        mavenCentral()
        maven("https://repo.clojars.org")
        maven { url = uri(File(wpilibHome, "maven")) }
        maven("https://frcmaven.wpi.edu/artifactory/development/")
        maven("https://frcmaven.wpi.edu/artifactory/release/")
    }
}

subprojects {
    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }

    plugins.withId("java-library") {
        pluginManager.apply("eclipse")
    }
}
