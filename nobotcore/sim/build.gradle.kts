plugins {
    `java-library`
    `maven-publish`
}

dependencies {
    api(project(":core"))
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

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
        }
    }
}
