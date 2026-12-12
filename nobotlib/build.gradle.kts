import java.io.File

plugins {
    id("eclipse")
    id("com.diffplug.spotless") version "8.6.0"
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
    apply(plugin = "com.diffplug.spotless")
    group = "dev.flanegan.nobot"
    version = "1.0.0"

    repositories {
        mavenCentral()
        maven("https://repo.clojars.org")
        maven { url = uri(File(wpilibHome, "maven")) }
        maven("https://frcmaven.wpi.edu/artifactory/development/")
        maven("https://frcmaven.wpi.edu/artifactory/release/")
    }

    // Spotless formatting
    plugins.withId("java") {
        tasks.named("compileJava") {
            dependsOn("spotlessApply")
        }
    }
    spotless {
        setEnforceCheck(false)
        java {
            target(
                fileTree(".") {
                    include("**/*.java")
                    exclude("**/build/**", "**/build-*/**")
                },
            )
            toggleOffOn()
            googleJavaFormat()
            removeUnusedImports()
            trimTrailingWhitespace()
            endWithNewline()
        }
        groovyGradle {
            target(
                fileTree(".") {
                    include("**/*.gradle")
                    exclude("**/build/**", "**/build-*/**")
                },
            )
            greclipse()
            leadingTabsToSpaces(4)
            trimTrailingWhitespace()
            endWithNewline()
        }
        json {
            target(
                fileTree(".") {
                    include("**/*.json")
                    exclude("**/build/**", "**/build-*/**", ".wpilib/**")
                },
            )
            gson().indentWithSpaces(2)
        }
        format("misc") {
            target(
                fileTree(".") {
                    include("**/*.md", "**/.gitignore")
                    exclude("**/build/**", "**/build-*/**")
                },
            )
            trimTrailingWhitespace()
            leadingTabsToSpaces(2)
            endWithNewline()
        }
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
