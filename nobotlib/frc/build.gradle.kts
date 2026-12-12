import org.gradle.plugins.ide.eclipse.model.Classpath
import org.gradle.plugins.ide.eclipse.model.EclipseModel
import org.gradle.plugins.ide.eclipse.model.ProjectDependency

plugins {
    `java-library`
    `maven-publish`
}

repositories {
    maven("https://maven.revrobotics.com/")
    maven("https://maven.ctr-electronics.com/release/")
}

dependencies {
    api(project(":core"))
    compileOnly(project(":sim"))
    compileOnly(libs.wpilibj.java)
    compileOnly(libs.wpilib.units)
    compileOnlyApi(libs.wpimath.java)
    compileOnlyApi(libs.wpiutil.java)
    compileOnlyApi(libs.wpilib.telemetry.java)
    compileOnlyApi(libs.revlib.java)
    compileOnlyApi(libs.phoenix6.wpiapi.java)
    implementation(libs.jackson.databind)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.wpilibj.java)
    testImplementation(libs.wpilib.units)
    testImplementation(libs.wpimath.java)
    testImplementation(libs.wpiutil.java)
    testImplementation(libs.wpilib.telemetry.java)
    testImplementation(libs.revlib.java)
    testImplementation(libs.phoenix6.wpiapi.java)
    testImplementation(libs.quickbuf.runtime)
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

// Workaround Gradle bug so that LSP detects sim project properly
extensions.configure<EclipseModel> {
    project {
        referencedProjects = setOf("core", "sim")
    }
    classpath {
        file {
            whenMerged {
                // JDT does not add compileOnly project dependencies to Eclipse's classpath.
                val classpath = this as Classpath
                val simProjectIsPresent = classpath.entries
                    .filterIsInstance<ProjectDependency>()
                    .any { dependency -> dependency.path == "/sim" }
                if (!simProjectIsPresent) {
                    classpath.entries.add(ProjectDependency("/sim"))
                }
            }
        }
    }
}
