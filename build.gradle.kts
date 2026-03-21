import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    kotlin("jvm") version "2.2.20"
    `maven-publish`
}

val minestomVersion = "2026.03.03-1.21.11"
val minecraftVersion = minestomVersion.substringAfter('-')
val libraryVersion = "0.1.1"

group = "codes.bed"
version = "${libraryVersion}-${minecraftVersion}-DEV"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
    withSourcesJar()
    withJavadocJar()
}

publishing {
    publications {
        create<MavenPublication>("gpr") {
            from(components["java"])
        }
    }
    repositories {
        mavenLocal()
    }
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
    // Kotlin
    implementation(kotlin("stdlib"))

    // Minestom Core
    compileOnly("net.minestom:minestom:${minestomVersion}")
}

tasks {
    withType<JavaCompile>().configureEach {
        options.release.set(25)
        options.encoding = "UTF-8"
        options.compilerArgs.addAll(
            listOf(
                "-parameters"
            )
        )
    }

    withType<KotlinCompile>().configureEach {
        // Kotlin currently emits up to JVM 24 bytecode, so keep validation non-fatal
        // while Java sources and runtime target Java 25.
        jvmTargetValidationMode.set(org.jetbrains.kotlin.gradle.dsl.jvm.JvmTargetValidationMode.WARNING)
        compilerOptions {
            // Kotlin currently emits up to JVM 24 bytecode; Java sources still target Java 25.
            jvmTarget.set(JvmTarget.fromTarget("24"))
            freeCompilerArgs.addAll(
                listOf(
                    "-Xcontext-receivers"
                )
            )
        }
    }
}