plugins {
    kotlin("jvm") version "2.0.0"
    `maven-publish`
}

group = "io.github.bed"
version = "0.1.0"

repositories {
    mavenCentral()
    maven("https://repo.spongepowered.org/repository/maven-public/")
}

dependencies {
    implementation(kotlin("stdlib"))
    compileOnly("net.minestom:minestom-snapshots:39d445482f")
}

kotlin {
    jvmToolchain(21)
}

java {
    withSourcesJar()
    withJavadocJar()
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
            artifactId = "stomboard"
        }
    }
}