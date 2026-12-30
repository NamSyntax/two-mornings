plugins {
    kotlin("jvm") version "2.5.0"
    kotlin("plugin.serialization") version "2.5.0"
    application
}

repositories { mavenCentral() }

kotlin {
    jvmToolchain(17)
    sourceSets.main { kotlin.srcDir("../shared/src/main/kotlin") }
}

application { mainClass = "dev.namsyntax.twomornings.server.MainKt" }

val ktor = "3.6.3"

dependencies {
    implementation("io.ktor:ktor-server-cio:$ktor")
    implementation("io.ktor:ktor-server-content-negotiation:$ktor")
    implementation("io.ktor:ktor-serialization-kotlinx-json:$ktor")
    implementation("io.ktor:ktor-server-status-pages:$ktor")
    implementation("io.ktor:ktor-server-body-limit:$ktor")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("com.google.firebase:firebase-admin:9.12.0")
    implementation("com.zaxxer:HikariCP:7.1.0")
    implementation("org.postgresql:postgresql:42.7.15")
    runtimeOnly("org.slf4j:slf4j-simple:2.0.20")

    testImplementation(kotlin("test-junit"))
    testImplementation("io.ktor:ktor-server-test-host:$ktor")
    testImplementation("io.zonky.test:embedded-postgres:2.2.3")
    testImplementation(platform("io.zonky.test.postgres:embedded-postgres-binaries-bom:18.7.0"))
}
