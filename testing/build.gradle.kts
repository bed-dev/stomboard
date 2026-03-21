import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    kotlin("jvm") version "2.2.20"
}

val minestomVersion = "2026.03.03-1.21.11"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

repositories {
    mavenCentral()
    maven("https://jitpack.io")
    maven("https://mvn.utf.lol/releases") { name = "utfRepo" }
    maven(url = "https://central.sonatype.com/repository/maven-snapshots/") {
        content {
            includeModule("net.minestom", "minestom")
            includeModule("net.minestom", "testing")
        }
    }
    maven("https://repo.codemc.io/repository/maven-public/")
}

dependencies {
    implementation(project(":"))
    implementation(kotlin("stdlib"))
    implementation("net.minestom:minestom:${minestomVersion}")

    // Console logging backend for the local demo server.
    runtimeOnly("org.slf4j:slf4j-simple:2.0.17")
}

tasks {
    withType<JavaCompile>().configureEach {
        options.release.set(25)
        options.encoding = "UTF-8"
        options.compilerArgs.add("-parameters")
    }

    withType<KotlinCompile>().configureEach {
        jvmTargetValidationMode.set(org.jetbrains.kotlin.gradle.dsl.jvm.JvmTargetValidationMode.WARNING)
        compilerOptions {
            jvmTarget.set(JvmTarget.fromTarget("24"))
        }
    }

    register<JavaExec>("runTestServer") {
        group = "application"
        description = "Runs the local Minestom test server entry point"
        classpath = sourceSets.main.get().runtimeClasspath
        mainClass.set("codes.bed.minestom.sidebars.testing.TestServer")

        systemProperty("org.slf4j.simpleLogger.showDateTime", "true")
        systemProperty("org.slf4j.simpleLogger.dateTimeFormat", "HH:mm:ss")
        systemProperty("org.slf4j.simpleLogger.showThreadName", "false")
        systemProperty("org.slf4j.simpleLogger.defaultLogLevel", "info")
    }
}

