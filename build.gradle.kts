plugins {
    kotlin("jvm") version "2.4.0"
    kotlin("plugin.serialization") version "2.4.0"

    id("org.graalvm.buildtools.native") version "0.10.6"
    id("com.gradleup.shadow") version "9.3.0"


    application
}

group = "noonewastaken.klock"
version = "1.0.0"

// The About screen shows the version, so generate it rather than keeping a second copy in source.
val generateBuildInfo by tasks.registering {
    val outputDir = layout.buildDirectory.dir("generated/buildinfo")
    val buildVersion = version.toString()

    inputs.property("version", buildVersion)
    outputs.dir(outputDir)

    doLast {
        val packageDir = outputDir.get().asFile.resolve("noonewastaken/klock")
        packageDir.mkdirs()
        packageDir.resolve("BuildInfo.kt").writeText(
            """
            package noonewastaken.klock

            const val KLOCK_VERSION = "$buildVersion"
            """.trimIndent() + "\n"
        )
    }
}

kotlin.sourceSets.named("main") {
    kotlin.srcDir(generateBuildInfo)
}

repositories {
    mavenCentral()
    maven {
        url = uri("https://central.sonatype.com/repository/maven-snapshots/")
        mavenContent {
            snapshotsOnly()
        }

    }
}

application {
    mainClass = "noonewastaken.klock.MainKt"
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

tasks.withType<JavaExec>().configureEach {
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}

tasks.shadowJar {
    manifest {
        attributes["Enable-Native-Access"] = "ALL-UNNAMED"
    }
}

dependencies {
    implementation(platform("dev.tamboui:tamboui-bom:0.5.0-SNAPSHOT"))
    implementation("dev.tamboui:tamboui-tui:0.5.0-SNAPSHOT")
    implementation("dev.tamboui:tamboui-css:0.5.0-SNAPSHOT")
    implementation("dev.tamboui:tamboui-widgets:0.5.0-SNAPSHOT")
//    implementation("dev.tamboui:tamboui-jline3-backend")
    implementation("dev.tamboui:tamboui-panama-backend")

    implementation("com.github.ajalt.clikt:clikt:5.0.1")
    implementation("com.github.ajalt.mordant:mordant:3.0.2")
    implementation("com.github.ajalt.mordant:mordant-coroutines:3.0.2")

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")

    implementation("org.bouncycastle:bcprov-jdk18on:1.84")
    implementation("com.jsoizo:kotlin-csv:2.0.0")
}

kotlin {
    jvmToolchain(25)
}

graalvmNative {
    binaries {
        named("main") {
            imageName.set("klock")
            mainClass.set("noonewastaken.klock.MainKt")
            buildArgs.add("--no-fallback")
            buildArgs.add("--enable-native-access=ALL-UNNAMED")
            buildArgs.add("-Dfile.encoding=UTF-8")
            buildArgs.add("-Dstdout.encoding=UTF-8")
            buildArgs.add("-Dstderr.encoding=UTF-8")
            buildArgs.add("-H:+AddAllCharsets")
            buildArgs.add("-H:+ReportExceptionStackTraces")
            buildArgs.add("-H:+SharedArenaSupport")
        }
    }
}