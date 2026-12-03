import java.io.OutputStream
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.HexFormat

plugins {
    id("java-library")
}

repositories {
    exclusiveContent {
        forRepository {
            ivy {
                name = "MojangClientDownloads"
                url = uri("https://piston-data.mojang.com")
                patternLayout { artifact("v1/objects/[revision]/client.[ext]") }
                metadataSources { artifact() }
            }
        }
        filter { includeModule("com.mojang", "minecraft-client") }
    }
}

val minecraftClientSha1 = "e877b6a07acd633fb3bb475002175cec036e7b87"
val minecraftClientDependency = configurations.dependencyScope("minecraftClientDependency")
val minecraftClient = configurations.resolvable("minecraftClient") {
    extendsFrom(minecraftClientDependency.get())
}
val renderPearlProbe = sourceSets.create("renderPearlProbe")
configurations.named(renderPearlProbe.implementationConfigurationName) {
    extendsFrom(minecraftClientDependency.get())
}
val blaze3dJar = tasks.register<Jar>("blaze3dJar") {
    archiveFileName.set("blaze3d-26.3.jar")
    destinationDirectory.set(layout.buildDirectory.dir("dependencies"))
    inputs.files(minecraftClient)
    val clientJar = minecraftClient.map { it.singleFile }
    from(clientJar.map { zipTree(it) }) {
        include("com/mojang/blaze3d/**", "com/mojang/renderpearl/**", "com/mojang/math/**")
    }
    doFirst {
        val digest = MessageDigest.getInstance("SHA-1")
        DigestInputStream(clientJar.get().inputStream(), digest).use { it.transferTo(OutputStream.nullOutputStream()) }
        check(HexFormat.of().formatHex(digest.digest()) == minecraftClientSha1) {
            "The Minecraft 26.3 client download failed SHA-1 verification."
        }
    }
}

dependencies {
    // Pinned download from the 26.3 launcher version metadata.
    add(minecraftClientDependency.name, "com.mojang:minecraft-client:$minecraftClientSha1")
    implementation(files(blaze3dJar))

    // Run the probe with the full modern client in a separate JVM. Its Minecraft
    // classes and LWJGL natives must resolve independently of Radiant's runtime.
    add(renderPearlProbe.implementationConfigurationName, "org.joml:joml:1.10.9")
    add(renderPearlProbe.runtimeOnlyConfigurationName, "org.apache.logging.log4j:log4j-slf4j2-impl:2.26.0")
    listOf(
        "com.google.code.gson:gson:2.14.0",
        "com.google.guava:guava:33.6.0-jre",
        "com.mojang:authlib:10.0.77",
        "com.mojang:brigadier:1.3.11",
        "com.mojang:datafixerupper:10.0.21",
        "com.mojang:jtracy:1.14.38",
        "com.mojang:logging:1.7.12",
        "commons-io:commons-io:2.20.0",
        "io.netty:netty-codec-base:4.2.16.Final",
        "it.unimi.dsi:fastutil:8.5.18",
        "org.apache.commons:commons-lang3:3.20.0",
    ).forEach { add(renderPearlProbe.runtimeOnlyConfigurationName, it) }

    val probeNatives = rootProject.extra["lwjglNatives"] as String
    val probeLwjgl = "3.4.3"
    listOf("lwjgl", "lwjgl-sdl", "lwjgl-opengl", "lwjgl-openal", "lwjgl-stb", "lwjgl-shaderc", "lwjgl-spvc", "lwjgl-vma", "lwjgl-freetype")
        .forEach { module ->
            val version = if (module == "lwjgl-freetype") "$probeLwjgl-mojang-2.15.0" else probeLwjgl
            add(renderPearlProbe.implementationConfigurationName, "org.lwjgl:$module:$version")
            add(renderPearlProbe.runtimeOnlyConfigurationName, "org.lwjgl:$module:$version:$probeNatives")
        }
    add(renderPearlProbe.implementationConfigurationName, "org.lwjgl:lwjgl-vulkan:$probeLwjgl")

    val nettyVer = libs.versions.netty.get()
    val lwjglVer = libs.versions.lwjgl.get()

    @Suppress("UNCHECKED_CAST")
    val lwjglModules = rootProject.extra["lwjglModules"] as List<String>

    // --- Networking (Netty Core & Native Transports) ---
    val nettyModules = listOf("buffer", "handler", "transport", "common", "codec")
    val nettyNatives = listOf("linux-x86_64", "linux-aarch_64", "osx-x86_64", "osx-aarch_64")

    nettyModules.forEach { module ->
        impl("io.netty:netty-$module:$nettyVer", transitive = true)
    }

    nettyNatives.forEach { arch ->
        val prefix = if (arch.startsWith("linux")) "epoll" else "kqueue"
        impl("io.netty:netty-transport-native-$prefix:$nettyVer:$arch", transitive = true)
    }

    // --- Graphics & Math ---
    lwjglModules.forEach { module ->
        impl("org.lwjgl:$module:$lwjglVer")
    }
    impl("org.lwjgl:lwjgl-vulkan:$lwjglVer")
    impl(libs.joml)

    // --- Collections & Utilities ---
    impl(libs.guava, transitive = true)
    impl(libs.fastutil)
    impl(libs.icu4j)
    impl(libs.jopt.simple)

    // --- Mojang & JSON ---
    impl(libs.authlib)
    impl(libs.gson)

    // --- Apache Commons ---
    impl(libs.commons.lang3)
    impl(libs.commons.compress)
    impl(libs.commons.text)
    impl(libs.commons.io)
    impl(libs.commons.codec)

    // --- Logger ---
    impl(libs.slf4j.api)
}

tasks.register<JavaExec>("runRenderPearlProbe") {
    group = "verification"
    description = "Verify an offscreen color and depth target using the Minecraft 26.3 Vulkan backend."
    dependsOn(blaze3dJar)
    classpath = renderPearlProbe.runtimeClasspath
    mainClass.set("net.radiant.render.probe.RenderPearlOffscreenProbe")
    workingDir = layout.buildDirectory.dir("renderPearlProbe").get().asFile
    javaLauncher.set(javaToolchains.launcherFor(java.toolchain))
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    if (System.getProperty("os.name").startsWith("Mac OS X")) {
        jvmArgs("-XstartOnFirstThread")
    }
    doFirst { workingDir.mkdirs() }
}

fun DependencyHandler.impl(notation: String, transitive: Boolean = false) {
    api(notation) {
        isTransitive = transitive
    }
}

fun DependencyHandler.impl(notation: Provider<*>, transitive: Boolean = false) {
    api(notation) {
        isTransitive = transitive
    }
}
