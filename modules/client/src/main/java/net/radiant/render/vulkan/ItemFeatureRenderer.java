package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass.RenderArea;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline.CreateInfo;
import com.mojang.renderpearl.backend.api.RenderPassBackend;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.TextureCompass;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL12.GL_RESCALE_NORMAL;
import static org.lwjgl.opengl.GL13.GL_ACTIVE_TEXTURE;
import static org.lwjgl.opengl.GL13.glActiveTexture;
import static org.lwjgl.opengl.GL14.GL_BLEND_DST_ALPHA;
import static org.lwjgl.opengl.GL14.GL_BLEND_SRC_ALPHA;
import static org.lwjgl.opengl.GL14.GL_FUNC_ADD;
import static org.lwjgl.opengl.GL20.GL_BLEND_EQUATION_ALPHA;
import static org.lwjgl.opengl.GL20.GL_BLEND_EQUATION_RGB;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_fragment_shader;
import static org.lwjgl.util.shaderc.Shaderc.shaderc_glsl_vertex_shader;
import static org.lwjgl.vulkan.VK10.*;

/** Executes ordered item model submissions using Radiant's legacy item lighting. */
final class ItemFeatureRenderer implements AutoCloseable {
    private static final int WORDS_PER_VERTEX = 7;
    private static final int WIDE_LINE_WORDS_PER_VERTEX = WORDS_PER_VERTEX + 3;
    private static final int VIEWPORT_OFFSET = VulkanFogState.BYTES + 4 * Float.BYTES;
    private static final int CONSTANTS = VIEWPORT_OFFSET + 4 * Float.BYTES;
    private static final int UNIFORM_BYTES = Math.ceilDiv(CONSTANTS, 16) * 16;
    private static final List<BindGroupLayout.UniformDescription> FEATURE_UNIFORMS = List.of(
            new BindGroupLayout.UniformDescription("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER),
            new BindGroupLayout.UniformDescription("TerrainUniform", UniformType.UNIFORM_BUFFER),
            new BindGroupLayout.UniformDescription("Sampler2", UniformType.COMBINED_IMAGE_SAMPLER),
            new BindGroupLayout.UniformDescription("ItemDraw", UniformType.UNIFORM_BUFFER));

    private enum Material { HELD_ITEM, HELD_ITEM_NO_DEPTH_WRITE, GUI_ITEM_NO_DEPTH_TEST, HELD_GLINT, MAP_OPAQUE, MAP_PIXELS, SHADOW, FIRE, FOOTPRINT, MODEL_BLEND, OPAQUE_MODEL, LIVING_TRANSLUCENT, LIVING_ADDITIVE, LIVING_ADDITIVE_NO_DEPTH_WRITE, ARMOR_GLINT, LIVING_ADDITIVE_EQUAL, LIVING_OPAQUE_EQUAL, LIVING_COLOR_EQUAL, DRAGON_RAYS, DRAGON_BEAM, BLOCK_ENTITY_CRUMBLING, SIGN_GLYPH, SIGN_DECORATION, BEACON_CORE, BEACON_GLOW, MOVING_BLOCK, END_PORTAL_BASE, END_PORTAL_ADDITIVE, BLOCK_MODEL, BLOCK_MODEL_FLASH,
        BLOCK_SCREEN_EFFECT, WATER_SCREEN_EFFECT, FIRE_SCREEN_EFFECT, MOVING_BLOCK_OPAQUE, BLOCK_MODEL_FLASH_OFFSET, FISHING_LINE, WIDE_FISHING_LINE, LIGHTNING, FRAMED_COMPASS, BUILT_IN_MODEL, OPAQUE_LIVING_MODEL, OPAQUE_LIVING_MODEL_NO_DEPTH_WRITE, TRANSLUCENT_LIVING_MODEL, DRAGON_DISSOLVE_MASK, OPAQUE_CUSTOM_GEOMETRY,
        EXPLOSION, EXPLOSION_BLENDED, EXPERIENCE_ORB, EXPERIENCE_ORB_BLENDED, ARROW, ARROW_BLENDED, MOB_APPEARANCE, BLENDED_LIVING_MODEL,
        BLENDED_LIVING_MODEL_REPLACE_ALPHA, ENTITY_OUTLINE, TRANSLUCENT_ENTITY_OUTLINE, LEASH, LEASH_SMOOTH,
        THROWN_ITEM, BAKED_THROWN_ITEM, THROWN_ITEM_GLINT,
        GIZMO_LINES, GIZMO_WIDE_LINES, GIZMO_OUTLINE_LINES, GIZMO_OUTLINE_WIDE_LINES, DEBUG_CROSSHAIR,
        NAME_TAG_GLYPH, NAME_TAG_DECORATION, NAME_TAG_BACKGROUND, NAME_TAG_SEE_THROUGH_GLYPH, NAME_TAG_SEE_THROUGH_COLOR }

    private enum TextureUvOrder { MATRIX, X_FIRST, Y_FIRST, QUAD_SLOTS }

    private static final int MODEL_COLOR_BYTES = 8 * Float.BYTES;
    private static final Vector4f WHITE = new Vector4f(1);
    private static final Vector4f NO_OVERLAY = new Vector4f(0, 0, 0, -1);

    private record Submit(VulkanFogState pose, float blockLight, float skyLight, int[] quads,
                          Material material, VulkanTextureBindings.Image texture, boolean mipmapped, boolean lightmapped,
                          Vector4f tint, Vector4f overlay,
                          int cullMode) {}

    private record GuiQuad(long[] x, long[] y) {
        GuiQuad() {
            this(new long[4], new long[4]);
        }

        long side(int start, int end, long px, long py) {
            return (x[end] - x[start]) * (py - y[start]) - (y[end] - y[start]) * (px - x[start]);
        }

        boolean separates(GuiQuad other) {
            for (int start = 0; start < 4; start++) {
                int end = (start + 1) % 4;
                int a = (start + 2) % 4;
                int b = (start + 3) % 4;
                long first = side(start, end, x[a], y[a]);
                long second = side(start, end, x[b], y[b]);
                if (first < 0 || second < 0 || first + second == 0) continue;

                boolean outside = true;
                for (int corner = 0; corner < 4; corner++) {
                    if (side(start, end, other.x[corner], other.y[corner]) > 0) {
                        outside = false;
                        break;
                    }
                }
                if (outside) return true;
            }
            return false;
        }
    }

    static final class Batch {
        private final List<Submit> models = new ArrayList<>();
        private final boolean captureLightmapState;
        private int bytes;
        private int colorOffset;
        private int firstVertex;

        Batch() {
            this(false);
        }

        Batch(boolean captureLightmapState) {
            this.captureLightmapState = captureLightmapState;
        }

        int vertexCount() {
            return bytes / (WORDS_PER_VERTEX * Integer.BYTES);
        }

        boolean isEmpty() {
            return models.isEmpty();
        }

        boolean isItemGlint() {
            return models.size() == 1 && models.getFirst().material == Material.HELD_GLINT;
        }

        List<Batch> detachItemGlints() {
            var glints = new ArrayList<Batch>(2);
            var iterator = models.iterator();
            while (iterator.hasNext()) {
                var model = iterator.next();
                if (model.material != Material.HELD_GLINT) continue;
                var glint = new Batch();
                glint.models.add(model);
                glint.bytes = model.quads.length * Integer.BYTES;
                glints.add(glint);
                bytes -= glint.bytes;
                iterator.remove();
            }
            return glints;
        }

        boolean hasDisjointGuiQuads(int width, int height, int subpixelScale) {
            if (models.size() != 1) return false;
            Submit model = models.getFirst();
            if (model.material != Material.HELD_ITEM || model.cullMode != VK_CULL_MODE_BACK_BIT) return false;

            var projected = new Vector4f();
            var visibleQuads = new ArrayList<GuiQuad>();
            for (int quad = 0; quad < model.quads.length; quad += 4 * WORDS_PER_VERTEX) {
                var face = new GuiQuad();
                for (int corner = 0; corner < 4; corner++) {
                    int i = quad + corner * WORDS_PER_VERTEX;
                    model.pose.project(projected.set(Float.intBitsToFloat(model.quads[i]),
                            Float.intBitsToFloat(model.quads[i + 1]), Float.intBitsToFloat(model.quads[i + 2]), 1));
                    if (projected.w != 1) return false;
                    face.x[corner] = Math.round((projected.x * 0.5 + 0.5) * width * subpixelScale);
                    face.y[corner] = Math.round((projected.y * 0.5 + 0.5) * height * subpixelScale);
                }
                // Use the same diagonal as VulkanQuadIndices when testing the front-facing triangles.
                long firstArea = face.side(0, 1, face.x[3], face.y[3]);
                long secondArea = face.side(1, 2, face.x[3], face.y[3]);
                if (firstArea <= 0 && secondArea <= 0) continue;
                for (GuiQuad other : visibleQuads) {
                    if (!face.separates(other) && !other.separates(face)) return false;
                }
                visibleQuads.add(face);
            }
            return !visibleQuads.isEmpty();
        }

        RenderArea screenBounds(int width, int height) {
            return screenBounds(new RenderArea(0, 0, width, height), width, height);
        }

        RenderArea screenBounds(RenderArea viewport, int width, int height) {
            float minX = width, minY = height, maxX = 0, maxY = 0;
            var position = new Vector4f();
            for (Submit model : models) {
                for (int i = 0; i < model.quads.length; i += WORDS_PER_VERTEX) {
                    model.pose.project(position.set(Float.intBitsToFloat(model.quads[i]),
                            Float.intBitsToFloat(model.quads[i + 1]), Float.intBitsToFloat(model.quads[i + 2]), 1));
                    float x = viewport.x() + (position.x / position.w * 0.5F + 0.5F) * viewport.width();
                    float y = viewport.y() + (position.y / position.w * 0.5F + 0.5F) * viewport.height();
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                }
            }
            int left = Math.clamp((int) Math.floor(minX), 0, width);
            int bottom = Math.clamp((int) Math.floor(minY), 0, height);
            int right = Math.clamp((int) Math.ceil(maxX), left, width);
            int top = Math.clamp((int) Math.ceil(maxY), bottom, height);
            return new RenderArea(left, bottom, right - left, top - bottom);
        }

        void append(Batch phase) {
            models.addAll(phase.models);
            bytes += phase.bytes;
        }

        void clear() {
            models.clear();
            bytes = 0;
        }
    }

    static final class Submissions {
        final Batch drops = new Batch();
        final Batch litParticles = new Batch();
        final Batch firstPersonItems = new Batch();
        final Batch screenEffects = new Batch();
        final Batch debugCrosshair = new Batch();
        final Batch entityOutlines = new Batch();
        private VulkanTextureBindings.Image glintTexture;
        private int glintId = -1;
        private final Map<Integer, VulkanTextureBindings.Image> textureImages = new HashMap<>();
        private final Map<int[], VulkanTextureBindings.Image> compassFrames = new IdentityHashMap<>();

        boolean isEmpty() {
            return drops.isEmpty() && litParticles.isEmpty() && firstPersonItems.isEmpty() && screenEffects.isEmpty()
                    && debugCrosshair.isEmpty() && entityOutlines.isEmpty();
        }

        void clear() {
            drops.clear();
            litParticles.clear();
            firstPersonItems.clear();
            screenEffects.clear();
            debugCrosshair.clear();
            entityOutlines.clear();
        }

        void invalidateTextures() {
            glintId = -1;
            glintTexture = null;
            textureImages.clear();
            compassFrames.clear();
        }

        void invalidateTexture(int id) {
            textureImages.remove(id);
            if (glintId == id) {
                glintId = -1;
                glintTexture = null;
            }
        }

        void submitSpecial(Batch batch, int[] quads) {
            submit(batch, quads, Material.BUILT_IN_MODEL, boundTexture(), false);
        }

        void submitMobAppearance(Batch batch, int[] quads) {
            submitModel(batch, quads, Material.MOB_APPEARANCE);
        }

        void submitEntityOutline(int[] quads) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                FloatBuffer color = stack.mallocFloat(4);
                glGetFloatv(GL_CURRENT_COLOR, color);
                var tint = new Vector4f(color.get(0), color.get(1), color.get(2), color.get(3));
                Material material = tint.w < 1.0f ? Material.TRANSLUCENT_ENTITY_OUTLINE : Material.ENTITY_OUTLINE;
                submit(entityOutlines, quads, material, null, false, false, 0, 0, tint, NO_OVERLAY);
            }
        }

        void submitLivingModel(Batch batch, int[] quads, boolean useLivingPipelines) {
            if (isArmorGlint()) {
                transformTextureUv(quads);
                submitModel(batch, quads, Material.ARMOR_GLINT);
                return;
            }
            if (isLivingAdditive()) {
                transformTextureUv(quads);
                if (glGetInteger(GL_DEPTH_FUNC) == GL_EQUAL) {
                    submitModel(batch, quads, Material.LIVING_ADDITIVE_EQUAL);
                    return;
                }
                submitModel(batch, quads, glGetBoolean(GL_DEPTH_WRITEMASK)
                        ? Material.LIVING_ADDITIVE : Material.LIVING_ADDITIVE_NO_DEPTH_WRITE);
                return;
            }
            int depthFunc = glGetInteger(GL_DEPTH_FUNC);
            if (depthFunc == GL_EQUAL) {
                submitModel(batch, quads, glIsEnabled(GL_TEXTURE_2D) ? Material.LIVING_OPAQUE_EQUAL : Material.LIVING_COLOR_EQUAL);
                return;
            }
            Material material = !glGetBoolean(GL_DEPTH_WRITEMASK) ? Material.LIVING_TRANSLUCENT
                    : glIsEnabled(GL_BLEND) ? Material.MODEL_BLEND : Material.OPAQUE_MODEL;
            if (useLivingPipelines && depthFunc == GL_LEQUAL && glIsEnabled(GL_TEXTURE_2D)) {
                int cullFace = glIsEnabled(GL_CULL_FACE) ? glGetInteger(GL_CULL_FACE_MODE) : GL_NONE;
                if (material == Material.OPAQUE_MODEL && cullFace != GL_FRONT_AND_BACK) {
                    material = Material.OPAQUE_LIVING_MODEL;
                } else if (material == Material.MODEL_BLEND && cullFace != GL_FRONT_AND_BACK && hasSourceAlphaBlend()) {
                    if (cullFace != GL_FRONT && hasAlphaReplacementBlend()) {
                        material = Material.BLENDED_LIVING_MODEL_REPLACE_ALPHA;
                    } else if (cullFace == GL_NONE || hasMatchingAlphaBlend()) {
                        material = Material.BLENDED_LIVING_MODEL;
                    }
                } else if (material == Material.LIVING_TRANSLUCENT && (cullFace == GL_NONE || cullFace == GL_BACK)) {
                    // A living layer can leave depth writes disabled for the next opaque model.
                    if (!glIsEnabled(GL_BLEND)) {
                        material = Material.OPAQUE_LIVING_MODEL_NO_DEPTH_WRITE;
                    } else if (glGetInteger(GL_BLEND_SRC) == GL_SRC_ALPHA && glGetInteger(GL_BLEND_DST) == GL_ONE_MINUS_SRC_ALPHA) {
                        material = Material.TRANSLUCENT_LIVING_MODEL;
                    }
                }
            }
            submitModel(batch, quads, material);
        }

        void submitCrumblingModel(Batch batch, int[] quads) {
            transformTextureUv(quads);
            submitModel(batch, quads, Material.BLOCK_ENTITY_CRUMBLING);
        }

        void submitDragonDissolveMask(Batch batch, int[] quads) {
            submitModel(batch, quads, Material.DRAGON_DISSOLVE_MASK);
        }

        void submitSignText(Batch batch, int[] vertices, boolean textured) {
            submitText(batch, vertices, textured, false, textured ? Material.SIGN_GLYPH : Material.SIGN_DECORATION);
        }

        void submitNameTagText(Batch batch, int[] vertices, boolean textured, boolean background) {
            Material material;
            if (!glIsEnabled(GL_DEPTH_TEST)) {
                material = textured ? Material.NAME_TAG_SEE_THROUGH_GLYPH : Material.NAME_TAG_SEE_THROUGH_COLOR;
            } else {
                material = textured ? Material.NAME_TAG_GLYPH
                        : background ? Material.NAME_TAG_BACKGROUND : Material.NAME_TAG_DECORATION;
            }
            submitText(batch, vertices, textured, background, material);
        }

        private void submitText(Batch batch, int[] vertices, boolean textured, boolean background, Material material) {
            int[] quad;
            if (textured) {
                quad = expandPositionTex(vertices);
                // The OpenGL strip orders its last two vertices opposite to the indexed quad.
                System.arraycopy(vertices, 15, quad, 2 * WORDS_PER_VERTEX, 3);
                System.arraycopy(vertices, 18, quad, 2 * WORDS_PER_VERTEX + 4, 2);
                System.arraycopy(vertices, 10, quad, 3 * WORDS_PER_VERTEX, 3);
                System.arraycopy(vertices, 13, quad, 3 * WORDS_PER_VERTEX + 4, 2);
            } else {
                quad = new int[4 * WORDS_PER_VERTEX];
                int stride = background ? 4 : 3;
                for (int vertex = 0; vertex < 4; vertex++) {
                    int offset = vertex * WORDS_PER_VERTEX;
                    System.arraycopy(vertices, vertex * stride, quad, offset, 3);
                    quad[offset + 3] = background ? vertices[vertex * stride + 3] : -1;
                }
            }
            try (MemoryStack stack = MemoryStack.stackPush()) {
                Vector4f tint = WHITE;
                if (!background) {
                    FloatBuffer color = stack.mallocFloat(4);
                    glGetFloatv(GL_CURRENT_COLOR, color);
                    tint = new Vector4f(color.get(0), color.get(1), color.get(2), color.get(3));
                }
                submit(batch, quad, material, textured ? boundTexture() : null, false, true,
                        OpenGlHelper.lastBrightnessX, OpenGlHelper.lastBrightnessY, tint, NO_OVERLAY);
            }
        }

        private void submitModel(Batch batch, int[] quads, Material material) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                FloatBuffer color = stack.mallocFloat(4);
                glGetFloatv(GL_CURRENT_COLOR, color);
                var tint = new Vector4f(color.get(0), color.get(1), color.get(2), color.get(3));
                submit(batch, quads, material, material == Material.LIVING_COLOR_EQUAL ? null : boundTexture(), false, false,
                        OpenGlHelper.lastBrightnessX, OpenGlHelper.lastBrightnessY, tint, captureOverlay(color));
            }
        }

        private static Vector4f captureOverlay(FloatBuffer color) {
            int unit = glGetInteger(GL_ACTIVE_TEXTURE);
            try {
                glActiveTexture(OpenGlHelper.GL_TEXTURE2);
                if (!glIsEnabled(GL_TEXTURE_2D)) return NO_OVERLAY;
                glActiveTexture(OpenGlHelper.lightmapTexUnit);
                if (glGetTexEnvi(GL_TEXTURE_ENV, OpenGlHelper.GL_COMBINE_RGB) != OpenGlHelper.GL_INTERPOLATE) {
                    return NO_OVERLAY;
                }
                glGetTexEnvfv(GL_TEXTURE_ENV, GL_TEXTURE_ENV_COLOR, color);
                return new Vector4f(color.get(0), color.get(1), color.get(2), color.get(3));
            } finally {
                glActiveTexture(unit);
            }
        }

        void submitOrb(Batch batch, int[] vertices) {
            // POSITION_TEX_COLOR_NORMAL places color after UV, while ITEM places it before UV.
            for (int i = 0; i < vertices.length; i += WORDS_PER_VERTEX) {
                int color = vertices[i + 5];
                vertices[i + 5] = vertices[i + 4];
                vertices[i + 4] = vertices[i + 3];
                vertices[i + 3] = color;
            }
            Material material = glIsEnabled(GL_BLEND) ? Material.EXPERIENCE_ORB_BLENDED : Material.EXPERIENCE_ORB;
            submit(batch, vertices, material, boundTexture(), false);
        }

        void submitExplosion(Batch batch, int[] vertices) {
            // The explosion stream places UV, color, lightmap and normal after position.
            int[] quads = new int[vertices.length / 8 * WORDS_PER_VERTEX];
            for (int src = 0, dst = 0; src < vertices.length; src += 8, dst += WORDS_PER_VERTEX) {
                System.arraycopy(vertices, src, quads, dst, 3);
                quads[dst + 3] = vertices[src + 5];
                quads[dst + 4] = vertices[src + 3];
                quads[dst + 5] = vertices[src + 4];
                quads[dst + 6] = vertices[src + 7];
            }
            Material material = glIsEnabled(GL_BLEND) ? Material.EXPLOSION_BLENDED : Material.EXPLOSION;
            int blockLight = vertices[6] & 0xffff;
            int skyLight = vertices[6] >>> 16;
            submit(batch, quads, material, boundTexture(), false, false, blockLight, skyLight);
        }

        void submitFootprint(Batch batch, int[] vertices) {
            submit(batch, expandPositionTexColor(vertices), Material.FOOTPRINT, boundTexture(), false);
        }

        void submitShadow(Batch batch, int[] vertices) {
            int[] quads = expandPositionTexColor(vertices);
            Vector4f tint = WHITE;
            // Item foil can re-enable lighting while color material is disabled. OpenGL then
            // takes the shadow's primary alpha from the diffuse material.
            if (glIsEnabled(GL_LIGHTING) && !glIsEnabled(GL_COLOR_MATERIAL)) {
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    FloatBuffer diffuse = stack.mallocFloat(4);
                    glGetMaterialfv(GL_FRONT, GL_DIFFUSE, diffuse);
                    tint = new Vector4f(1, 1, 1, diffuse.get(3));
                }
                for (int i = 3; i < quads.length; i += WORDS_PER_VERTEX) {
                    quads[i] |= 0xff000000;
                }
            }
            submit(batch, quads, Material.SHADOW, boundTexture(), false, true,
                    OpenGlHelper.lastBrightnessX, OpenGlHelper.lastBrightnessY, tint, NO_OVERLAY);
        }

        private static int[] expandPositionTexColor(int[] vertices) {
            // POSITION_TEX_COLOR and ITEM have the same position, with color before UV in ITEM.
            int[] quads = new int[vertices.length / 6 * WORDS_PER_VERTEX];
            for (int src = 0, dst = 0; src < vertices.length; src += 6, dst += WORDS_PER_VERTEX) {
                System.arraycopy(vertices, src, quads, dst, 3);
                quads[dst + 3] = vertices[src + 5];
                quads[dst + 4] = vertices[src + 3];
                quads[dst + 5] = vertices[src + 4];
            }
            return quads;
        }

        void submitDragonEffect(Batch batch, int[] vertices, boolean beam) {
            if (beam) {
                int[] strip = expandPositionTexColor(vertices);
                int pairWords = 2 * WORDS_PER_VERTEX;
                int[] quads = new int[(strip.length - pairWords) * 2];
                // Keep the strip's shared diagonal when submitting each segment as an entity quad.
                for (int start = 0, dst = 0; start + pairWords < strip.length; start += pairWords, dst += 2 * pairWords) {
                    System.arraycopy(strip, start, quads, dst, pairWords);
                    System.arraycopy(strip, start + 3 * WORDS_PER_VERTEX, quads, dst + pairWords, WORDS_PER_VERTEX);
                    System.arraycopy(strip, start + pairWords, quads, dst + 3 * WORDS_PER_VERTEX, WORDS_PER_VERTEX);
                }
                submit(batch, quads, Material.DRAGON_BEAM, boundTexture(), false);
                return;
            }

            // Expand the legacy fan to the position-color triangle list used by dragon rays.
            int[] triangles = new int[(vertices.length / 4 - 2) * 3 * WORDS_PER_VERTEX];
            for (int edge = 4, dst = 0; edge + 4 < vertices.length; edge += 4, dst += 3 * WORDS_PER_VERTEX) {
                System.arraycopy(vertices, 0, triangles, dst, 4);
                System.arraycopy(vertices, edge, triangles, dst + WORDS_PER_VERTEX, 4);
                System.arraycopy(vertices, edge + 4, triangles, dst + 2 * WORDS_PER_VERTEX, 4);
            }
            submit(batch, triangles, Material.DRAGON_RAYS, null, false);
        }

        void submitArrow(Batch batch, int[] vertices) {
            Material material = glIsEnabled(GL_BLEND) ? Material.ARROW_BLENDED : Material.ARROW;
            submit(batch, expandPositionTex(vertices), material, boundTexture(), false, true);
        }

        void submitGuardianBeam(Batch batch, int[] vertices) {
            submit(batch, expandPositionTexColor(vertices), Material.OPAQUE_CUSTOM_GEOMETRY, boundTexture(), false);
        }

        void submitOpaqueEntityGeometry(Batch batch, int[] vertices) {
            submit(batch, expandPositionTexNormal(vertices), Material.OPAQUE_CUSTOM_GEOMETRY, boundTexture(), false);
        }

        void submitThrownItem(Batch batch, int[] vertices, boolean baked, boolean glint) {
            if (glint) {
                captureGlintTexture();
                // Match legacy glint sampling when the interpolated UV is on a filter boundary.
                transformTextureUv(vertices, TextureUvOrder.Y_FIRST);
                submit(batch, vertices, Material.THROWN_ITEM_GLINT, null, false);
                return;
            }
            int minFilter = glGetTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER);
            boolean mipmapped = minFilter != GL_NEAREST && minFilter != GL_LINEAR;
            if (baked) {
                submit(batch, vertices, Material.BAKED_THROWN_ITEM, null, mipmapped);
            } else {
                submit(batch, expandPositionTexNormal(vertices), Material.THROWN_ITEM, null, mipmapped);
            }
        }

        private static int[] expandPositionTexNormal(int[] vertices) {
            // POSITION_TEX_NORMAL has no color field. Insert opaque white before UV and normal.
            int[] quads = new int[vertices.length / 6 * WORDS_PER_VERTEX];
            for (int src = 0, dst = 0; src < vertices.length; src += 6, dst += WORDS_PER_VERTEX) {
                System.arraycopy(vertices, src, quads, dst, 3);
                quads[dst + 3] = -1;
                System.arraycopy(vertices, src + 3, quads, dst + 4, 3);
            }
            return quads;
        }

        void submitFishingLine(Batch batch, int[] vertices) {
            // Submit pairs of consecutive strip vertices to the line-list pipeline.
            int[] segments = new int[(vertices.length / 4 - 1) * 2 * WORDS_PER_VERTEX];
            appendLineSegments(vertices, 4, segments, 0);
            Material material = glGetFloat(GL_LINE_WIDTH) > 1 ? Material.WIDE_FISHING_LINE : Material.FISHING_LINE;
            submit(batch, segments, material, null, false);
        }

        void submitGizmoLines(Batch batch, List<VulkanTerrainPreview.GizmoLineMesh> meshes) {
            // Block selection leaves its two-pixel line width active for subsequent entity draws.
            boolean wide = glGetFloat(GL_LINE_WIDTH) > 1;
            Material material = wide ? Material.GIZMO_WIDE_LINES : Material.GIZMO_LINES;
            if (batch == entityOutlines) {
                material = wide ? Material.GIZMO_OUTLINE_WIDE_LINES : Material.GIZMO_OUTLINE_LINES;
            }
            submitLineMeshes(batch, meshes, material);
        }

        void submitDebugCrosshair(List<VulkanTerrainPreview.GizmoLineMesh> meshes) {
            submitLineMeshes(debugCrosshair, meshes, Material.DEBUG_CROSSHAIR);
        }

        private void submitLineMeshes(Batch batch, List<VulkanTerrainPreview.GizmoLineMesh> meshes, Material material) {
            int segmentCount = meshes.stream().mapToInt(VulkanTerrainPreview.GizmoLineMesh::segmentCount).sum();
            int[] segments = new int[segmentCount * 2 * WORDS_PER_VERTEX];
            int offset = 0;
            for (var mesh : meshes) {
                int step = mesh.mode() == GL_LINE_STRIP ? 4 : 8;
                offset = appendLineSegments(mesh.vertices(), step, segments, offset);
            }
            submit(batch, segments, material, null, false);
        }

        private static int appendLineSegments(int[] vertices, int step, int[] segments, int dst) {
            for (int src = 0; src + 4 < vertices.length; src += step, dst += 2 * WORDS_PER_VERTEX) {
                System.arraycopy(vertices, src, segments, dst, 4);
                System.arraycopy(vertices, src + 4, segments, dst + WORDS_PER_VERTEX, 4);
            }
            return dst;
        }

        void submitLightning(Batch batch, int[] strips, int stripWords) {
            int[] quads = new int[strips.length / stripWords * 16 * WORDS_PER_VERTEX];
            int dst = 0;
            for (int segment = 0; segment < strips.length; segment += stripWords) {
                for (int side = segment; side + 8 < segment + stripWords; side += 8) {
                    // The third and fourth quad vertices are reversed relative to the strip.
                    // This keeps both the winding and the shared diagonal.
                    System.arraycopy(strips, side, quads, dst, 4);
                    System.arraycopy(strips, side + 4, quads, dst + WORDS_PER_VERTEX, 4);
                    System.arraycopy(strips, side + 12, quads, dst + 2 * WORDS_PER_VERTEX, 4);
                    System.arraycopy(strips, side + 8, quads, dst + 3 * WORDS_PER_VERTEX, 4);
                    dst += 4 * WORDS_PER_VERTEX;
                }
            }
            submit(batch, quads, Material.LIGHTNING, null, false);
        }

        void submitLeash(Batch batch, int[] vertices) {
            boolean flat = glGetInteger(GL_SHADE_MODEL) == GL_FLAT;
            int[] strip = new int[vertices.length / 4 * WORDS_PER_VERTEX];
            for (int src = 0, dst = 0; src < vertices.length; src += 4, dst += WORDS_PER_VERTEX) {
                System.arraycopy(vertices, src, strip, dst, 4);
                // OpenGL uses the last vertex of each flat-shaded triangle. Vulkan uses the first.
                if (flat && src + 8 < vertices.length) strip[dst + 3] = vertices[src + 11];
            }
            submit(batch, strip, flat ? Material.LEASH : Material.LEASH_SMOOTH, null, false);
        }

        void submitBeaconBeam(Batch batch, int[] vertices, boolean glow) {
            submit(batch, expandPositionTexColor(vertices), glow ? Material.BEACON_GLOW : Material.BEACON_CORE,
                    boundTexture(), false);
        }

        void submitBlockModel(Batch batch, int[] quads) {
            if (!glIsEnabled(GL_TEXTURE_2D)) {
                Material material = glIsEnabled(GL_POLYGON_OFFSET_FILL)
                        ? Material.BLOCK_MODEL_FLASH_OFFSET : Material.BLOCK_MODEL_FLASH;
                submit(batch, quads, material, null, false);
                return;
            }

            int minFilter = glGetTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER);
            submitTexturedModel(batch, quads, Material.BLOCK_MODEL, minFilter != GL_NEAREST && minFilter != GL_LINEAR);
        }

        void submitMovingBlock(Batch batch, int[] quads) {
            boolean flat = glGetInteger(GL_SHADE_MODEL) == GL_FLAT;
            for (int i = 0; i < quads.length; i += 4 * WORDS_PER_VERTEX) {
                int provokingColor = quads[i + 3 * WORDS_PER_VERTEX + 3];
                for (int vertex = 0; vertex < 4; vertex++) {
                    int offset = i + vertex * WORDS_PER_VERTEX;
                    // The lightmapped stream places color after UV.
                    int color = flat ? provokingColor : quads[offset + 3];
                    quads[offset + 3] = quads[offset + 4];
                    quads[offset + 4] = quads[offset + 5];
                    quads[offset + 5] = color;
                }
            }
            var pose = new VulkanFogState();
            pose.capture();
            int minFilter = glGetTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER);
            boolean mipmapped = minFilter != GL_NEAREST && minFilter != GL_LINEAR;
            Material material = glIsEnabled(GL_BLEND) ? Material.MOVING_BLOCK : Material.MOVING_BLOCK_OPAQUE;
            batch.models.add(new Submit(pose, 0, 0, quads, material, null, mipmapped, true,
                    WHITE, NO_OVERLAY, currentCullMode()));
            batch.bytes += quads.length * Integer.BYTES;
        }

        void submitEndPortal(Batch batch, int[] vertices, boolean additive) {
            int[] quads = new int[vertices.length / 4 * WORDS_PER_VERTEX];
            try (MemoryStack stack = MemoryStack.stackPush()) {
                FloatBuffer matrix = stack.mallocFloat(16);
                glGetFloatv(GL_MODELVIEW_MATRIX, matrix);
                Matrix4f modelView = new Matrix4f().set(matrix);
                glGetFloatv(GL_TEXTURE_MATRIX, matrix);
                Matrix4f texture = new Matrix4f().set(matrix);
                glGetTexGenfv(GL_Q, GL_EYE_PLANE, matrix);
                Vector4f eyePlane = new Vector4f(matrix.get(0), matrix.get(1), matrix.get(2), matrix.get(3));
                Vector4f coordinate = new Vector4f();
                for (int src = 0, dst = 0; src < vertices.length; src += 4, dst += WORDS_PER_VERTEX) {
                    System.arraycopy(vertices, src, quads, dst, 4);
                    float x = Float.intBitsToFloat(vertices[src]);
                    float y = Float.intBitsToFloat(vertices[src + 1]);
                    float z = Float.intBitsToFloat(vertices[src + 2]);
                    // Preserve the fixed-function rounding before the eye-plane offset cancels most of the dot product.
                    float eyeX = Math.fma(z, modelView.m20(), (y * modelView.m10() + modelView.m30()) + x * modelView.m00());
                    float eyeY = Math.fma(z, modelView.m21(), (y * modelView.m11() + modelView.m31()) + x * modelView.m01());
                    float eyeZ = Math.fma(z, modelView.m22(), (y * modelView.m12() + modelView.m32()) + x * modelView.m02());
                    float q = Math.fma(eyeZ, eyePlane.z, eyeX * eyePlane.x + eyeY * eyePlane.y) + eyePlane.w;
                    coordinate.set(x, z, 1, q).mul(texture);
                    // The rasterized texgen coordinates round the X product before fusing the Z product.
                    float s = Math.fma(z, texture.m10(), x * texture.m00());
                    float t = Math.fma(z, texture.m11(), x * texture.m01());
                    quads[dst + 4] = Float.floatToRawIntBits(Math.fma(q, texture.m30(), s));
                    quads[dst + 5] = Float.floatToRawIntBits(Math.fma(q, texture.m31(), t));
                    quads[dst + 6] = Float.floatToRawIntBits(coordinate.w);
                }
            }
            submit(batch, quads, additive ? Material.END_PORTAL_ADDITIVE : Material.END_PORTAL_BASE, boundTexture(), false);
        }

        void submitMap(Batch batch, int[] vertices) {
            Material material = glIsEnabled(GL_BLEND) ? Material.MAP_PIXELS : Material.MAP_OPAQUE;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                FloatBuffer color = stack.mallocFloat(4);
                glGetFloatv(GL_CURRENT_COLOR, color);
                var tint = new Vector4f(color.get(0), color.get(1), color.get(2), color.get(3));
                submit(batch, expandPositionTex(vertices), material, boundTexture(), false, true,
                        OpenGlHelper.lastBrightnessX, OpenGlHelper.lastBrightnessY, tint, NO_OVERLAY);
            }
        }

        void submitFire(Batch batch, int[] vertices) {
            int minFilter = glGetTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER);
            submit(batch, expandPositionTex(vertices), Material.FIRE, null, minFilter != GL_NEAREST && minFilter != GL_LINEAR);
        }

        void submitScreenEffect(int[] vertices, VulkanTerrainPreview.ScreenEffect effect) {
            Material material = switch (effect) {
                case BLOCK -> Material.BLOCK_SCREEN_EFFECT;
                case WATER -> Material.WATER_SCREEN_EFFECT;
                case FIRE -> Material.FIRE_SCREEN_EFFECT;
            };
            try (MemoryStack stack = MemoryStack.stackPush()) {
                FloatBuffer color = stack.mallocFloat(4);
                glGetFloatv(GL_CURRENT_COLOR, color);
                var tint = new Vector4f(color);
                var pose = new VulkanFogState();
                pose.capture();
                boolean water = effect == VulkanTerrainPreview.ScreenEffect.WATER;
                int minFilter = glGetTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER);
                boolean mipmapped = !water && minFilter != GL_NEAREST && minFilter != GL_LINEAR;
                int[] quads = expandPositionTex(vertices);
                screenEffects.models.add(new Submit(pose, 0, 0, quads, material, water ? boundTexture() : null,
                        mipmapped, true, tint, NO_OVERLAY, VK_CULL_MODE_BACK_BIT));
                screenEffects.bytes += quads.length * Integer.BYTES;
            }
        }

        private static int[] expandPositionTex(int[] vertices) {
            int[] quads = new int[vertices.length / 5 * WORDS_PER_VERTEX];
            for (int src = 0, dst = 0; src < vertices.length; src += 5, dst += WORDS_PER_VERTEX) {
                System.arraycopy(vertices, src, quads, dst, 3);
                quads[dst + 3] = -1;
                quads[dst + 4] = vertices[src + 3];
                quads[dst + 5] = vertices[src + 4];
            }
            return quads;
        }

        VulkanTextureBindings.Image boundTexture() {
            int id = glGetInteger(GL_TEXTURE_BINDING_2D);
            return textureImages.computeIfAbsent(id, ignored -> VulkanTextureBindings.Image.capture());
        }

        void submitFramedCompass(Batch batch, int[] quads, TextureCompass compass) {
            int width = compass.getIconWidth();
            int height = compass.getIconHeight();
            int x = compass.getOriginX();
            int y = compass.getOriginY();
            float atlasWidth = glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_WIDTH);
            float atlasHeight = glGetTexLevelParameteri(GL_TEXTURE_2D, 0, GL_TEXTURE_HEIGHT);
            // Each framed compass temporarily changes the shared sprite before drawing.
            // Keep the selected pixels with its draw and use the block atlas for any other model layers.
            var image = compassFrames.computeIfAbsent(compass.getCurrentFramePixels(),
                    pixels -> VulkanTextureBindings.Image.nearestArgb(width, height, pixels));
            int quadWords = 4 * WORDS_PER_VERTEX;
            int start = 0;
            while (start < quads.length) {
                boolean compassQuad = usesCompassSprite(quads, start, compass, atlasWidth, atlasHeight);
                int end = start + quadWords;
                while (end < quads.length && usesCompassSprite(quads, end, compass, atlasWidth, atlasHeight) == compassQuad) {
                    end += quadWords;
                }
                int[] vertices = start == 0 && end == quads.length ? quads : Arrays.copyOfRange(quads, start, end);
                if (compassQuad) {
                    for (int uv = 4; uv < vertices.length; uv += WORDS_PER_VERTEX) {
                        float u = (Float.intBitsToFloat(vertices[uv]) * atlasWidth - x) / width;
                        float v = (Float.intBitsToFloat(vertices[uv + 1]) * atlasHeight - y) / height;
                        vertices[uv] = Float.floatToRawIntBits(u);
                        vertices[uv + 1] = Float.floatToRawIntBits(v);
                    }
                    submit(batch, vertices, Material.FRAMED_COMPASS, image, false);
                } else {
                    submitTransformedItem(batch, vertices, false, false);
                }
                start = end;
            }
        }

        private static boolean usesCompassSprite(int[] quads, int start, TextureCompass sprite, float atlasWidth, float atlasHeight) {
            for (int uv = start + 4; uv < start + 4 * WORDS_PER_VERTEX; uv += WORDS_PER_VERTEX) {
                float x = Float.intBitsToFloat(quads[uv]) * atlasWidth - sprite.getOriginX();
                float y = Float.intBitsToFloat(quads[uv + 1]) * atlasHeight - sprite.getOriginY();
                if (x < 0 || x > sprite.getIconWidth() || y < 0 || y > sprite.getIconHeight()) return false;
            }
            return true;
        }

        void submitTransformedItem(Batch batch, int[] quads, boolean glint, boolean guiItem) {
            Material material;
            if (glint) {
                captureGlintTexture();
                transformTextureUv(quads, guiItem || batch == firstPersonItems ? TextureUvOrder.X_FIRST : TextureUvOrder.QUAD_SLOTS);
                material = Material.HELD_GLINT;
            } else if (guiItem && !glIsEnabled(GL_DEPTH_TEST)) {
                material = Material.GUI_ITEM_NO_DEPTH_TEST;
            } else {
                material = glGetBoolean(GL_DEPTH_WRITEMASK) ? Material.HELD_ITEM : Material.HELD_ITEM_NO_DEPTH_WRITE;
            }
            submitTexturedModel(batch, quads, material, false);
        }

        private void captureGlintTexture() {
            int id = glGetInteger(GL_TEXTURE_BINDING_2D);
            if (id != glintId) {
                glintTexture = VulkanTextureBindings.Image.capture();
                glintId = id;
            }
        }

        private void submitTexturedModel(Batch batch, int[] quads, Material material, boolean mipmapped) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                Vector4f overlay = captureOverlay(stack.mallocFloat(4));
                submit(batch, quads, material, null, mipmapped, false,
                        OpenGlHelper.lastBrightnessX, OpenGlHelper.lastBrightnessY, WHITE, overlay);
            }
        }

        private void submit(Batch batch, int[] quads, Material material, VulkanTextureBindings.Image texture, boolean mipmapped) {
            submit(batch, quads, material, texture, mipmapped, false);
        }

        private void submit(Batch batch, int[] quads, Material material, VulkanTextureBindings.Image texture,
                            boolean mipmapped, boolean useCurrentNormal) {
            submit(batch, quads, material, texture, mipmapped, useCurrentNormal,
                    OpenGlHelper.lastBrightnessX, OpenGlHelper.lastBrightnessY);
        }

        private void submit(Batch batch, int[] quads, Material material, VulkanTextureBindings.Image texture,
                            boolean mipmapped, boolean useCurrentNormal, float blockLight, float skyLight) {
            submit(batch, quads, material, texture, mipmapped, useCurrentNormal, blockLight, skyLight, WHITE, NO_OVERLAY);
        }

        private void submit(Batch batch, int[] quads, Material material, VulkanTextureBindings.Image texture,
                            boolean mipmapped, boolean useCurrentNormal, float blockLight, float skyLight, Vector4f tint, Vector4f overlay) {
            if (material != Material.END_PORTAL_BASE && material != Material.END_PORTAL_ADDITIVE) {
                prepareLighting(quads, useCurrentNormal);
            }
            var pose = new VulkanFogState();
            pose.capture();
            int cullMode = VK_CULL_MODE_NONE;
            if ((material == Material.THROWN_ITEM || material == Material.BAKED_THROWN_ITEM
                    || material == Material.THROWN_ITEM_GLINT || material == Material.BUILT_IN_MODEL
                    || material == Material.OPAQUE_MODEL || material == Material.OPAQUE_LIVING_MODEL
                    || material == Material.OPAQUE_CUSTOM_GEOMETRY || material == Material.LIGHTNING
                    || material == Material.OPAQUE_LIVING_MODEL_NO_DEPTH_WRITE
                    || material == Material.TRANSLUCENT_LIVING_MODEL || material == Material.BLENDED_LIVING_MODEL
                    || material == Material.BLENDED_LIVING_MODEL_REPLACE_ALPHA
                    || material == Material.LIVING_ADDITIVE_EQUAL
                    || material == Material.LIVING_OPAQUE_EQUAL || material == Material.LIVING_COLOR_EQUAL
                    || material == Material.DRAGON_DISSOLVE_MASK
                    || material == Material.BLOCK_ENTITY_CRUMBLING
                    || material == Material.SIGN_GLYPH || material == Material.NAME_TAG_GLYPH
                    || material == Material.NAME_TAG_DECORATION || material == Material.NAME_TAG_BACKGROUND
                    || material == Material.NAME_TAG_SEE_THROUGH_GLYPH || material == Material.NAME_TAG_SEE_THROUGH_COLOR
                    || material == Material.SIGN_DECORATION || material == Material.END_PORTAL_BASE
                    || material == Material.END_PORTAL_ADDITIVE || material == Material.BLOCK_MODEL
                    || material == Material.BLOCK_MODEL_FLASH || material == Material.BLOCK_MODEL_FLASH_OFFSET
                    || material == Material.HELD_ITEM
                    || material == Material.HELD_ITEM_NO_DEPTH_WRITE || material == Material.HELD_GLINT
                    || material == Material.GUI_ITEM_NO_DEPTH_TEST
                    || material == Material.FRAMED_COMPASS
                    || material == Material.MAP_OPAQUE || material == Material.MAP_PIXELS)) {
                cullMode = currentCullMode();
            }
            boolean lightmapped = !batch.captureLightmapState || lightmapEnabled();
            batch.models.add(new Submit(pose, blockLight, skyLight, quads, material, texture, mipmapped, lightmapped, tint, overlay, cullMode));
            batch.bytes += quads.length * Integer.BYTES;
        }

        private static boolean lightmapEnabled() {
            int unit = glGetInteger(GL_ACTIVE_TEXTURE);
            glActiveTexture(OpenGlHelper.lightmapTexUnit);
            try {
                return glIsEnabled(GL_TEXTURE_2D);
            } finally {
                glActiveTexture(unit);
            }
        }
    }

    private static int currentCullMode() {
        if (!glIsEnabled(GL_CULL_FACE)) return VK_CULL_MODE_NONE;
        return glGetInteger(GL_CULL_FACE_MODE) == GL_FRONT ? VK_CULL_MODE_FRONT_BIT : VK_CULL_MODE_BACK_BIT;
    }

    private final VulkanDevice renderDevice;
    private final boolean nativeWideLines;
    private final BackendRenderPipeline solidItemPipeline, solidGlintPipeline, solidUnculledModelPipeline, shadowPipeline, firePipeline;
    private final BackendRenderPipeline straightGuiItemPipeline;
    private final BackendRenderPipeline guiItemNoDepthTestPipeline, unculledGuiItemNoDepthTestPipeline;
    private final BackendRenderPipeline flattenedGuiGlintPipeline;
    private final BackendRenderPipeline entityOutlinePipeline, translucentEntityOutlinePipeline;
    private final BackendRenderPipeline opaqueLivingModelPipeline, opaqueUnculledLivingModelPipeline;
    private final BackendRenderPipeline opaqueFrontCulledLivingModelPipeline;
    private final BackendRenderPipeline opaqueLivingModelNoDepthWritePipeline, opaqueUnculledLivingModelNoDepthWritePipeline;
    private final BackendRenderPipeline translucentLivingModelPipeline, translucentUnculledLivingModelPipeline;
    private final BackendRenderPipeline livingAdditivePipeline, livingAdditiveNoDepthWritePipeline;
    private final BackendRenderPipeline livingAdditiveEqualPipeline, livingAdditiveEqualUnculledPipeline;
    private final BackendRenderPipeline livingOpaqueEqualPipeline, livingOpaqueEqualUnculledPipeline;
    private final BackendRenderPipeline livingOpaqueEqualFrontCulledPipeline;
    private final BackendRenderPipeline livingColorEqualPipeline, livingColorEqualUnculledPipeline;
    private final BackendRenderPipeline unculledGlintPipeline;
    private final BackendRenderPipeline heldItemNoDepthWritePipeline, heldItemNoDepthWriteUnculledPipeline;
    private final BackendRenderPipeline blockEntityCrumblingPipeline, blockEntityCrumblingUnculledPipeline;
    private final BackendRenderPipeline footprintPipeline, blendedModelPipeline, blendedUnculledModelPipeline;
    private final BackendRenderPipeline blendedFrontCulledModelPipeline;
    private final BackendRenderPipeline dragonRaysPipeline, dragonBeamPipeline;
    private final BackendRenderPipeline lightningPipeline, lightningUnculledPipeline;
    private final BackendRenderPipeline fishingLinePipeline, wideFishingLinePipeline;
    private final BackendRenderPipeline gizmoLinePipeline;
    private final BackendRenderPipeline debugCrosshairPipeline;
    private final BackendRenderPipeline wideGizmoLinePipeline;
    private final BackendRenderPipeline gizmoOutlineLinePipeline;
    private final BackendRenderPipeline wideGizmoOutlineLinePipeline;
    private final BackendRenderPipeline leashPipeline, smoothLeashPipeline;
    private final BackendRenderPipeline beaconCorePipeline, beaconGlowPipeline;
    private final BackendRenderPipeline movingBlockPipeline, movingBlockUnculledPipeline;
    private final BackendRenderPipeline movingBlockOpaquePipeline, movingBlockOpaqueUnculledPipeline;
    private final BackendRenderPipeline blockScreenEffectPipeline, waterScreenEffectPipeline, fireScreenEffectPipeline;
    private final BackendRenderPipeline endPortalBasePipeline, endPortalBaseUnculledPipeline;
    private final BackendRenderPipeline endPortalAdditivePipeline, endPortalAdditiveUnculledPipeline;
    private final BackendRenderPipeline mapPixelsPipeline, mapPixelsUnculledPipeline;
    private final BackendRenderPipeline blockModelPipeline, blockModelUnculledPipeline;
    private final BackendRenderPipeline blockModelFlashPipeline, blockModelFlashUnculledPipeline;
    private final BackendRenderPipeline blockModelFlashOffsetPipeline, blockModelFlashOffsetUnculledPipeline;
    private final BackendRenderPipeline signGlyphPipeline;
    private final Map<Material, BackendRenderPipeline[]> nameTagPipelines = new EnumMap<>(Material.class);
    private final BackendRenderPipeline signGlyphUnculledPipeline;
    private final BackendRenderPipeline signDecorationPipeline;
    private final BackendRenderPipeline signDecorationUnculledPipeline;
    private final Map<VulkanTextureBindings.Image, VulkanTexture> renderPearlTextures = new IdentityHashMap<>();
    private final VulkanGpuBuffer reversedQuadIndices;
    private VulkanGpuBuffer vertices;
    private GpuBufferSlice.MappedView mappedVertices;
    private VulkanTexture glintTexture;
    private VulkanTextureBindings.Image glintImage;

    ItemFeatureRenderer(VulkanDevice renderDevice, int colorFormat, int depthFormat) {
        this.renderDevice = renderDevice;
        nativeWideLines = renderDevice.vkDevice().getCapabilities().VK_EXT_line_rasterization;
        {
            String header = VulkanFogState.shaderHeader(renderDevice.vkDevice(), "vec2 lightUv; int mipmapped; int lightmapped; vec4 viewport;\n");
            String itemVertex = """
                    layout(location=0) in vec3 position;
                    layout(location=1) in vec4 vertexColor;
                    layout(location=2) in vec2 texCoord;
                    layout(location=3) in float diffuse;
                    layout(location=4) in vec4 modelTint;
                    layout(location=5) in vec4 modelOverlay;
                    layout(location=0) out vec2 uv;
                    layout(location=1) flat out vec4 tint;
                    layout(location=2) out float eyeZ;
                    layout(location=3) flat out vec4 overlay;
                    void main() {
                        uv = texCoord;
                        tint = vec4(clamp(vertexColor.rgb * modelTint.rgb * diffuse, 0.0, 1.0), vertexColor.a * modelTint.a);
                        overlay = modelOverlay;
                        vec4 p = vec4(position, 1);
                        eyeZ = dot(draw.eyeZ, p);
                        vec4 clip = draw.transform * p;
                        #if !OPENGL_CLIP_DEPTH
                        clip.z = (clip.z + clip.w) * 0.5;
                        #endif
                        gl_Position = clip;
                    }
                    """;
            String fragment = VulkanFogState.FRAGMENT_FOG + VulkanTerrainPipeline.FRAME_UNIFORMS
                    + VulkanTerrainPipeline.ATLAS_MIP_LOD + """
                    layout(set=0,binding=2) uniform sampler2D lightmap;
                    layout(location=0) in vec2 uv;
                    layout(location=1) flat in vec4 tint;
                    layout(location=2) in float eyeZ;
                    layout(location=3) flat in vec4 overlay;
                    layout(location=0) out vec4 color;
                    void main() {
                        float lod = draw.mipmapped != 0 ? atlasMipLod(itemTexture, uv) : 0.0;
                        vec4 texel = textureLod(itemTexture, uv, lod);
                        color = texel * tint;
                        if (overlay.a >= 0.0) {
                            color.rgb = mix(color.rgb, overlay.rgb, overlay.a);
                            color.a = texel.a;
                        }
                        if (color.a <= draw.fogColorAndAlphaRef.a) discard;
                        if (draw.lightmapped != 0) {
                            color.rgb *= texture(lightmap, (draw.lightUv + 8.0) / 256.0).rgb;
                        }
                        color.rgb = applyFog(color.rgb, eyeZ);
                    }
                    """;
            String itemFragment = "layout(set=0,binding=0) uniform sampler2D itemTexture;\n" + fragment;
            String untexturedItemFragment = fragment
                    .replace("float lod = draw.mipmapped != 0 ? atlasMipLod(itemTexture, uv) : 0.0;", "")
                    .replace("vec4 texel = textureLod(itemTexture, uv, lod);", "vec4 texel = vec4(1);")
                    .replace("color.a = texel.a;", "");
            String solidHeader = header.replace("layout(push_constant)", "layout(std140, set=0, binding=3)");
            String wideLineVertex = itemVertex
                    .replace("layout(location=0) out vec2 uv;",
                            "layout(location=6) in vec3 previousEndpoint;\nlayout(location=0) out vec2 uv;")
                    .replace("vertexColor.rgb * modelTint.rgb * diffuse", "vertexColor.rgb * modelTint.rgb")
                    .replace("vec4 clip = draw.transform * p;", """
                            vec4 other = vec4(texCoord, diffuse, 1);
                            vec4 clip = expandWideLine(draw.transform * p, draw.transform * other,
                                    draw.transform * vec4(previousEndpoint, 1), draw.viewport, eyeZ, dot(draw.eyeZ, other));""");
            String wideLineFragment = untexturedItemFragment.replace("applyFog(color.rgb, eyeZ)",
                    "applyFog(color.rgb, wideLineEyeZ(false))");
            // Recover OpenGL's floor-edge depth ties on the AMD D32 fallback.
            String wideGizmoFragment = wideLineFragment.replace("applyFog(color.rgb, wideLineEyeZ(false));", """
                    applyFog(color.rgb, wideLineEyeZ(false));
                    gl_FragDepth = max(0.0, gl_FragDepth - 2.0 / 16777216.0);""");
            String vertexColorFragment = """
                    layout(location=1) flat in vec4 tint;
                    layout(location=0) out vec4 color;
                    void main() {
                        if (tint.a <= draw.fogColorAndAlphaRef.a) discard;
                        color = tint;
                    }
                    """;
            boolean emulateDamageBias = VulkanGraphics.emulateD24Bias(depthFormat);
            String crumblingFragment = emulateDamageBias ? itemFragment.replace(
                    "color.rgb = applyFog(color.rgb, eyeZ);",
                    "color.rgb = applyFog(color.rgb, eyeZ); gl_FragDepth = clamp(gl_FragCoord.z - 40.0 / 16777215.0, 0.0, 1.0);")
                    : itemFragment;
            String offsetFlashFragment = untexturedItemFragment.replace(
                    "color.rgb = applyFog(color.rgb, eyeZ);",
                    "color.rgb = applyFog(color.rgb, eyeZ); gl_FragDepth = clamp(gl_FragCoord.z - 12.0 / 16777215.0, 0.0, 1.0);");
            try (var solidVertex = VulkanGraphics.spirvModule(solidHeader + itemVertex,
                         ShaderType.VERTEX, shaderc_glsl_vertex_shader, "item.vert");
                 var solidFragment = VulkanGraphics.spirvModule(solidHeader + itemFragment,
                         ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "item.frag");
                 var vertexColorSpirv = VulkanGraphics.spirvModule(solidHeader + vertexColorFragment,
                         ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "item_vertex_color.frag");
                 var crumblingSpirv = emulateDamageBias ? VulkanGraphics.spirvModule(solidHeader + crumblingFragment,
                         ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "block_entity_crumbling.frag") : null;
                 var untexturedSolidFragment = VulkanGraphics.spirvModule(solidHeader + untexturedItemFragment,
                         ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "item_untextured.frag");
                 var offsetFlashSpirv = emulateDamageBias ? VulkanGraphics.spirvModule(solidHeader + offsetFlashFragment,
                         ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "block_model_flash.frag") : null;
                 var wideLineSpirv = nativeWideLines ? null : VulkanGraphics.spirvModule(
                         solidHeader + VulkanWideLines.VERTEX + wideLineVertex,
                         ShaderType.VERTEX, shaderc_glsl_vertex_shader, "wide_line.vert");
                 var wideLineFragmentSpirv = nativeWideLines ? null : VulkanGraphics.spirvModule(
                         solidHeader + VulkanWideLines.FRAGMENT + wideLineFragment,
                         ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "wide_line.frag");
                 var wideGizmoFragmentSpirv = !nativeWideLines && emulateDamageBias ? VulkanGraphics.spirvModule(
                         solidHeader + VulkanWideLines.FRAGMENT + wideGizmoFragment,
                         ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "wide_gizmo.frag") : null;
                 var smoothVertex = VulkanGraphics.spirvModule(solidHeader + itemVertex.replace("flat out vec4 tint", "out vec4 tint"),
                         ShaderType.VERTEX, shaderc_glsl_vertex_shader, "item_smooth.vert");
                 var smoothUntexturedFragment = VulkanGraphics.spirvModule(solidHeader + untexturedItemFragment.replace("flat in vec4 tint", "in vec4 tint"),
                         ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "item_smooth_untextured.frag");
                 var beamFragment = VulkanGraphics.spirvModule(solidHeader + itemFragment.replace("flat in vec4 tint", "in vec4 tint"),
                         ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "dragon_beam.frag")) {
                var shaders = List.of(new CreateInfo.Shader("Item vertex", "main", solidVertex),
                        new CreateInfo.Shader("Item fragment", "main", solidFragment));
                var vertexColorShaders = List.of(new CreateInfo.Shader("Item vertex", "main", solidVertex),
                        new CreateInfo.Shader("Item vertex color", "main", vertexColorSpirv));
                entityOutlinePipeline = compileFeaturePipeline("Entity outline model", vertexColorShaders, null, false,
                        ColorTargetState.DEFAULT, VulkanEntityOutlines.FORMAT, VK_FORMAT_UNDEFINED, PrimitiveTopology.QUADS);
                translucentEntityOutlinePipeline = compileFeaturePipeline("Translucent entity outline model", vertexColorShaders,
                        null, false, new ColorTargetState(new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA)),
                        VulkanEntityOutlines.FORMAT, VK_FORMAT_UNDEFINED, PrimitiveTopology.QUADS);
                var itemColorTarget = new ColorTargetState(new BlendFunction(BlendFactor.SRC_ALPHA,
                        BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.ONE, BlendFactor.ZERO));
                solidItemPipeline = compileFeaturePipeline("Solid item", shaders, CompareOp.LESS_THAN_OR_EQUAL, true,
                        true, itemColorTarget, colorFormat, depthFormat);
                solidUnculledModelPipeline = compileFeaturePipeline("Solid item model without culling", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, false, itemColorTarget, colorFormat, depthFormat);
                straightGuiItemPipeline = compileFeaturePipeline("GUI item with straight alpha", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, true, ColorTargetState.DEFAULT,
                        VulkanGuiItemAtlas.STRAIGHT_COLOR_FORMAT, depthFormat);
                var guiItemColorTarget = new ColorTargetState(new BlendFunction(BlendFactor.SRC_ALPHA,
                        BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.ONE, BlendFactor.ONE_MINUS_SRC_ALPHA));
                guiItemNoDepthTestPipeline = compileFeaturePipeline("GUI item without depth testing", shaders,
                        CompareOp.ALWAYS_PASS, false, true, guiItemColorTarget, colorFormat, depthFormat);
                unculledGuiItemNoDepthTestPipeline = compileFeaturePipeline("Unculled GUI item without depth testing", shaders,
                        CompareOp.ALWAYS_PASS, false, false, guiItemColorTarget, colorFormat, depthFormat);
                heldItemNoDepthWritePipeline = compileFeaturePipeline("Held item without depth writes", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, false, true, itemColorTarget, colorFormat, depthFormat);
                heldItemNoDepthWriteUnculledPipeline = compileFeaturePipeline("Unculled held item without depth writes", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, false, false, itemColorTarget, colorFormat, depthFormat);
                var glintColorTarget = new ColorTargetState(new BlendFunction(BlendFactor.SRC_COLOR, BlendFactor.ONE,
                        BlendFactor.SRC_ALPHA, BlendFactor.ONE));
                solidGlintPipeline = compileFeaturePipeline("Solid item glint", shaders, CompareOp.EQUAL, false, true,
                        glintColorTarget, colorFormat, depthFormat);
                unculledGlintPipeline = compileFeaturePipeline("Glint without culling", shaders, CompareOp.EQUAL, false, false,
                        glintColorTarget, colorFormat, depthFormat);
                // The achievement tiles already wrote the flattened item's depth, even through its transparent texels.
                // The atlas supplies the source color for each glint draw on the GUI target.
                flattenedGuiGlintPipeline = compileFeaturePipeline("Flattened GUI item glint", shaders,
                        CompareOp.ALWAYS_PASS, false, true, ColorTargetState.DEFAULT,
                        VulkanGuiItemAtlas.STRAIGHT_COLOR_FORMAT, depthFormat);
                shadowPipeline = compileFeaturePipeline("Entity shadow", shaders, CompareOp.LESS_THAN_OR_EQUAL, false, true,
                        new ColorTargetState(new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA)),
                        colorFormat, depthFormat);
                footprintPipeline = compileFeaturePipeline("Footprint particle", shaders, CompareOp.LESS_THAN_OR_EQUAL, true, true,
                        new ColorTargetState(new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA)),
                        colorFormat, depthFormat);
                firePipeline = compileFeaturePipeline("Entity fire", shaders, CompareOp.LESS_THAN_OR_EQUAL, true, true,
                        ColorTargetState.DEFAULT, colorFormat, depthFormat);
                opaqueLivingModelPipeline = compileFeaturePipeline("Opaque living model", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, true, ColorTargetState.DEFAULT, colorFormat, depthFormat);
                // Keep the original triangle vertex order for interpolation on mirrored dragon parts.
                opaqueFrontCulledLivingModelPipeline = compileFeaturePipeline("Front-culled opaque living model", shaders,
                        new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true), VK_CULL_MODE_FRONT_BIT,
                        ColorTargetState.DEFAULT, colorFormat, depthFormat, PrimitiveTopology.QUADS);
                opaqueUnculledLivingModelPipeline = compileFeaturePipeline("Opaque living model without culling", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, false, ColorTargetState.DEFAULT, colorFormat, depthFormat);
                opaqueLivingModelNoDepthWritePipeline = compileFeaturePipeline("Opaque living model without depth writes", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, false, true, ColorTargetState.DEFAULT, colorFormat, depthFormat);
                opaqueUnculledLivingModelNoDepthWritePipeline = compileFeaturePipeline("Unculled opaque living model without depth writes",
                        shaders, CompareOp.LESS_THAN_OR_EQUAL, false, false, ColorTargetState.DEFAULT, colorFormat, depthFormat);
                var mapPixelsTarget = new ColorTargetState(new BlendFunction(BlendFactor.ONE,
                        BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.ZERO, BlendFactor.ONE));
                mapPixelsPipeline = compileFeaturePipeline("Map pixels", shaders, CompareOp.LESS_THAN_OR_EQUAL,
                        true, true, mapPixelsTarget, colorFormat, depthFormat);
                mapPixelsUnculledPipeline = compileFeaturePipeline("Map pixels without culling", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, false, mapPixelsTarget, colorFormat, depthFormat);
                var crumblingShaders = crumblingSpirv == null ? shaders : List.of(
                        new CreateInfo.Shader("Item vertex", "main", solidVertex),
                        new CreateInfo.Shader("Block entity crumbling fragment", "main", crumblingSpirv));
                var crumblingColorTarget = new ColorTargetState(new BlendFunction(BlendFactor.DST_COLOR,
                        BlendFactor.SRC_COLOR, BlendFactor.ONE, BlendFactor.ZERO));
                var crumblingDepth = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true, -1, emulateDamageBias ? 0 : -10);
                blockEntityCrumblingPipeline = compileFeaturePipeline("Block entity crumbling overlay", crumblingShaders,
                        crumblingDepth, true, crumblingColorTarget, colorFormat, depthFormat, PrimitiveTopology.QUADS);
                blockEntityCrumblingUnculledPipeline = compileFeaturePipeline("Block entity crumbling overlay without culling", crumblingShaders,
                        crumblingDepth, false, crumblingColorTarget, colorFormat, depthFormat, PrimitiveTopology.QUADS);
                var translucentModelTarget = new ColorTargetState(new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA));
                blendedModelPipeline = compileFeaturePipeline("Back-culled blended model with depth writes", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, true, translucentModelTarget, colorFormat, depthFormat);
                blendedUnculledModelPipeline = compileFeaturePipeline("Unculled blended model with depth writes", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, false, translucentModelTarget, colorFormat, depthFormat);
                blendedFrontCulledModelPipeline = compileFeaturePipeline("Front-culled blended model with depth writes", shaders,
                        new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true), VK_CULL_MODE_FRONT_BIT,
                        translucentModelTarget, colorFormat, depthFormat, PrimitiveTopology.QUADS);
                translucentLivingModelPipeline = compileFeaturePipeline("Translucent living model", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, false, true, translucentModelTarget, colorFormat, depthFormat);
                translucentUnculledLivingModelPipeline = compileFeaturePipeline("Translucent living model without culling", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, false, false, translucentModelTarget, colorFormat, depthFormat);
                var additiveModelTarget = new ColorTargetState(new BlendFunction(BlendFactor.ONE, BlendFactor.ONE));
                livingAdditivePipeline = compileFeaturePipeline("Additive living layer", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, false, additiveModelTarget, colorFormat, depthFormat);
                livingAdditiveNoDepthWritePipeline = compileFeaturePipeline("Additive living layer without depth writes", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, false, false, additiveModelTarget, colorFormat, depthFormat);
                livingAdditiveEqualPipeline = compileFeaturePipeline("Depth-equal eyes", shaders,
                        CompareOp.EQUAL, false, true, additiveModelTarget, colorFormat, depthFormat);
                livingAdditiveEqualUnculledPipeline = compileFeaturePipeline("Depth-equal eyes without culling", shaders,
                        CompareOp.EQUAL, false, false, additiveModelTarget, colorFormat, depthFormat);
                livingOpaqueEqualPipeline = compileFeaturePipeline("Depth-equal dissolve body", shaders,
                        CompareOp.EQUAL, true, true, ColorTargetState.DEFAULT, colorFormat, depthFormat);
                livingOpaqueEqualFrontCulledPipeline = compileFeaturePipeline("Front-culled depth-equal dissolve body", shaders,
                        new DepthStencilState(CompareOp.EQUAL, true), VK_CULL_MODE_FRONT_BIT,
                        ColorTargetState.DEFAULT, colorFormat, depthFormat, PrimitiveTopology.QUADS);
                livingOpaqueEqualUnculledPipeline = compileFeaturePipeline("Depth-equal dissolve body without culling", shaders,
                        CompareOp.EQUAL, true, false, ColorTargetState.DEFAULT, colorFormat, depthFormat);
                var untexturedShaders = List.of(new CreateInfo.Shader("Item vertex", "main", solidVertex),
                        new CreateInfo.Shader("Untextured item fragment", "main", untexturedSolidFragment));
                var fishingDepth = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true);
                fishingLinePipeline = compileLinePipeline("Fishing line", untexturedShaders, fishingDepth, colorFormat, depthFormat, 1);
                var gizmoDepth = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false);
                gizmoLinePipeline = compileLinePipeline("Gizmo lines", untexturedShaders, gizmoDepth, colorFormat, depthFormat, 1);
                debugCrosshairPipeline = compileLinePipeline("Debug crosshair", vertexColorShaders,
                        gizmoDepth, colorFormat, depthFormat, 1);
                var wideLineShaders = nativeWideLines ? untexturedShaders : List.of(
                        new CreateInfo.Shader("Wide line vertex", "main", wideLineSpirv),
                        new CreateInfo.Shader("Wide line fragment", "main", wideLineFragmentSpirv));
                wideFishingLinePipeline = compileLinePipeline("Wide fishing line", wideLineShaders, fishingDepth,
                        colorFormat, depthFormat, 2);
                var wideGizmoShaders = wideGizmoFragmentSpirv == null ? wideLineShaders : List.of(
                        new CreateInfo.Shader("Wide line vertex", "main", wideLineSpirv),
                        new CreateInfo.Shader("Wide gizmo fragment", "main", wideGizmoFragmentSpirv));
                wideGizmoLinePipeline = compileLinePipeline("Wide gizmo lines", wideGizmoShaders, gizmoDepth,
                        colorFormat, depthFormat, 2);
                gizmoOutlineLinePipeline = compileLinePipeline("Gizmo lines in entity outline", untexturedShaders, null,
                        VulkanEntityOutlines.FORMAT, VK_FORMAT_UNDEFINED, 1);
                wideGizmoOutlineLinePipeline = compileLinePipeline("Wide gizmo lines in entity outline", wideLineShaders, null,
                        VulkanEntityOutlines.FORMAT, VK_FORMAT_UNDEFINED, 2);
                var flashOffsetShaders = offsetFlashSpirv == null ? untexturedShaders : List.of(
                        new CreateInfo.Shader("Item vertex", "main", solidVertex),
                        new CreateInfo.Shader("Block model flash fragment", "main", offsetFlashSpirv));
                var flashTarget = new ColorTargetState(new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.DST_ALPHA,
                        BlendFactor.SRC_ALPHA, BlendFactor.DST_ALPHA));
                var flashOffsetDepth = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true, -3, emulateDamageBias ? 0 : -3);
                blockModelPipeline = compileFeaturePipeline("Block model", shaders, CompareOp.LESS_THAN_OR_EQUAL, true,
                        true, ColorTargetState.DEFAULT, colorFormat, depthFormat);
                blockModelUnculledPipeline = compileFeaturePipeline("Block model without culling", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, false, ColorTargetState.DEFAULT, colorFormat, depthFormat);
                blockModelFlashPipeline = compileFeaturePipeline("Block model flash", untexturedShaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, true, flashTarget, colorFormat, depthFormat);
                blockModelFlashUnculledPipeline = compileFeaturePipeline("Block model flash without culling", untexturedShaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, false, flashTarget, colorFormat, depthFormat);
                blockModelFlashOffsetPipeline = compileFeaturePipeline("Block model flash with depth bias", flashOffsetShaders,
                        flashOffsetDepth, true, flashTarget, colorFormat, depthFormat, PrimitiveTopology.QUADS);
                blockModelFlashOffsetUnculledPipeline = compileFeaturePipeline("Block model flash with depth bias without culling",
                        flashOffsetShaders, flashOffsetDepth, false, flashTarget, colorFormat, depthFormat, PrimitiveTopology.QUADS);
                var signTextDepth = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false);
                signGlyphPipeline = compileFeaturePipeline("Sign glyph", shaders, signTextDepth, true,
                        ColorTargetState.DEFAULT, colorFormat, depthFormat, PrimitiveTopology.QUADS);
                signGlyphUnculledPipeline = compileFeaturePipeline("Sign glyph without culling", shaders, signTextDepth, false,
                        ColorTargetState.DEFAULT, colorFormat, depthFormat, PrimitiveTopology.QUADS);
                signDecorationPipeline = compileFeaturePipeline("Sign decoration", untexturedShaders, signTextDepth, true,
                        ColorTargetState.DEFAULT, colorFormat, depthFormat, PrimitiveTopology.QUADS);
                signDecorationUnculledPipeline = compileFeaturePipeline("Sign decoration without culling", untexturedShaders,
                        signTextDepth, false, ColorTargetState.DEFAULT, colorFormat, depthFormat, PrimitiveTopology.QUADS);
                var nameTagDepth = new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true);
                var seeThroughDepth = new DepthStencilState(CompareOp.ALWAYS_PASS, false);
                compileNameTagPipelines(Material.NAME_TAG_GLYPH, "Name tag glyph", shaders, nameTagDepth,
                        itemColorTarget, colorFormat, depthFormat);
                compileNameTagPipelines(Material.NAME_TAG_DECORATION, "Name tag decoration", untexturedShaders, nameTagDepth,
                        itemColorTarget, colorFormat, depthFormat);
                compileNameTagPipelines(Material.NAME_TAG_BACKGROUND, "Name tag background", untexturedShaders, signTextDepth,
                        itemColorTarget, colorFormat, depthFormat);
                compileNameTagPipelines(Material.NAME_TAG_SEE_THROUGH_GLYPH, "See-through name tag glyph", shaders, seeThroughDepth,
                        itemColorTarget, colorFormat, depthFormat);
                compileNameTagPipelines(Material.NAME_TAG_SEE_THROUGH_COLOR, "See-through name tag color", untexturedShaders, seeThroughDepth,
                        itemColorTarget, colorFormat, depthFormat);
                var hurtOverlayTarget = new ColorTargetState(new BlendFunction(BlendFactor.SRC_ALPHA,
                        BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA));
                livingColorEqualPipeline = compileFeaturePipeline("Depth-equal hurt overlay", untexturedShaders,
                        CompareOp.EQUAL, true, true, hurtOverlayTarget, colorFormat, depthFormat);
                livingColorEqualUnculledPipeline = compileFeaturePipeline("Depth-equal hurt overlay without culling", untexturedShaders,
                        CompareOp.EQUAL, true, false, hurtOverlayTarget, colorFormat, depthFormat);
                var smoothUntexturedShaders = List.of(new CreateInfo.Shader("Smooth item vertex", "main", smoothVertex),
                        new CreateInfo.Shader("Smooth untextured item fragment", "main", smoothUntexturedFragment));
                var raysColorTarget = new ColorTargetState(new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE));
                dragonRaysPipeline = compileFeaturePipeline("Dragon death rays", smoothUntexturedShaders, CompareOp.LESS_THAN_OR_EQUAL,
                        false, true, raysColorTarget, colorFormat, depthFormat, PrimitiveTopology.TRIANGLES);
                lightningPipeline = compileFeaturePipeline("Lightning", untexturedShaders, CompareOp.LESS_THAN_OR_EQUAL,
                        true, true, raysColorTarget, colorFormat, depthFormat);
                lightningUnculledPipeline = compileFeaturePipeline("Lightning without culling", untexturedShaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, false, raysColorTarget, colorFormat, depthFormat);
                leashPipeline = compileFeaturePipeline("Mob leash", untexturedShaders, CompareOp.LESS_THAN_OR_EQUAL,
                        true, false, ColorTargetState.DEFAULT, colorFormat, depthFormat, PrimitiveTopology.TRIANGLE_STRIP);
                smoothLeashPipeline = compileFeaturePipeline("Smooth mob leash", smoothUntexturedShaders, CompareOp.LESS_THAN_OR_EQUAL,
                        true, false, ColorTargetState.DEFAULT, colorFormat, depthFormat, PrimitiveTopology.TRIANGLE_STRIP);
                var beamShaders = List.of(new CreateInfo.Shader("Smooth item vertex", "main", smoothVertex),
                        new CreateInfo.Shader("Dragon beam fragment", "main", beamFragment));
                dragonBeamPipeline = compileFeaturePipeline("Dragon healing beam", beamShaders, CompareOp.LESS_THAN_OR_EQUAL,
                        true, false, ColorTargetState.DEFAULT, colorFormat, depthFormat);
                beaconCorePipeline = compileFeaturePipeline("Beacon core", shaders, CompareOp.LESS_THAN_OR_EQUAL,
                        true, false, ColorTargetState.DEFAULT, colorFormat, depthFormat);
                beaconGlowPipeline = compileFeaturePipeline("Beacon glow", shaders, CompareOp.LESS_THAN_OR_EQUAL,
                        false, false, itemColorTarget, colorFormat, depthFormat);
            }
            String endPortalVertex = itemVertex.replace("in float diffuse;", "in float projectiveQ;")
                    .replace("out vec2 uv;", "out vec3 uv;").replace("uv = texCoord;", "uv = vec3(texCoord, projectiveQ);")
                    .replace(" * diffuse", "");
            String endPortalFragment = itemFragment.replace("in vec2 uv;", "in vec3 uv;")
                    .replace("atlasMipLod(itemTexture, uv)", "atlasMipLod(itemTexture, uv.xy / uv.z)")
                    .replace("textureLod(itemTexture, uv, lod)", "textureLod(itemTexture, uv.xy / uv.z, lod)");
            try (var portalVertex = VulkanGraphics.spirvModule(solidHeader + endPortalVertex,
                         ShaderType.VERTEX, shaderc_glsl_vertex_shader, "end-portal.vert");
                 var portalFragment = VulkanGraphics.spirvModule(solidHeader + endPortalFragment,
                         ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "end-portal.frag")) {
                var shaders = List.of(new CreateInfo.Shader("End portal vertex", "main", portalVertex),
                        new CreateInfo.Shader("End portal fragment", "main", portalFragment));
                var base = new ColorTargetState(new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA,
                        BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA));
                var additive = new ColorTargetState(new BlendFunction(BlendFactor.ONE, BlendFactor.ONE,
                        BlendFactor.ONE, BlendFactor.ONE));
                endPortalBasePipeline = compileFeaturePipeline("End portal sky", shaders, CompareOp.LESS_THAN_OR_EQUAL,
                        true, true, base, colorFormat, depthFormat);
                endPortalBaseUnculledPipeline = compileFeaturePipeline("End portal sky without culling", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, false, base, colorFormat, depthFormat);
                endPortalAdditivePipeline = compileFeaturePipeline("End portal layers", shaders, CompareOp.LESS_THAN_OR_EQUAL,
                        true, true, additive, colorFormat, depthFormat);
                endPortalAdditiveUnculledPipeline = compileFeaturePipeline("End portal layers without culling", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, false, additive, colorFormat, depthFormat);
            }
            String movingBlockVertex = solidHeader + VulkanParticleVertices.SHADER.replace("flat out vec4 tint", "out vec4 tint");
            String movingBlockFragment = solidHeader + VulkanFogState.FRAGMENT_FOG + VulkanTerrainPipeline.FRAME_UNIFORMS
                    + VulkanTerrainPipeline.ATLAS_MIP_LOD + """
                    layout(set=0,binding=0) uniform sampler2D atlas;
                    layout(set=0,binding=2) uniform sampler2D lightmap;
                    layout(location=0) in vec2 uv;
                    layout(location=1) in vec4 tint;
                    layout(location=2) in float eyeZ;
                    layout(location=3) in vec2 lightCoord;
                    layout(location=0) out vec4 color;
                    void main() {
                        float lod = draw.mipmapped != 0 ? atlasMipLod(atlas, uv) : 0.0;
                        color = textureLod(atlas, uv, lod) * tint;
                        if (color.a <= draw.fogColorAndAlphaRef.a) discard;
                        color.rgb = applyFog(color.rgb * texture(lightmap, lightCoord).rgb, eyeZ);
                    }
                    """;
            try (var blockVertex = VulkanGraphics.spirvModule(movingBlockVertex,
                         ShaderType.VERTEX, shaderc_glsl_vertex_shader, "moving-block.vert");
                 var blockFragment = VulkanGraphics.spirvModule(movingBlockFragment,
                         ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "moving-block.frag")) {
                var shaders = List.of(new CreateInfo.Shader("Moving block vertex", "main", blockVertex),
                        new CreateInfo.Shader("Moving block fragment", "main", blockFragment));
                var blend = new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA,
                        BlendFactor.SRC_ALPHA, BlendFactor.ONE_MINUS_SRC_ALPHA);
                var target = new ColorTargetState(blend);
                movingBlockPipeline = compileMovingBlockPipeline("Blended moving block", shaders, true, target, colorFormat, depthFormat);
                movingBlockUnculledPipeline = compileMovingBlockPipeline("Blended moving block without culling", shaders,
                        false, target, colorFormat, depthFormat);
                movingBlockOpaquePipeline = compileMovingBlockPipeline("Opaque moving block", shaders,
                        true, ColorTargetState.DEFAULT, colorFormat, depthFormat);
                movingBlockOpaqueUnculledPipeline = compileMovingBlockPipeline("Opaque moving block without culling", shaders,
                        false, ColorTargetState.DEFAULT, colorFormat, depthFormat);
            }
            String screenEffectVertex = solidHeader + """
                    layout(location=0) in vec3 position;
                    layout(location=2) in vec2 texCoord;
                    layout(location=4) in vec4 modelTint;
                    layout(location=0) out vec2 uv;
                    layout(location=1) flat out vec4 tint;
                    void main() {
                        uv = texCoord;
                        tint = modelTint;
                        vec4 clip = draw.transform * vec4(position, 1);
                        #if !OPENGL_CLIP_DEPTH
                        clip.z = (clip.z + clip.w) * 0.5;
                        #endif
                        gl_Position = clip;
                    }
                    """;
            String screenEffectFragment = solidHeader + VulkanTerrainPipeline.FRAME_UNIFORMS
                    + VulkanTerrainPipeline.ATLAS_MIP_LOD + """
                    layout(binding=0) uniform sampler2D screenTexture;
                    layout(location=0) in vec2 uv;
                    layout(location=1) flat in vec4 tint;
                    layout(location=0) out vec4 color;
                    void main() {
                        float lod = draw.mipmapped != 0 ? atlasMipLod(screenTexture, uv) : 0.0;
                        color = textureLod(screenTexture, uv, lod) * tint;
                    }
                    """;
            try (var effectVertex = VulkanGraphics.spirvModule(screenEffectVertex,
                         ShaderType.VERTEX, shaderc_glsl_vertex_shader, "screen_effect.vert");
                 var effectFragment = VulkanGraphics.spirvModule(screenEffectFragment,
                         ShaderType.FRAGMENT, shaderc_glsl_fragment_shader, "screen_effect.frag")) {
                var shaders = List.of(new CreateInfo.Shader("Screen effect vertex", "main", effectVertex),
                        new CreateInfo.Shader("Screen effect fragment", "main", effectFragment));
                var blended = new ColorTargetState(new BlendFunction(BlendFactor.SRC_ALPHA,
                        BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.ONE, BlendFactor.ZERO));
                blockScreenEffectPipeline = compileFeaturePipeline("Opaque block screen effect", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, true, ColorTargetState.DEFAULT, colorFormat, depthFormat);
                waterScreenEffectPipeline = compileFeaturePipeline("Underwater screen effect", shaders,
                        CompareOp.LESS_THAN_OR_EQUAL, true, true, blended, colorFormat, depthFormat);
                fireScreenEffectPipeline = compileFeaturePipeline("Fire screen effect", shaders,
                        CompareOp.ALWAYS_PASS, false, true, blended, colorFormat, depthFormat);
            }
        }
        reversedQuadIndices = VulkanQuadIndices.create(renderDevice, VulkanQuadIndices.CAPACITY, true);
    }

    private void compileNameTagPipelines(Material material, String name, List<CreateInfo.Shader> shaders,
                                         DepthStencilState depthStencil, ColorTargetState colorTarget,
                                         int colorFormat, int depthFormat) {
        var pipelines = new BackendRenderPipeline[VK_CULL_MODE_BACK_BIT + 1];
        for (int cullMode = VK_CULL_MODE_NONE; cullMode <= VK_CULL_MODE_BACK_BIT; cullMode++) {
            pipelines[cullMode] = compileFeaturePipeline(name, shaders, depthStencil, cullMode, colorTarget,
                    colorFormat, depthFormat, PrimitiveTopology.QUADS);
        }
        nameTagPipelines.put(material, pipelines);
    }

    private BackendRenderPipeline compileFeaturePipeline(String name, List<CreateInfo.Shader> shaders, CompareOp depthTest,
                                                         boolean depthWrite, boolean cull, ColorTargetState colorTarget,
                                                         int colorFormat, int depthFormat) {
        return compileFeaturePipeline(name, shaders, depthTest, depthWrite, cull, colorTarget,
                colorFormat, depthFormat, PrimitiveTopology.QUADS);
    }

    private BackendRenderPipeline compileFeaturePipeline(String name, List<CreateInfo.Shader> shaders, CompareOp depthTest,
                                                         boolean depthWrite, boolean cull, ColorTargetState colorTarget,
                                                         int colorFormat, int depthFormat, PrimitiveTopology topology) {
        return compileFeaturePipeline(name, shaders, new DepthStencilState(depthTest, depthWrite), cull,
                colorTarget, colorFormat, depthFormat, topology);
    }

    private BackendRenderPipeline compileFeaturePipeline(String name, List<CreateInfo.Shader> shaders, DepthStencilState depthStencil,
                                                         boolean cull, ColorTargetState colorTarget,
                                                         int colorFormat, int depthFormat, PrimitiveTopology topology) {
        return compileFeaturePipeline(name, shaders, depthStencil, cull ? VK_CULL_MODE_BACK_BIT : VK_CULL_MODE_NONE,
                colorTarget, colorFormat, depthFormat, topology);
    }

    private BackendRenderPipeline compileFeaturePipeline(String name, List<CreateInfo.Shader> shaders, DepthStencilState depthStencil,
                                                         int cullMode, ColorTargetState colorTarget,
                                                         int colorFormat, int depthFormat, PrimitiveTopology topology) {
        return compileFeaturePipeline(name, shaders, depthStencil, cullMode, colorTarget, colorFormat, depthFormat, topology, 1);
    }

    private BackendRenderPipeline compileLinePipeline(String name, List<CreateInfo.Shader> shaders, DepthStencilState depthStencil,
                                                     int colorFormat, int depthFormat, float width) {
        boolean expanded = width > 1 && !nativeWideLines;
        var topology = expanded ? PrimitiveTopology.TRIANGLES : PrimitiveTopology.DEBUG_LINES;
        return compileFeaturePipeline(name, shaders, depthStencil, VK_CULL_MODE_NONE, ColorTargetState.DEFAULT,
                colorFormat, depthFormat, topology, width, expanded);
    }

    private BackendRenderPipeline compileFeaturePipeline(String name, List<CreateInfo.Shader> shaders, DepthStencilState depthStencil,
                                                         int cullMode, ColorTargetState colorTarget,
                                                         int colorFormat, int depthFormat, PrimitiveTopology topology, float width) {
        return compileFeaturePipeline(name, shaders, depthStencil, cullMode, colorTarget, colorFormat, depthFormat, topology, width, false);
    }

    private BackendRenderPipeline compileFeaturePipeline(String name, List<CreateInfo.Shader> shaders, DepthStencilState depthStencil,
                                                         int cullMode, ColorTargetState colorTarget, int colorFormat, int depthFormat,
                                                         PrimitiveTopology topology, float width, boolean expandedLine) {
        var attributes = new ArrayList<>(List.of(new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RGB32_FLOAT),
                new CreateInfo.AttribBinding(0, 1, 12, GpuFormat.RGBA8_UNORM),
                new CreateInfo.AttribBinding(0, 2, 16, GpuFormat.RG32_FLOAT),
                new CreateInfo.AttribBinding(0, 3, 24, GpuFormat.R32_FLOAT),
                new CreateInfo.AttribBinding(1, 4, 0, GpuFormat.RGBA32_FLOAT),
                new CreateInfo.AttribBinding(1, 5, 16, GpuFormat.RGBA32_FLOAT)));
        int wordsPerVertex = WORDS_PER_VERTEX;
        if (expandedLine) {
            wordsPerVertex = WIDE_LINE_WORDS_PER_VERTEX;
            attributes.add(new CreateInfo.AttribBinding(0, 6, WORDS_PER_VERTEX * Integer.BYTES, GpuFormat.RGB32_FLOAT));
        }
        var state = new CreateInfo(name, shaders,
                List.of(new CreateInfo.VertexBuffer(0, wordsPerVertex * Integer.BYTES, 0),
                        new CreateInfo.VertexBuffer(1, MODEL_COLOR_BYTES, 1)),
                attributes, FEATURE_UNIFORMS, 0, depthStencil, PolygonMode.FILL, cullMode != VK_CULL_MODE_NONE, List.of(colorTarget), topology);
        return RenderPearlPlatform.compilePipeline(renderDevice, state, colorFormat, depthFormat, width,
                cullMode == VK_CULL_MODE_FRONT_BIT);
    }

    private BackendRenderPipeline compileMovingBlockPipeline(String name, List<CreateInfo.Shader> shaders,
                                                             boolean cull, ColorTargetState colorTarget,
                                                             int colorFormat, int depthFormat) {
        var state = new CreateInfo(name, shaders,
                List.of(new CreateInfo.VertexBuffer(0, VulkanParticleVertices.STRIDE, 0)),
                List.of(new CreateInfo.AttribBinding(0, 0, 0, GpuFormat.RGB32_FLOAT),
                        new CreateInfo.AttribBinding(0, 1, 12, GpuFormat.RG32_FLOAT),
                        new CreateInfo.AttribBinding(0, 2, 20, GpuFormat.RGBA8_UNORM),
                        new CreateInfo.AttribBinding(0, 3, 24, GpuFormat.RG16_SINT)),
                FEATURE_UNIFORMS, 0, new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, true),
                PolygonMode.FILL, cull, List.of(colorTarget), PrimitiveTopology.QUADS);
        return RenderPearlPlatform.compilePipeline(renderDevice, state, colorFormat, depthFormat);
    }

    private static void transformTextureUv(int[] vertices) {
        transformTextureUv(vertices, TextureUvOrder.MATRIX);
    }

    private static void transformTextureUv(int[] vertices, TextureUvOrder order) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer values = stack.mallocFloat(16);
            glGetFloatv(GL_TEXTURE_MATRIX, values);
            Matrix4f textureMatrix = new Matrix4f().set(values);
            Vector4f uv = new Vector4f();
            for (int i = 4; i < vertices.length; i += WORDS_PER_VERTEX) {
                uv.set(Float.intBitsToFloat(vertices[i]), Float.intBitsToFloat(vertices[i + 1]), 0, 1);
                if (order != TextureUvOrder.MATRIX) {
                    float s = uv.x;
                    float t = uv.y;
                    int slot = (i / WORDS_PER_VERTEX) & 3;
                    // World item glint changes the accumulation order at slots 1 and 2.
                    if (order == TextureUvOrder.Y_FIRST || order == TextureUvOrder.QUAD_SLOTS && (slot == 1 || slot == 2)) {
                        uv.x = Math.fma(s, textureMatrix.m00(), Math.fma(t, textureMatrix.m10(), textureMatrix.m30()));
                        uv.y = Math.fma(s, textureMatrix.m01(), Math.fma(t, textureMatrix.m11(), textureMatrix.m31()));
                    } else {
                        uv.x = Math.fma(t, textureMatrix.m10(), Math.fma(s, textureMatrix.m00(), textureMatrix.m30()));
                        uv.y = Math.fma(t, textureMatrix.m11(), Math.fma(s, textureMatrix.m01(), textureMatrix.m31()));
                    }
                } else {
                    textureMatrix.transform(uv);
                }
                vertices[i] = Float.floatToRawIntBits(uv.x);
                vertices[i + 1] = Float.floatToRawIntBits(uv.y);
            }
        }
    }

    private static boolean hasSourceAlphaBlend() {
        return glGetInteger(GL_BLEND_SRC) == GL_SRC_ALPHA && glGetInteger(GL_BLEND_DST) == GL_ONE_MINUS_SRC_ALPHA;
    }

    private static boolean hasMatchingAlphaBlend() {
        return glGetInteger(GL_BLEND_SRC_ALPHA) == GL_SRC_ALPHA
                && glGetInteger(GL_BLEND_DST_ALPHA) == GL_ONE_MINUS_SRC_ALPHA
                && glGetInteger(GL_BLEND_EQUATION_RGB) == GL_FUNC_ADD
                && glGetInteger(GL_BLEND_EQUATION_ALPHA) == GL_FUNC_ADD;
    }

    private static boolean hasAlphaReplacementBlend() {
        return glGetInteger(GL_BLEND_SRC_ALPHA) == GL_ONE
                && glGetInteger(GL_BLEND_DST_ALPHA) == GL_ZERO
                && glGetInteger(GL_BLEND_EQUATION_RGB) == GL_FUNC_ADD
                && glGetInteger(GL_BLEND_EQUATION_ALPHA) == GL_FUNC_ADD;
    }

    private static boolean isLivingAdditive() {
        return glIsEnabled(GL_BLEND) && glGetInteger(GL_BLEND_SRC) == GL_ONE
                && glGetInteger(GL_BLEND_DST) == GL_ONE;
    }

    private static boolean isArmorGlint() {
        return glIsEnabled(GL_BLEND) && glGetInteger(GL_BLEND_SRC) == GL_SRC_COLOR
                && glGetInteger(GL_BLEND_DST) == GL_ONE && glGetInteger(GL_DEPTH_FUNC) == GL_EQUAL
                && !glGetBoolean(GL_DEPTH_WRITEMASK);
    }

    static boolean supportsLivingLayer(boolean useLivingPipelines) {
        boolean textured = glIsEnabled(GL_TEXTURE_2D);
        boolean culled = glIsEnabled(GL_CULL_FACE);
        if (culled && glGetInteger(GL_CULL_FACE_MODE) == GL_FRONT_AND_BACK) return false;
        if (textured && isArmorGlint()) return !culled;
        int depthFunc = glGetInteger(GL_DEPTH_FUNC);
        if (depthFunc == GL_EQUAL && glGetBoolean(GL_DEPTH_WRITEMASK)) {
            return textured ? !glIsEnabled(GL_BLEND) || isLivingAdditive()
                    : glIsEnabled(GL_BLEND) && glGetInteger(GL_BLEND_SRC) == GL_SRC_ALPHA
                    && glGetInteger(GL_BLEND_DST) == GL_ONE_MINUS_SRC_ALPHA;
        }
        if (!textured || depthFunc != GL_LEQUAL) return false;
        if (culled) return glGetBoolean(GL_DEPTH_WRITEMASK) && (!glIsEnabled(GL_BLEND)
                || (useLivingPipelines && hasSourceAlphaBlend() && hasMatchingAlphaBlend()));
        return isLivingAdditive() || (glGetBoolean(GL_DEPTH_WRITEMASK)
                && (!glIsEnabled(GL_BLEND) || (glGetInteger(GL_BLEND_SRC) == GL_SRC_ALPHA
                && glGetInteger(GL_BLEND_DST) == GL_ONE_MINUS_SRC_ALPHA)));
    }

    private static void prepareLighting(int[] vertices, boolean useCurrentNormal) {
        if (!glIsEnabled(GL_LIGHTING)) {
            for (int i = 6; i < vertices.length; i += WORDS_PER_VERTEX) vertices[i] = Float.floatToRawIntBits(1);
            return;
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer values = stack.mallocFloat(16);
            glGetFloatv(GL_MODELVIEW_MATRIX, values);
            // Match the legacy normal matrix by rounding after inversion and before rescaling.
            Matrix4f inverse = new Matrix4f(new Matrix4d().set(values).invert());
            float rescale = 1;
            if (glIsEnabled(GL_RESCALE_NORMAL)) {
                rescale = 1 / new Vector3f(inverse.m02(), inverse.m12(), inverse.m22()).length();
            }
            boolean normalize = glIsEnabled(GL_NORMALIZE);
            inverse.transpose();
            glGetLightfv(GL_LIGHT0, GL_POSITION, values);
            Vector3f light0 = new Vector3f(values.get(0), values.get(1), values.get(2));
            glGetLightfv(GL_LIGHT1, GL_POSITION, values);
            Vector3f light1 = new Vector3f(values.get(0), values.get(1), values.get(2));
            // Fixed-function lighting uses unit directions even if the lights were set under a scaled modelview.
            if (Math.abs(light0.lengthSquared() - 1.0F) > 1.0E-6F) light0.normalize();
            if (Math.abs(light1.lengthSquared() - 1.0F) > 1.0E-6F) light1.normalize();
            Vector3f currentNormal = new Vector3f();
            if (useCurrentNormal) {
                glGetFloatv(GL_CURRENT_NORMAL, values);
                currentNormal.set(values.get(0), values.get(1), values.get(2));
            }
            Vector3f normal = new Vector3f();
            for (int i = 6; i < vertices.length; i += WORDS_PER_VERTEX) {
                int packed = vertices[i];
                if (useCurrentNormal) {
                    normal.set(currentNormal);
                } else {
                    normal.set((byte) packed / 127.0F, (byte) (packed >>> 8) / 127.0F, (byte) (packed >>> 16) / 127.0F);
                }
                inverse.transformDirection(normal).mul(rescale);
                if (normalize) normal.normalize();
                float diffuse = 0.4F + 0.6F * Math.max(0, normal.dot(light0)) + 0.6F * Math.max(0, normal.dot(light1));
                // A collapsed model-view, as used by the achievement tree, contributes only ambient light.
                if (Float.isNaN(diffuse)) diffuse = 0.4F;
                vertices[i] = Float.floatToRawIntBits(diffuse);
            }
        }
    }

    void prepare(Submissions submissions, VulkanGuiRenderer.RenderState gui) {
        if (submissions.isEmpty() && gui.items.isEmpty() && gui.entity == null && renderPearlTextures.isEmpty()) return;
        var image = submissions.glintTexture;
        if (image != null && glintImage != image) {
            var replacement = image.uploadSampled(renderDevice, "Item glint");
            if (glintTexture != null) glintTexture.close();
            glintTexture = replacement;
            glintImage = image;
        }
        // Keep textures referenced by an already submitted draw until that frame finishes.
        var images = Collections.newSetFromMap(new IdentityHashMap<VulkanTextureBindings.Image, Boolean>());
        images.addAll(submissions.textureImages.values());
        var batches = new ArrayList<>(List.of(submissions.drops, submissions.litParticles, submissions.firstPersonItems,
                submissions.screenEffects, submissions.debugCrosshair, submissions.entityOutlines));
        for (var item : gui.items) batches.add(item.model());
        if (gui.entity != null) batches.add(gui.entity);
        int geometryBytes = 0;
        int models = 0;
        for (Batch batch : batches) {
            geometryBytes += batch.bytes;
            models += batch.models.size();
            for (Submit model : batch.models) {
                if (model.texture != null) images.add(model.texture);
            }
        }
        renderPearlTextures.entrySet().removeIf(entry -> {
            if (images.contains(entry.getKey())) return false;
            entry.getValue().close();
            return true;
        });
        // Store one tint and overlay pair per draw after the shared geometry stream.
        int bytes = geometryBytes + models * MODEL_COLOR_BYTES;
        if (bytes == 0) return;
        if (vertices == null || vertices.size() < bytes) {
            var replacement = renderDevice.createBuffer(() -> "Item feature vertices",
                    GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, bytes);
            if (vertices != null) {
                mappedVertices.close();
                vertices.close();
            }
            vertices = replacement;
            mappedVertices = vertices.map(false, true);
        }
        ByteBuffer colors = mappedVertices.data();
        var target = colors.asIntBuffer();
        int colorOffset = geometryBytes;
        for (Batch batch : batches) {
            batch.colorOffset = colorOffset;
            batch.firstVertex = target.position() / WORDS_PER_VERTEX;
            for (Submit model : batch.models) {
                target.put(model.quads);
                model.tint.get(colorOffset, colors);
                model.overlay.get(colorOffset + 4 * Float.BYTES, colors);
                colorOffset += MODEL_COLOR_BYTES;
                String textureName = switch (model.material) {
                    case FRAMED_COMPASS -> "Framed compass sprite";
                    case BUILT_IN_MODEL -> "Built-in item model";
                    case SHADOW -> "Entity shadow";
                    case FOOTPRINT -> "Footprint particle";
                    case MOB_APPEARANCE -> "Elder guardian texture";
                    case BLENDED_LIVING_MODEL -> "Blended living model texture";
                    case BLENDED_LIVING_MODEL_REPLACE_ALPHA -> "Blended living model texture with alpha replacement";
                    case EXPERIENCE_ORB, EXPERIENCE_ORB_BLENDED -> "Experience orb";
                    case ARROW, ARROW_BLENDED -> "Arrow";
                    case EXPLOSION, EXPLOSION_BLENDED -> "Explosion particle";
                    case MODEL_BLEND, OPAQUE_MODEL, LIVING_TRANSLUCENT,
                            OPAQUE_LIVING_MODEL, OPAQUE_LIVING_MODEL_NO_DEPTH_WRITE, TRANSLUCENT_LIVING_MODEL -> "Living model";
                    case OPAQUE_CUSTOM_GEOMETRY -> "Opaque entity texture";
                    case LIVING_ADDITIVE, LIVING_ADDITIVE_NO_DEPTH_WRITE -> "Additive living layer";
                    case LIVING_ADDITIVE_EQUAL -> "Depth-equal eyes";
                    case LIVING_OPAQUE_EQUAL -> "Depth-equal dissolve body";
                    case DRAGON_DISSOLVE_MASK -> "Dragon dissolve mask";
                    case DRAGON_BEAM -> "Dragon healing beam";
                    case BLOCK_ENTITY_CRUMBLING -> "Block entity crumbling overlay";
                    case SIGN_GLYPH -> "Sign glyph atlas";
                    case NAME_TAG_GLYPH, NAME_TAG_SEE_THROUGH_GLYPH -> "Name tag glyph atlas";
                    case MAP_OPAQUE -> "Map background or decoration atlas";
                    case MAP_PIXELS -> "Map pixels";
                    case WATER_SCREEN_EFFECT -> "Underwater overlay";
                    case BEACON_CORE, BEACON_GLOW -> "Beacon beam";
                    case END_PORTAL_BASE -> "End portal sky";
                    case END_PORTAL_ADDITIVE -> "End portal layers";
                    case ARMOR_GLINT -> "Armor glint";
                    default -> null;
                };
                if (textureName != null) {
                    renderPearlTextures.computeIfAbsent(model.texture, imageKey -> imageKey.uploadSampled(renderDevice, textureName));
                }
            }
        }
    }

    void drawGuiItem(RenderPassBackend pass, VulkanTerrainPipeline terrain, GpuBuffer indices,
                     VulkanTexture atlas, VulkanTexture whiteLightmap, Batch batch, RenderArea area,
                     boolean straightAlpha, boolean glint) {
        if (straightAlpha && !glint) {
            drawFeature(pass, terrain, indices, atlas, whiteLightmap, straightGuiItemPipeline, batch,
                    batch.models.getFirst(), batch.firstVertex, 0, area);
        } else {
            draw(pass, terrain, indices, atlas, whiteLightmap, batch, batch.firstVertex, area, glint);
        }
    }

    void drawGuiEntity(RenderPassBackend pass, VulkanTerrainPipeline terrain, GpuBuffer indices,
                       VulkanTexture atlas, VulkanTexture lightmap, Batch batch, RenderArea area) {
        draw(pass, terrain, indices, atlas, lightmap, batch, batch.firstVertex, area);
    }

    void draw(RenderPassBackend pass, VulkanTerrainPipeline terrain, GpuBuffer indices,
              VulkanTexture atlas, VulkanTexture lightmap, Batch batch, int firstVertex, RenderArea view) {
        draw(pass, terrain, indices, atlas, lightmap, batch, firstVertex, view, false);
    }

    private void draw(RenderPassBackend pass, VulkanTerrainPipeline terrain, GpuBuffer indices,
                      VulkanTexture atlas, VulkanTexture lightmap, Batch batch, int firstVertex, RenderArea view,
                      boolean glintOverBackground) {
        int instance = 0;
        for (Submit model : batch.models) {
            BackendRenderPipeline featurePipeline = switch (model.material) {
                case EXPLOSION_BLENDED, EXPERIENCE_ORB_BLENDED, ARROW_BLENDED -> solidItemPipeline;
                case BUILT_IN_MODEL, HELD_ITEM, FRAMED_COMPASS, BAKED_THROWN_ITEM -> model.cullMode == VK_CULL_MODE_NONE
                        ? solidUnculledModelPipeline : solidItemPipeline;
                case HELD_ITEM_NO_DEPTH_WRITE -> model.cullMode == VK_CULL_MODE_NONE
                        ? heldItemNoDepthWriteUnculledPipeline : heldItemNoDepthWritePipeline;
                case GUI_ITEM_NO_DEPTH_TEST -> model.cullMode == VK_CULL_MODE_NONE
                        ? unculledGuiItemNoDepthTestPipeline : guiItemNoDepthTestPipeline;
                case HELD_GLINT, THROWN_ITEM_GLINT -> {
                    if (glintOverBackground) yield flattenedGuiGlintPipeline;
                    yield model.cullMode == VK_CULL_MODE_NONE ? unculledGlintPipeline : solidGlintPipeline;
                }
                case SHADOW -> shadowPipeline;
                case FOOTPRINT -> footprintPipeline;
                case MOB_APPEARANCE -> blendedUnculledModelPipeline;
                case ENTITY_OUTLINE -> entityOutlinePipeline;
                case TRANSLUCENT_ENTITY_OUTLINE -> translucentEntityOutlinePipeline;
                case BLENDED_LIVING_MODEL -> switch (model.cullMode) {
                    case VK_CULL_MODE_FRONT_BIT -> blendedFrontCulledModelPipeline;
                    case VK_CULL_MODE_BACK_BIT -> blendedModelPipeline;
                    default -> blendedUnculledModelPipeline;
                };
                case BLENDED_LIVING_MODEL_REPLACE_ALPHA -> model.cullMode == VK_CULL_MODE_NONE
                        ? solidUnculledModelPipeline : solidItemPipeline;
                case FIRE, EXPLOSION -> firePipeline;
                case EXPERIENCE_ORB, ARROW -> opaqueLivingModelPipeline;
                case OPAQUE_LIVING_MODEL, DRAGON_DISSOLVE_MASK, THROWN_ITEM -> switch (model.cullMode) {
                    case VK_CULL_MODE_FRONT_BIT -> opaqueFrontCulledLivingModelPipeline;
                    case VK_CULL_MODE_NONE -> opaqueUnculledLivingModelPipeline;
                    default -> opaqueLivingModelPipeline;
                };
                case OPAQUE_CUSTOM_GEOMETRY -> model.cullMode == VK_CULL_MODE_NONE
                        ? opaqueUnculledLivingModelPipeline : opaqueLivingModelPipeline;
                case OPAQUE_LIVING_MODEL_NO_DEPTH_WRITE -> model.cullMode == VK_CULL_MODE_NONE
                        ? opaqueUnculledLivingModelNoDepthWritePipeline : opaqueLivingModelNoDepthWritePipeline;
                case TRANSLUCENT_LIVING_MODEL -> model.cullMode == VK_CULL_MODE_NONE
                        ? translucentUnculledLivingModelPipeline : translucentLivingModelPipeline;
                case LIVING_ADDITIVE -> livingAdditivePipeline;
                case LIVING_ADDITIVE_NO_DEPTH_WRITE -> livingAdditiveNoDepthWritePipeline;
                case LIVING_ADDITIVE_EQUAL -> model.cullMode == VK_CULL_MODE_NONE
                        ? livingAdditiveEqualUnculledPipeline : livingAdditiveEqualPipeline;
                case LIVING_OPAQUE_EQUAL -> switch (model.cullMode) {
                    case VK_CULL_MODE_FRONT_BIT -> livingOpaqueEqualFrontCulledPipeline;
                    case VK_CULL_MODE_NONE -> livingOpaqueEqualUnculledPipeline;
                    default -> livingOpaqueEqualPipeline;
                };
                case LIVING_COLOR_EQUAL -> model.cullMode == VK_CULL_MODE_NONE
                        ? livingColorEqualUnculledPipeline : livingColorEqualPipeline;
                case DRAGON_RAYS -> dragonRaysPipeline;
                case FISHING_LINE -> fishingLinePipeline;
                case WIDE_FISHING_LINE -> wideFishingLinePipeline;
                case GIZMO_LINES -> gizmoLinePipeline;
                case DEBUG_CROSSHAIR -> debugCrosshairPipeline;
                case GIZMO_WIDE_LINES -> wideGizmoLinePipeline;
                case GIZMO_OUTLINE_LINES -> gizmoOutlineLinePipeline;
                case GIZMO_OUTLINE_WIDE_LINES -> wideGizmoOutlineLinePipeline;
                case LIGHTNING -> model.cullMode == VK_CULL_MODE_NONE ? lightningUnculledPipeline : lightningPipeline;
                case LEASH -> leashPipeline;
                case LEASH_SMOOTH -> smoothLeashPipeline;
                case DRAGON_BEAM -> dragonBeamPipeline;
                case BLOCK_ENTITY_CRUMBLING -> model.cullMode == VK_CULL_MODE_NONE
                        ? blockEntityCrumblingUnculledPipeline : blockEntityCrumblingPipeline;
                case SIGN_GLYPH -> model.cullMode == VK_CULL_MODE_NONE ? signGlyphUnculledPipeline : signGlyphPipeline;
                case SIGN_DECORATION -> model.cullMode == VK_CULL_MODE_NONE
                        ? signDecorationUnculledPipeline : signDecorationPipeline;
                case NAME_TAG_GLYPH, NAME_TAG_DECORATION, NAME_TAG_BACKGROUND, NAME_TAG_SEE_THROUGH_GLYPH, NAME_TAG_SEE_THROUGH_COLOR ->
                        nameTagPipelines.get(model.material)[model.cullMode];
                case BEACON_CORE -> beaconCorePipeline;
                case BEACON_GLOW -> beaconGlowPipeline;
                case END_PORTAL_BASE -> model.cullMode == VK_CULL_MODE_NONE
                        ? endPortalBaseUnculledPipeline : endPortalBasePipeline;
                case END_PORTAL_ADDITIVE -> model.cullMode == VK_CULL_MODE_NONE
                        ? endPortalAdditiveUnculledPipeline : endPortalAdditivePipeline;
                case MOVING_BLOCK -> model.cullMode == VK_CULL_MODE_NONE ? movingBlockUnculledPipeline : movingBlockPipeline;
                case MOVING_BLOCK_OPAQUE -> model.cullMode == VK_CULL_MODE_NONE
                        ? movingBlockOpaqueUnculledPipeline : movingBlockOpaquePipeline;
                case BLOCK_MODEL -> model.cullMode == VK_CULL_MODE_NONE ? blockModelUnculledPipeline : blockModelPipeline;
                case BLOCK_MODEL_FLASH -> model.cullMode == VK_CULL_MODE_NONE
                        ? blockModelFlashUnculledPipeline : blockModelFlashPipeline;
                case BLOCK_MODEL_FLASH_OFFSET -> model.cullMode == VK_CULL_MODE_NONE
                        ? blockModelFlashOffsetUnculledPipeline : blockModelFlashOffsetPipeline;
                case ARMOR_GLINT -> unculledGlintPipeline;
                case MAP_OPAQUE -> model.cullMode == VK_CULL_MODE_NONE
                        ? opaqueUnculledLivingModelPipeline : opaqueLivingModelPipeline;
                case MAP_PIXELS -> model.cullMode == VK_CULL_MODE_NONE ? mapPixelsUnculledPipeline : mapPixelsPipeline;
                case BLOCK_SCREEN_EFFECT -> blockScreenEffectPipeline;
                case WATER_SCREEN_EFFECT -> waterScreenEffectPipeline;
                case FIRE_SCREEN_EFFECT -> fireScreenEffectPipeline;
                case MODEL_BLEND -> blendedUnculledModelPipeline;
                case OPAQUE_MODEL -> switch (model.cullMode) {
                    case VK_CULL_MODE_FRONT_BIT -> opaqueFrontCulledLivingModelPipeline;
                    case VK_CULL_MODE_BACK_BIT -> opaqueLivingModelPipeline;
                    default -> opaqueUnculledLivingModelPipeline;
                };
                case LIVING_TRANSLUCENT -> translucentUnculledLivingModelPipeline;
            };
            VulkanTexture texture = switch (model.material) {
                case HELD_GLINT, THROWN_ITEM_GLINT -> glintTexture;
                case BUILT_IN_MODEL, FRAMED_COMPASS, SHADOW, FOOTPRINT, EXPLOSION, EXPLOSION_BLENDED, EXPERIENCE_ORB, EXPERIENCE_ORB_BLENDED,
                        ARROW, ARROW_BLENDED, MOB_APPEARANCE, BLENDED_LIVING_MODEL, BLENDED_LIVING_MODEL_REPLACE_ALPHA,
                        MODEL_BLEND, OPAQUE_MODEL, LIVING_TRANSLUCENT, OPAQUE_LIVING_MODEL, TRANSLUCENT_LIVING_MODEL,
                        OPAQUE_LIVING_MODEL_NO_DEPTH_WRITE, LIVING_ADDITIVE, LIVING_ADDITIVE_NO_DEPTH_WRITE, LIVING_ADDITIVE_EQUAL, LIVING_OPAQUE_EQUAL,
                        DRAGON_DISSOLVE_MASK, DRAGON_BEAM, ARMOR_GLINT, BLOCK_ENTITY_CRUMBLING, SIGN_GLYPH,
                        NAME_TAG_GLYPH, NAME_TAG_SEE_THROUGH_GLYPH,
                        BEACON_CORE, BEACON_GLOW, END_PORTAL_BASE, END_PORTAL_ADDITIVE, OPAQUE_CUSTOM_GEOMETRY,
                        MAP_OPAQUE, MAP_PIXELS, WATER_SCREEN_EFFECT ->
                        renderPearlTextures.get(model.texture);
                default -> atlas;
            };
            GpuBuffer featureIndices = model.cullMode == VK_CULL_MODE_FRONT_BIT
                    && (model.material == Material.LIVING_ADDITIVE_EQUAL
                        || model.material == Material.LIVING_COLOR_EQUAL
                        || model.material == Material.OPAQUE_CUSTOM_GEOMETRY
                        || model.material == Material.LIGHTNING
                        || model.material == Material.SIGN_GLYPH
                        || model.material == Material.SIGN_DECORATION
                        || model.material == Material.MAP_OPAQUE
                        || model.material == Material.MAP_PIXELS
                        || model.material == Material.HELD_ITEM
                        || model.material == Material.BAKED_THROWN_ITEM
                        || model.material == Material.FRAMED_COMPASS
                        || model.material == Material.HELD_ITEM_NO_DEPTH_WRITE
                        || model.material == Material.GUI_ITEM_NO_DEPTH_TEST
                        || model.material == Material.HELD_GLINT
                        || model.material == Material.THROWN_ITEM_GLINT
                        || model.material == Material.END_PORTAL_BASE
                        || model.material == Material.END_PORTAL_ADDITIVE
                        || model.material == Material.MOVING_BLOCK
                        || model.material == Material.MOVING_BLOCK_OPAQUE
                        || model.material == Material.BLOCK_MODEL
                        || model.material == Material.BLOCK_MODEL_FLASH
                        || model.material == Material.BLOCK_MODEL_FLASH_OFFSET
                        || model.material == Material.BLOCK_ENTITY_CRUMBLING)
                    ? reversedQuadIndices : indices;
            drawFeature(pass, terrain, featureIndices, texture, lightmap, featurePipeline, batch, model, firstVertex, instance++, view);
            firstVertex += model.quads.length / WORDS_PER_VERTEX;
        }
    }

    private void drawFeature(RenderPassBackend pass, VulkanTerrainPipeline terrain, GpuBuffer indices,
                             VulkanTexture texture, VulkanTexture lightmap, BackendRenderPipeline pipeline, Batch batch, Submit model,
                             int firstVertex, int instance, RenderArea view) {
        pass.setPipeline(pipeline);
        pass.setUniform(0, texture.renderPearlBinding());
        pass.setUniform(1, terrain.frameUniforms());
        pass.setUniform(2, lightmap.renderPearlBinding());
        boolean nonIndexed = switch (model.material) {
            case DRAGON_RAYS, FISHING_LINE, WIDE_FISHING_LINE, GIZMO_LINES, GIZMO_WIDE_LINES, GIZMO_OUTLINE_LINES, GIZMO_OUTLINE_WIDE_LINES,
                    LEASH, LEASH_SMOOTH, DEBUG_CROSSHAIR -> true;
            default -> false;
        };
        if (!nonIndexed) pass.setIndexBuffer(indices, IndexType.INT);
        pass.setVertexBuffer(0, vertices.slice());
        pass.setVertexBuffer(1, vertices.slice(batch.colorOffset, (long) batch.models.size() * MODEL_COLOR_BYTES));

        int alignment = renderDevice.getDeviceInfo().limits().minUniformOffsetAlignment();
        try (var uniform = renderDevice.createCommandEncoder().transientMemory()
                .allocateGpuMapped(UNIFORM_BYTES, alignment, GpuBuffer.USAGE_UNIFORM);
             MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = uniform.data();
            data.put(0, model.pose.constants(stack), 0, VulkanFogState.BYTES);
            writeItemParameters(data, VulkanFogState.BYTES, model);
            pass.setUniform(3, uniform.slice());
            if (!nativeWideLines && (model.material == Material.GIZMO_WIDE_LINES
                    || model.material == Material.GIZMO_OUTLINE_WIDE_LINES || model.material == Material.WIDE_FISHING_LINE)) {
                VulkanWideLines.writeViewport(data, VIEWPORT_OFFSET, view);
                drawWideLineFallback(pass, model.quads, instance, model.material == Material.WIDE_FISHING_LINE);
                return;
            }
            if (nonIndexed) {
                pass.draw(model.quads.length / WORDS_PER_VERTEX, 1, firstVertex, instance);
                return;
            }
            int quads = model.quads.length / (4 * WORDS_PER_VERTEX);
            for (int first = 0; first < quads; first += VulkanQuadIndices.CAPACITY) {
                int count = Math.min(quads - first, VulkanQuadIndices.CAPACITY);
                pass.drawIndexed(count * 6, 1, 0, firstVertex + first * 4, instance);
            }
        }
    }

    private void drawWideLineFallback(RenderPassBackend pass, int[] segments, int instance, boolean strip) {
        var memory = renderDevice.createCommandEncoder().transientMemory();
        int vertexCount = segments.length / (2 * WORDS_PER_VERTEX) * VulkanWideLines.VERTICES_PER_SEGMENT;
        try (var expanded = memory.allocateGpuMapped((long) vertexCount * WIDE_LINE_WORDS_PER_VERTEX * Integer.BYTES,
                Float.BYTES, GpuBuffer.USAGE_VERTEX)) {
            var target = expanded.data().asIntBuffer();
            for (int first = 0; first < segments.length; first += 2 * WORDS_PER_VERTEX) {
                int second = first + WORDS_PER_VERTEX;
                int previous = strip && first != 0 ? first - 2 * WORDS_PER_VERTEX : first;
                // The expansion shader takes the second endpoint from the UV and lighting attributes.
                for (int vertex = 0; vertex < VulkanWideLines.VERTICES_PER_SEGMENT; vertex++) {
                    target.put(segments, first, 4).put(segments, second, 3).put(segments, previous, 3);
                }
            }
            pass.setVertexBuffer(0, expanded.slice());
            pass.draw(vertexCount, 1, 0, instance);
        }
    }

    private static void writeItemParameters(ByteBuffer data, int offset, Submit model) {
        data.putFloat(offset, model.blockLight).putFloat(offset + Float.BYTES, model.skyLight);
        data.putInt(offset + 2 * Float.BYTES, model.mipmapped ? 1 : 0);
        data.putInt(offset + 3 * Float.BYTES, model.lightmapped ? 1 : 0);
    }

    @Override
    public void close() {
        if (vertices != null) {
            mappedVertices.close();
            vertices.close();
        }
        solidItemPipeline.close();
        straightGuiItemPipeline.close();
        guiItemNoDepthTestPipeline.close();
        unculledGuiItemNoDepthTestPipeline.close();
        flattenedGuiGlintPipeline.close();
        solidGlintPipeline.close();
        solidUnculledModelPipeline.close();
        shadowPipeline.close();
        footprintPipeline.close();
        blendedModelPipeline.close();
        blendedFrontCulledModelPipeline.close();
        blendedUnculledModelPipeline.close();
        firePipeline.close();
        entityOutlinePipeline.close();
        translucentEntityOutlinePipeline.close();
        opaqueLivingModelPipeline.close();
        opaqueFrontCulledLivingModelPipeline.close();
        opaqueUnculledLivingModelPipeline.close();
        opaqueLivingModelNoDepthWritePipeline.close();
        opaqueUnculledLivingModelNoDepthWritePipeline.close();
        translucentLivingModelPipeline.close();
        translucentUnculledLivingModelPipeline.close();
        livingAdditivePipeline.close();
        livingAdditiveNoDepthWritePipeline.close();
        livingAdditiveEqualPipeline.close();
        livingAdditiveEqualUnculledPipeline.close();
        livingOpaqueEqualPipeline.close();
        livingOpaqueEqualFrontCulledPipeline.close();
        livingOpaqueEqualUnculledPipeline.close();
        livingColorEqualPipeline.close();
        livingColorEqualUnculledPipeline.close();
        reversedQuadIndices.close();
        unculledGlintPipeline.close();
        heldItemNoDepthWritePipeline.close();
        heldItemNoDepthWriteUnculledPipeline.close();
        dragonRaysPipeline.close();
        lightningPipeline.close();
        lightningUnculledPipeline.close();
        dragonBeamPipeline.close();
        blockEntityCrumblingPipeline.close();
        blockEntityCrumblingUnculledPipeline.close();
        fishingLinePipeline.close();
        wideFishingLinePipeline.close();
        gizmoLinePipeline.close();
        debugCrosshairPipeline.close();
        wideGizmoLinePipeline.close();
        gizmoOutlineLinePipeline.close();
        wideGizmoOutlineLinePipeline.close();
        leashPipeline.close();
        smoothLeashPipeline.close();
        signGlyphPipeline.close();
        for (var pipelines : nameTagPipelines.values()) {
            for (var pipeline : pipelines) pipeline.close();
        }
        signGlyphUnculledPipeline.close();
        signDecorationPipeline.close();
        signDecorationUnculledPipeline.close();
        beaconCorePipeline.close();
        beaconGlowPipeline.close();
        movingBlockPipeline.close();
        movingBlockUnculledPipeline.close();
        movingBlockOpaquePipeline.close();
        movingBlockOpaqueUnculledPipeline.close();
        blockScreenEffectPipeline.close();
        waterScreenEffectPipeline.close();
        fireScreenEffectPipeline.close();
        mapPixelsPipeline.close();
        mapPixelsUnculledPipeline.close();
        blockModelPipeline.close();
        blockModelUnculledPipeline.close();
        blockModelFlashPipeline.close();
        blockModelFlashUnculledPipeline.close();
        blockModelFlashOffsetPipeline.close();
        blockModelFlashOffsetUnculledPipeline.close();
        endPortalBasePipeline.close();
        endPortalBaseUnculledPipeline.close();
        endPortalAdditivePipeline.close();
        endPortalAdditiveUnculledPipeline.close();
        if (glintTexture != null) glintTexture.close();
        renderPearlTextures.values().forEach(VulkanTexture::close);
    }
}
