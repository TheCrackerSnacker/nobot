import org.gradle.jvm.toolchain.JavaLanguageVersion

plugins {
    `java-library`
}

group = "dev.flanegan.nobot"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.clojars.org")
}

dependencies {
    api(libs.mujoco.java)
    api(libs.javacpp)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

tasks.test {
    useJUnitPlatform()
}
