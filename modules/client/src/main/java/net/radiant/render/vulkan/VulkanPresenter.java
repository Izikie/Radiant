package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.GpuFence;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import net.radiant.util.NativeImage;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static org.lwjgl.glfw.GLFW.GLFW_ICONIFIED;
import static org.lwjgl.glfw.GLFW.GLFW_TRUE;
import static org.lwjgl.glfw.GLFW.glfwGetFramebufferSize;
import static org.lwjgl.glfw.GLFW.glfwGetWindowAttrib;
import static org.lwjgl.glfw.GLFWVulkan.*;
import static org.lwjgl.vulkan.EXTDebugUtils.*;
import static org.lwjgl.vulkan.KHRSurface.*;
import static org.lwjgl.vulkan.KHRSwapchain.*;
import static org.lwjgl.vulkan.VK10.*;
import static org.lwjgl.vulkan.KHRSynchronization2.VK_PIPELINE_STAGE_2_ALL_COMMANDS_BIT_KHR;

/** Owns the surface, graphics queue and swapchain on the presentation thread. */
public final class VulkanPresenter implements AutoCloseable {
    private final Thread owner = Thread.currentThread();
    private final long window;
    private final VulkanScene scene;
    private final boolean frameCaptureEnabled;
    private final AtomicInteger validationErrors = new AtomicInteger();
    private GpuDevice renderPearl;
    private VulkanCommandEncoder encoder;
    private VkInstance instance;
    private VkDebugUtilsMessengerCallbackEXT debugCallback;
    private long debugMessenger;
    private long surface;
    private VkPhysicalDevice physicalDevice;
    private VkDevice device;
    private VkQueue queue;
    private long commandPool;
    private VkCommandBuffer commands;
    private long imageAvailable;
    private GpuFence frameFence;
    private long swapchain;
    private long[] images;
    private VulkanRenderTarget colorTarget;
    private VulkanRenderTarget auxiliaryColorTarget;
    private boolean mainColorReady;
    private long[] renderFinished;
    private int framebufferWidth;
    private int framebufferHeight;
    private int imageWidth;
    private int imageHeight;
    private int colorImageFormat;
    private int pipelineFormat;
    private boolean srgbSurface;
    private boolean swapchainReadable;
    private VulkanRenderTarget depth;

    VulkanPresenter(long window, VulkanScene scene, boolean frameCaptureEnabled) {
        this.window = window;
        this.scene = scene;
        this.frameCaptureEnabled = frameCaptureEnabled;
    }

    public void initialize(boolean validation) {
        requireOwner();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            renderPearl = RenderPearlPlatform.createDevice(validation);
            var backend = RenderPearlPlatform.backend(renderPearl);
            instance = backend.instance().vkInstance();
            encoder = backend.createCommandEncoder();
            device = backend.vkDevice();
            physicalDevice = device.getPhysicalDevice();
            queue = backend.graphicsQueue().vkQueue();
            if (validation) createDebugMessenger(stack);

            LongBuffer handle = stack.mallocLong(1);
            check(glfwCreateWindowSurface(instance, window, null, handle), "create window surface");
            surface = handle.get(0);
            int queueFamily = backend.graphicsQueue().queueFamilyIndex();
            IntBuffer supported = stack.mallocInt(1);
            check(vkGetPhysicalDeviceSurfaceSupportKHR(physicalDevice, queueFamily, surface, supported), "query surface support");
            if (supported.get(0) == VK_FALSE) {
                throw new IllegalStateException("RenderPearl's graphics queue cannot present to the GLFW surface");
            }
            createFrameResources(stack, queueFamily);
            scene.initialize(backend, commands);
        }
    }

    private void createDebugMessenger(MemoryStack stack) {
        debugCallback = VkDebugUtilsMessengerCallbackEXT.create((severity, type, data, user) -> {
            validationErrors.incrementAndGet();
            System.err.println(VkDebugUtilsMessengerCallbackDataEXT.create(data).pMessageString());
            return VK_FALSE;
        });
        var debug = VkDebugUtilsMessengerCreateInfoEXT.calloc(stack).sType$Default()
                .messageSeverity(VK_DEBUG_UTILS_MESSAGE_SEVERITY_ERROR_BIT_EXT)
                .messageType(VK_DEBUG_UTILS_MESSAGE_TYPE_GENERAL_BIT_EXT | VK_DEBUG_UTILS_MESSAGE_TYPE_VALIDATION_BIT_EXT
                        | VK_DEBUG_UTILS_MESSAGE_TYPE_PERFORMANCE_BIT_EXT)
                .pfnUserCallback(debugCallback);
        LongBuffer handle = stack.mallocLong(1);
        check(vkCreateDebugUtilsMessengerEXT(instance, debug, null, handle), "create Vulkan debug messenger");
        debugMessenger = handle.get(0);
    }

    private void createFrameResources(MemoryStack stack, int queueFamily) {
        LongBuffer handle = stack.mallocLong(1);
        VkCommandPoolCreateInfo poolInfo = VkCommandPoolCreateInfo.calloc(stack).sType$Default()
                .queueFamilyIndex(queueFamily).flags(VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT);
        check(vkCreateCommandPool(device, poolInfo, null, handle), "create command pool");
        commandPool = handle.get(0);
        VkCommandBufferAllocateInfo commandInfo = VkCommandBufferAllocateInfo.calloc(stack).sType$Default()
                .commandPool(commandPool).level(VK_COMMAND_BUFFER_LEVEL_PRIMARY).commandBufferCount(1);
        PointerBuffer pointer = stack.mallocPointer(1);
        check(vkAllocateCommandBuffers(device, commandInfo, pointer), "allocate command buffer");
        commands = new VkCommandBuffer(pointer.get(0), device);
        imageAvailable = createSemaphore(stack, handle);
    }

    private long createSemaphore(MemoryStack stack, LongBuffer handle) {
        VkSemaphoreCreateInfo info = VkSemaphoreCreateInfo.calloc(stack).sType$Default();
        check(vkCreateSemaphore(device, info, null, handle), "create semaphore");
        return handle.get(0);
    }

    private void createSwapchain(MemoryStack stack, int width, int height) {
        VkSurfaceCapabilitiesKHR caps = VkSurfaceCapabilitiesKHR.malloc(stack);
        check(vkGetPhysicalDeviceSurfaceCapabilitiesKHR(physicalDevice, surface, caps), "query surface capabilities");
        if ((caps.supportedUsageFlags() & VK_IMAGE_USAGE_TRANSFER_DST_BIT) == 0) {
            throw new IllegalStateException("Vulkan surface does not support receiving terrain blits");
        }
        IntBuffer count = stack.mallocInt(1);
        check(vkGetPhysicalDeviceSurfaceFormatsKHR(physicalDevice, surface, count, null), "count surface formats");
        if (count.get(0) == 0) {
            throw new IllegalStateException("Vulkan surface has no supported formats");
        }
        VkSurfaceFormatKHR.Buffer formats = VkSurfaceFormatKHR.malloc(count.get(0), stack);
        check(vkGetPhysicalDeviceSurfaceFormatsKHR(physicalDevice, surface, count, formats), "query surface formats");
        VkSurfaceFormatKHR format = formats.get(0);
        for (int i = 0; i < count.get(0); i++) {
            VkSurfaceFormatKHR candidate = formats.get(i);
            if (candidate.colorSpace() == VK_COLOR_SPACE_SRGB_NONLINEAR_KHR) {
                // Legacy OpenGL blends directly in the encoded color space used by Minecraft's textures.
                if (candidate.format() == VK_FORMAT_B8G8R8A8_UNORM) {
                    format = candidate;
                    break;
                }
                if (candidate.format() == VK_FORMAT_R8G8B8A8_UNORM
                        || (candidate.format() == VK_FORMAT_B8G8R8A8_SRGB && format.format() != VK_FORMAT_R8G8B8A8_UNORM)) {
                    format = candidate;
                }
            }
        }
        int imageCount = caps.minImageCount() + 1;
        if (caps.maxImageCount() != 0) {
            imageCount = Math.min(imageCount, caps.maxImageCount());
        }
        int imageFormat = format.format() == VK_FORMAT_UNDEFINED ? VK_FORMAT_B8G8R8A8_UNORM : format.format();
        VkFormatProperties features = VkFormatProperties.malloc(stack);
        vkGetPhysicalDeviceFormatProperties(physicalDevice, imageFormat, features);
        int required = VK_FORMAT_FEATURE_BLIT_SRC_BIT | VK_FORMAT_FEATURE_BLIT_DST_BIT | VK_FORMAT_FEATURE_COLOR_ATTACHMENT_BIT;
        if ((features.optimalTilingFeatures() & required) != required) {
            throw new IllegalStateException("Surface format does not support terrain presentation blits");
        }
        swapchainReadable = frameCaptureEnabled && (caps.supportedUsageFlags() & VK_IMAGE_USAGE_TRANSFER_SRC_BIT) != 0
                && (imageFormat == VK_FORMAT_B8G8R8A8_SRGB || imageFormat == VK_FORMAT_B8G8R8A8_UNORM
                    || imageFormat == VK_FORMAT_R8G8B8A8_SRGB || imageFormat == VK_FORMAT_R8G8B8A8_UNORM);
        int imageUsage = VK_IMAGE_USAGE_TRANSFER_DST_BIT | (swapchainReadable ? VK_IMAGE_USAGE_TRANSFER_SRC_BIT : 0);
        VkSwapchainCreateInfoKHR info = VkSwapchainCreateInfoKHR.calloc(stack).sType$Default()
                .surface(surface).minImageCount(imageCount)
                .imageFormat(imageFormat)
                .imageColorSpace(format.colorSpace()).imageArrayLayers(1)
                .imageUsage(imageUsage).imageSharingMode(VK_SHARING_MODE_EXCLUSIVE)
                .preTransform(caps.currentTransform()).compositeAlpha(Integer.lowestOneBit(caps.supportedCompositeAlpha()))
                .presentMode(VK_PRESENT_MODE_FIFO_KHR).clipped(true);
        if (caps.currentExtent().width() == -1) {
            info.imageExtent().set(
                    Math.clamp(width, caps.minImageExtent().width(), caps.maxImageExtent().width()),
                    Math.clamp(height, caps.minImageExtent().height(), caps.maxImageExtent().height()));
        } else {
            info.imageExtent().set(caps.currentExtent());
        }
        LongBuffer handle = stack.mallocLong(1);
        check(vkCreateSwapchainKHR(device, info, null, handle), "create swapchain");
        swapchain = handle.get(0);
        check(vkGetSwapchainImagesKHR(device, swapchain, count, null), "count swapchain images");
        LongBuffer swapchainImages = stack.mallocLong(count.get(0));
        check(vkGetSwapchainImagesKHR(device, swapchain, count, swapchainImages), "query swapchain images");
        images = new long[count.get(0)];
        renderFinished = new long[images.length];
        for (int i = 0; i < images.length; i++) {
            images[i] = swapchainImages.get(i);
            // The presentation engine finishes waiting before it gives us this image again.
            renderFinished[i] = createSemaphore(stack, handle);
        }
        framebufferWidth = width;
        framebufferHeight = height;
        imageWidth = info.imageExtent().width();
        imageHeight = info.imageExtent().height();
        // Blend the legacy encoded RGB values in a UNORM attachment even when the surface is sRGB.
        int attachmentFormat = switch (imageFormat) {
            case VK_FORMAT_B8G8R8A8_SRGB -> VK_FORMAT_B8G8R8A8_UNORM;
            case VK_FORMAT_R8G8B8A8_SRGB -> VK_FORMAT_R8G8B8A8_UNORM;
            default -> imageFormat;
        };
        srgbSurface = imageFormat != attachmentFormat;
        colorImageFormat = imageFormat;
        int attachments = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_DST;
        var backend = RenderPearlPlatform.backend(renderPearl);
        colorTarget = createColorTarget("Comparison color", attachmentFormat);
        int depthFormat = scene.depthFormat();
        depth = RenderPearlPlatform.createTarget(backend, "Comparison depth", depthFormat, depthFormat,
                GpuFormat.D32_FLOAT, imageWidth, imageHeight, attachments);
        if (pipelineFormat != attachmentFormat) {
            scene.configureTarget(attachmentFormat);
            pipelineFormat = attachmentFormat;
        }
    }

    private VulkanRenderTarget createColorTarget(String label, int attachmentFormat) {
        return RenderPearlPlatform.createTarget(RenderPearlPlatform.backend(renderPearl), label, colorImageFormat, attachmentFormat,
                GpuFormat.RGBA8_UNORM, imageWidth, imageHeight,
                GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC);
    }

    public boolean present(float red, float green, float blue) {
        return present(red, green, blue, 0, 0, null, false, null);
    }

    boolean present(float red, float green, float blue, int presentationWidth, int presentationHeight,
                    FrameCapture capture, boolean auxiliaryFramebuffer, Vector4fc retainedClearColor) {
        requireOwner();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            awaitFrame();
            scene.releaseCompletedResources();
            IntBuffer width = stack.mallocInt(1);
            IntBuffer height = stack.mallocInt(1);
            glfwGetFramebufferSize(window, width, height);
            if (width.get(0) == 0 || height.get(0) == 0 || glfwGetWindowAttrib(window, GLFW_ICONIFIED) == GLFW_TRUE) {
                return false;
            }
            if (swapchain == 0 || framebufferWidth != width.get(0) || framebufferHeight != height.get(0)) {
                destroySwapchain();
                createSwapchain(stack, width.get(0), height.get(0));
            }

            if (auxiliaryFramebuffer && auxiliaryColorTarget == null) {
                auxiliaryColorTarget = createColorTarget("Comparison auxiliary color", pipelineFormat);
            }
            var target = auxiliaryFramebuffer ? auxiliaryColorTarget : colorTarget;
            scene.prepareFrame();
            IntBuffer imageIndex = stack.mallocInt(1);
            int acquire = vkAcquireNextImageKHR(device, swapchain, -1L, imageAvailable, 0, imageIndex);
            if (acquire == VK_ERROR_OUT_OF_DATE_KHR) {
                destroySwapchain();
                return false;
            }
            if (acquire != VK_SUBOPTIMAL_KHR) {
                check(acquire, "acquire swapchain image");
            }
            int index = imageIndex.get(0);
            int blitWidth = Math.max(imageWidth, presentationWidth);
            int blitHeight = Math.max(imageHeight, presentationHeight);
            boolean shouldRead = capture != null && swapchainReadable && capture.width == imageWidth && capture.height == imageHeight;
            try (VulkanBuffer readback = shouldRead ? VulkanBuffer.mapped(physicalDevice, device,
                    Math.multiplyExact(Math.multiplyExact(imageWidth, imageHeight), 4), VK_BUFFER_USAGE_TRANSFER_DST_BIT) : null) {
                recordMainTarget(stack, target, red, green, blue, retainedClearColor);
                VkCommandBuffer blit = encoder.allocateAndBeginTransientCommandBuffer();
                recordBlit(stack, blit, target, index, blitWidth, blitHeight, readback);
                check(vkEndCommandBuffer(blit), "end presentation commands");
                encoder.waitSemaphore(imageAvailable, 0, VK_PIPELINE_STAGE_2_ALL_COMMANDS_BIT_KHR);
                encoder.execute(blit);
                encoder.signalSemaphore(renderFinished[index], 0, VK_PIPELINE_STAGE_2_ALL_COMMANDS_BIT_KHR);
                frameFence = encoder.createFence();
                encoder.submit();
                if (!auxiliaryFramebuffer) mainColorReady = true;
                if (readback != null) awaitFrame();
                VkPresentInfoKHR present = VkPresentInfoKHR.calloc(stack).sType$Default()
                        .pWaitSemaphores(stack.longs(renderFinished[index])).swapchainCount(1)
                        .pSwapchains(stack.longs(swapchain)).pImageIndices(imageIndex);
                int result = vkQueuePresentKHR(queue, present);
                if (result != VK_ERROR_OUT_OF_DATE_KHR && result != VK_SUBOPTIMAL_KHR) {
                    check(result, "present frame");
                }
                if (result == VK_ERROR_OUT_OF_DATE_KHR || result == VK_SUBOPTIMAL_KHR || acquire == VK_SUBOPTIMAL_KHR) {
                    destroySwapchain();
                }
                if (readback != null && result != VK_ERROR_OUT_OF_DATE_KHR) {
                    capture.receive.accept(readScreenshot(readback));
                }
                return result != VK_ERROR_OUT_OF_DATE_KHR;
            }
        }
    }

    private void awaitFrame() {
        if (frameFence == null) return;
        if (!frameFence.awaitCompletion(TimeUnit.SECONDS.toNanos(5))) {
            throw new IllegalStateException("Timed out waiting for the RenderPearl comparison frame");
        }
        frameFence.close();
        frameFence = null;
    }

    private void recordMainTarget(MemoryStack stack, VulkanRenderTarget target, float red, float green, float blue,
                                  Vector4fc retainedClearColor) {
        VkCommandBuffer uploads = encoder.allocateAndBeginTransientCommandBuffer();
        scene.recordUploads(stack, uploads);
        scene.recordOffscreen(stack, uploads, imageWidth, imageHeight);
        check(vkEndCommandBuffer(uploads), "end comparison preparation commands");
        encoder.execute(uploads);
        scene.recordMainTarget(stack, target, depth, () -> {
            var commands = renderPearl.createCommandEncoder();
            if (retainedClearColor != null && mainColorReady) {
                // The title crop can leave pixels from the preceding main framebuffer presentation intact.
                commands.clearDepthTexture(depth.texture(), 1.0);
            } else {
                var color = retainedClearColor == null ? new Vector4f(red, green, blue, 1) : new Vector4f(retainedClearColor);
                // A transfer clear addresses the image format, while the draw scope addresses its UNORM view.
                if (srgbSurface) color.set(linearize(color.x), linearize(color.y), linearize(color.z), color.w);
                commands.clearColorAndDepthTextures(target.texture(), color, depth.texture(), 1.0);
            }
        });
    }

    private static float linearize(float channel) {
        float value = Math.clamp(channel, 0, 1);
        return value <= 0.04045f ? value / 12.92f : (float) Math.pow((value + 0.055) / 1.055, 2.4);
    }

    private void recordBlit(MemoryStack stack, VkCommandBuffer commands, VulkanRenderTarget target, int index,
                            int blitWidth, int blitHeight, VulkanBuffer readback) {
        VulkanCommandEncoder.memoryBarrier(commands, stack);
        VkImageMemoryBarrier.Buffer barrier = VkImageMemoryBarrier.calloc(1, stack);
        VkImageMemoryBarrier transition = barrier.get(0).sType$Default()
                .srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED);
        transition.subresourceRange().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).levelCount(1).layerCount(1);
        transition.image(images[index]).oldLayout(VK_IMAGE_LAYOUT_UNDEFINED).newLayout(VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL)
                .srcAccessMask(0).dstAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT);
        vkCmdPipelineBarrier(commands, VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_TRANSFER_BIT, 0, null, null, barrier);

        blitColorToSwapchain(stack, commands, target, images[index], blitWidth, blitHeight);
        transition.oldLayout(VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL).srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT);
        if (readback != null) {
            transition.newLayout(VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL).dstAccessMask(VK_ACCESS_TRANSFER_READ_BIT);
            vkCmdPipelineBarrier(commands, VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_TRANSFER_BIT, 0, null, null, barrier);
            recordScreenshot(stack, commands, images[index], readback.handle());
            transition.oldLayout(VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL).srcAccessMask(VK_ACCESS_TRANSFER_READ_BIT);
        }
        transition.newLayout(VK_IMAGE_LAYOUT_PRESENT_SRC_KHR).dstAccessMask(0);
        vkCmdPipelineBarrier(commands, VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT, 0, null, null, barrier);
    }

    private void blitColorToSwapchain(MemoryStack stack, VkCommandBuffer commands, VulkanRenderTarget target,
                                      long image, int width, int height) {
        VkImageBlit.Buffer blit = VkImageBlit.calloc(1, stack);
        blit.srcSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);
        blit.dstSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);

        // Use one-to-one regions so the rounded viewport samples the same texels
        // as the OpenGL quad even near a nearest-filter boundary.
        for (int y = 0; y < imageHeight;) {
            int sourceY = nearestTexel(y, imageHeight, height);
            int endY = endOfBlitRun(y, sourceY, imageHeight, height);
            for (int x = 0; x < imageWidth;) {
                int sourceX = nearestTexel(x, imageWidth, width);
                int endX = endOfBlitRun(x, sourceX, imageWidth, width);
                // Keep the bottom-left origin through clipping, then flip for the swapchain.
                blit.srcOffsets(0).set(sourceX, sourceY + endY - y, 0);
                blit.srcOffsets(1).set(sourceX + endX - x, sourceY, 1);
                blit.dstOffsets(0).set(x, imageHeight - endY, 0);
                blit.dstOffsets(1).set(endX, imageHeight - y, 1);
                vkCmdBlitImage(commands, target.image(), VK_IMAGE_LAYOUT_GENERAL,
                        image, VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, blit, VK_FILTER_NEAREST);
                x = endX;
            }
            y = endY;
        }
    }

    private static int endOfBlitRun(int pixel, int source, int size, int viewportSize) {
        if (viewportSize == size) return size;
        int end = pixel + 1;
        while (end < size && nearestTexel(end, size, viewportSize) == source + end - pixel) {
            end++;
        }
        return end;
    }

    private static int nearestTexel(int pixel, int size, int viewportSize) {
        return (int) ((2L * pixel + 1) * size / (2L * viewportSize));
    }

    private void recordScreenshot(MemoryStack stack, VkCommandBuffer commands, long image, long buffer) {
        VkBufferImageCopy.Buffer region = VkBufferImageCopy.calloc(1, stack);
        region.get(0).imageSubresource().aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).layerCount(1);
        region.get(0).imageExtent().set(imageWidth, imageHeight, 1);
        vkCmdCopyImageToBuffer(commands, image, VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, buffer, region);
        VkBufferMemoryBarrier.Buffer visibility = VkBufferMemoryBarrier.calloc(1, stack);
        visibility.get(0).sType$Default().buffer(buffer).size(VK_WHOLE_SIZE)
                .srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED)
                .srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_HOST_READ_BIT);
        vkCmdPipelineBarrier(commands, VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_HOST_BIT,
                0, null, visibility, null);
    }

    private NativeImage readScreenshot(VulkanBuffer readback) {
        ByteBuffer pixels = readback.data();
        NativeImage screenshot = NativeImage.createBlankImage(imageWidth, imageHeight);
        boolean bgra = pipelineFormat == VK_FORMAT_B8G8R8A8_UNORM;
        int redOffset = bgra ? 2 : 0;
        int blueOffset = bgra ? 0 : 2;
        for (int y = 0; y < imageHeight; y++) {
            for (int x = 0; x < imageWidth; x++) {
                int offset = (y * imageWidth + x) * 4;
                int red = Byte.toUnsignedInt(pixels.get(offset + redOffset));
                int green = Byte.toUnsignedInt(pixels.get(offset + 1));
                int blue = Byte.toUnsignedInt(pixels.get(offset + blueOffset));
                screenshot.setPixel(x, y, 0xFF000000 | red << 16 | green << 8 | blue);
            }
        }
        return screenshot;
    }

    record FrameCapture(int width, int height, Consumer<NativeImage> receive) {
    }

    public int validationErrors() {
        return validationErrors.get();
    }

    private void destroySwapchain() {
        if (swapchain != 0) {
            vkDeviceWaitIdle(device);
            if (renderFinished != null) {
                for (long semaphore : renderFinished) {
                    if (semaphore != 0) {
                        vkDestroySemaphore(device, semaphore, null);
                    }
                }
                renderFinished = null;
            }
            if (colorTarget != null) {
                colorTarget.close();
                colorTarget = null;
            }
            if (auxiliaryColorTarget != null) {
                auxiliaryColorTarget.close();
                auxiliaryColorTarget = null;
            }
            mainColorReady = false;
            if (depth != null) {
                depth.close();
                depth = null;
            }
            vkDestroySwapchainKHR(device, swapchain, null);
            swapchain = 0;
        }
    }

    @Override
    public void close() {
        requireOwner();
        destroySwapchain();
        if (device != null) {
            vkDeviceWaitIdle(device);
            scene.close();
            if (imageAvailable != 0) vkDestroySemaphore(device, imageAvailable, null);
            if (frameFence != null) frameFence.close();
            if (commandPool != 0) vkDestroyCommandPool(device, commandPool, null);
        }
        if (instance != null) {
            if (surface != 0) vkDestroySurfaceKHR(instance, surface, null);
            if (debugMessenger != 0) vkDestroyDebugUtilsMessengerEXT(instance, debugMessenger, null);
        }
        if (renderPearl != null) {
            renderPearl.close();
            renderPearl = null;
            device = null;
            instance = null;
        }
        if (debugCallback != null) {
            debugCallback.free();
            debugCallback = null;
        }
    }

    private void requireOwner() {
        if (owner != Thread.currentThread()) {
            throw new IllegalStateException("Vulkan presenter accessed from outside its owning thread");
        }
    }

    static void check(int result, String operation) {
        if (result != VK_SUCCESS) {
            throw new IllegalStateException("Could not " + operation + " (VkResult " + result + ")");
        }
    }
}
