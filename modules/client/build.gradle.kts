import java.io.OutputStream
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.HexFormat
import java.util.zip.ZipFile
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes.*

buildscript {
    repositories { mavenCentral() }
    dependencies { classpath("org.ow2.asm:asm:9.10.1") }
}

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
val clientJar = minecraftClient.map { it.singleFile }
val adaptedClasses = layout.buildDirectory.dir("generated/renderPearlPlatform")
val adaptRenderPearl = tasks.register("adaptRenderPearl") {
    inputs.files(minecraftClient)
    outputs.dir(adaptedClasses)
    doLast {
        val digest = MessageDigest.getInstance("SHA-1")
        DigestInputStream(clientJar.get().inputStream(), digest).use { it.transferTo(OutputStream.nullOutputStream()) }
        check(HexFormat.of().formatHex(digest.digest()) == minecraftClientSha1) {
            "The Minecraft 26.3 client download failed SHA-1 verification."
        }
        ZipFile(clientJar.get()).use { zip ->
            for (name in renderPearlPlatformClasses) {
                val output = adaptedClasses.get().file("$name.class").asFile
                output.parentFile.mkdirs()
                val bytes = zip.getInputStream(zip.getEntry("$name.class")).use { it.readAllBytes() }
                output.writeBytes(adaptRenderPearlClass(name, bytes))
            }
        }
    }
}
val blaze3dJar = tasks.register<Jar>("blaze3dJar") {
    archiveFileName.set("blaze3d-26.3.jar")
    destinationDirectory.set(layout.buildDirectory.dir("dependencies"))
    val adaptedPaths = renderPearlPlatformClasses.map { "$it.class" }
    from(clientJar.map { zipTree(it) }) {
        include("com/mojang/blaze3d/**", "com/mojang/renderpearl/**", "com/mojang/math/**")
        exclude(adaptedPaths)
    }
    from(adaptRenderPearl) { include(adaptedPaths) }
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
    impl("com.mojang:logging:1.7.12", transitive = true)
    impl("com.mojang:jtracy:1.14.38")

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

val renderPearlVulkan = "com/mojang/renderpearl/backend/vulkan/"
val renderPearlPlatformClasses = listOf(
    "${renderPearlVulkan}VulkanBackend",
    "${renderPearlVulkan}VulkanDevice",
    "${renderPearlVulkan}VulkanGpuTexture",
    "${renderPearlVulkan}VulkanGpuTextureView",
    "${renderPearlVulkan}VulkanInstance",
    "${renderPearlVulkan}VulkanPhysicalDevice",
    "${renderPearlVulkan}VulkanRenderPass",
    "${renderPearlVulkan}VulkanRenderPipeline",
    "${renderPearlVulkan}VulkanTransientMemory",
    "com/mojang/renderpearl/backend/util/TransientBlockAllocator",
    "com/mojang/renderpearl/frontend/FrontendGpuDevice",
)

// The in-game slice uses GLFW and Radiant's process state. The standalone probe uses
// the untouched client JAR. Keep the Vulkan implementation and only redirect its host calls.
fun adaptRenderPearlClass(className: String, bytes: ByteArray): ByteArray {
    val platform = "net/radiant/render/vulkan/RenderPearlPlatform"
    val reader = ClassReader(bytes)
    val writer = ClassWriter(reader, 0)
    reader.accept(object : ClassVisitor(ASM9, writer) {
        override fun visitMethod(access: Int, name: String, descriptor: String, signature: String?, exceptions: Array<out String>?): MethodVisitor {
            // During the pass migration, native draws share RenderPearl's active rendering scope.
            val visibility = if (className == "${renderPearlVulkan}VulkanRenderPass" && name == "commandBuffer") {
                (access and ACC_PRIVATE.inv()) or ACC_PUBLIC
            } else access
            return object : MethodVisitor(ASM9, super.visitMethod(visibility, name, descriptor, signature, exceptions)) {
                override fun visitMethodInsn(opcode: Int, owner: String, method: String, type: String, isInterface: Boolean) {
                    fun hostCall(methodName: String, descriptor: String = type) =
                        super.visitMethodInsn(INVOKESTATIC, platform, methodName, descriptor, false)
                    when ("$owner.$method") {
                        "org/lwjgl/sdl/SDLVulkan.SDL_Vulkan_GetInstanceExtensions" -> hostCall("instanceExtensions")
                        "org/lwjgl/sdl/SDLVulkan.SDL_Vulkan_GetPresentationSupport" ->
                            super.visitMethodInsn(INVOKESTATIC, "org/lwjgl/glfw/GLFWVulkan", "glfwGetPhysicalDevicePresentationSupport", type, false)
                        "com/mojang/blaze3d/platform/NativeLibrariesBootstrap.isVulkanLoaderAvailable" -> hostCall("isVulkanAvailable")
                        "${renderPearlVulkan}VulkanFeatureSets.optionalFeatureSets" -> hostCall("optionalFeatureSets")
                        "${renderPearlVulkan}VulkanDebug.chainCreateInfo" -> hostCall("chainCreateInfo", "(L$owner;" + type.substring(1))
                        "${renderPearlVulkan}VulkanConst.toVk" -> when (className) {
                            "${renderPearlVulkan}VulkanGpuTexture" -> hostCall("imageFormat")
                            "${renderPearlVulkan}VulkanGpuTextureView" -> hostCall("viewFormat")
                            else -> super.visitMethodInsn(opcode, owner, method, type, isInterface)
                        }
                        "org/lwjgl/vulkan/VkImageCreateInfo.flags" -> hostCall("imageFlags", "(L$owner;" + type.substring(1))
                        "org/lwjgl/vulkan/VkPipelineRenderingCreateInfoKHR.pColorAttachmentFormats" ->
                            hostCall("pipelineColorFormats", "(L$owner;" + type.substring(1))
                        "org/lwjgl/vulkan/VkPipelineRenderingCreateInfoKHR.depthAttachmentFormat" ->
                            hostCall("pipelineDepthFormat", "(L$owner;" + type.substring(1))
                        "org/lwjgl/vulkan/VkPipelineViewportStateCreateInfo.viewportCount" ->
                            hostCall("pipelineViewportCount", "(L$owner;" + type.substring(1))
                        "org/lwjgl/vulkan/VkPipelineRasterizationStateCreateInfo.lineWidth" ->
                            hostCall("pipelineLineWidth", "(L$owner;" + type.substring(1))
                        "net/minecraft/util/Util.isAppleSiliconMac" -> hostCall("isAppleSiliconMac")
                        "net/minecraft/util/Util.getPlatform" -> super.visitMethodInsn(INVOKESTATIC, "org/lwjgl/system/Platform", "get", "()Lorg/lwjgl/system/Platform;", false)
                        "net/minecraft/SharedConstants.getCurrentVersion" -> hostCall("applicationVersion", "()I")
                        "net/minecraft/WorldVersion.dataVersion", "net/minecraft/world/level/storage/DataVersion.version" -> Unit
                        "net/minecraft/util/Mth.log2" -> hostCall("log2")
                        "net/minecraft/util/Mth.roundToward" -> hostCall("roundToward")
                        else -> super.visitMethodInsn(opcode, owner, method, type, isInterface)
                    }
                }

                override fun visitFieldInsn(opcode: Int, owner: String, name: String, descriptor: String) {
                    when ("$owner.$name") {
                        "net/minecraft/util/Util\$OS.OSX" -> super.visitFieldInsn(GETSTATIC, "org/lwjgl/system/Platform", "MACOSX", "Lorg/lwjgl/system/Platform;")
                        "net/minecraft/SharedConstants.IS_RUNNING_IN_IDE" -> super.visitInsn(ICONST_0)
                        else -> super.visitFieldInsn(opcode, owner, name, descriptor)
                    }
                }
            }
        }
    }, 0)
    return writer.toByteArray()
}
