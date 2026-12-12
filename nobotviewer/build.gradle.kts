import org.gradle.jvm.toolchain.JavaLanguageVersion

plugins {
    application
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
    implementation("dev.flanegan.nobot:nobotcore")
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
