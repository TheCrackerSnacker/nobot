import org.gradle.jvm.toolchain.JavaLanguageVersion

plugins {
    application
    id("com.diffplug.spotless") version "8.6.0"
}

group = "dev.flanegan.nobot"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.clojars.org")
}

val lwjglVersion = libs.versions.lwjgl.get()
val lwjglNatives = when {
    System.getProperty("os.name").lowercase().contains("win") -> "natives-windows"
    System.getProperty("os.name").lowercase().contains("mac") &&
            System.getProperty("os.arch").lowercase() in setOf("aarch64", "arm64") ->
        "natives-macos-arm64"
    System.getProperty("os.name").lowercase().contains("mac") -> "natives-macos"
    System.getProperty("os.name").lowercase().contains("linux") -> "natives-linux"
    else -> throw GradleException("Unsupported operating system for the viewer")
}

dependencies {
    implementation("dev.flanegan.nobot:sim")
    implementation(libs.lwjgl)
    implementation(libs.lwjgl.glfw)
    implementation(libs.lwjgl.opengl)

    runtimeOnly("org.lwjgl:lwjgl:$lwjglVersion:$lwjglNatives")
    runtimeOnly("org.lwjgl:lwjgl-glfw:$lwjglVersion:$lwjglNatives")
    runtimeOnly("org.lwjgl:lwjgl-opengl:$lwjglVersion:$lwjglNatives")
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

application {
    mainClass = "dev.flanegan.nobot.viewer.NobotViewerApp"
}

tasks.register<JavaExec>("viewerSmoke") {
    group = "verification"
    description = "Opens an invisible OpenGL context and renders a small test scene."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("dev.flanegan.nobot.viewer.NobotViewerApp")
    args(
        "--model",
        layout.projectDirectory.file("src/test/resources/viewer-smoke.xml").asFile.absolutePath,
        "--no-motors",
        "--hidden",
        "--frames",
        "3",
    )
}

// Spotless formatting
tasks.named("compileJava") {
    dependsOn("spotlessApply")
}
spotless {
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

