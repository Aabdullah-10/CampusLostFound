plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(ktorLibs.plugins.ktor)
    alias(libs.plugins.kotlin.serialization)
}

group = "com.campuslostfound"
version = "1.0.0-SNAPSHOT"

application {
    mainClass = "com.campuslostfound.backend.ApplicationKt"
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(ktorLibs.server.core)
    implementation(ktorLibs.server.netty)
    implementation(ktorLibs.server.contentNegotiation)
    implementation(ktorLibs.serialization.kotlinx.json)
    implementation(ktorLibs.server.statusPages)
    implementation(libs.logback.classic)
    implementation(libs.mssql.jdbc)
    implementation(libs.hikari.cp)
    implementation(libs.jbcrypt)
    implementation(libs.jakarta.mail.api)
    implementation(libs.angus.mail)

    testImplementation(kotlin("test"))
    testImplementation(ktorLibs.server.testHost)
}
