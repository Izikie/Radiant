package net.radiant.render.vulkan;

import com.mojang.renderpearl.api.commands.RenderPass.RenderArea;

import java.nio.ByteBuffer;

/** Expands Radiant's two-pixel aliased lines when Vulkan Bresenham lines are unavailable. */
final class VulkanWideLines {
    static final int VERTICES_PER_SEGMENT = 6;

    static final String VERTEX = """
            layout(location=4) flat out vec4 lineEnds;
            layout(location=5) flat out vec3 lineDepth;
            layout(location=6) flat out vec4 lineEye;
            layout(location=7) flat out vec2 linePrevious;

            vec2 clipLine(vec4 start, vec4 end) {
                vec2 interval = vec2(0, 1);
                for (int axis = 0; axis < 3; ++axis) {
                    for (int side = -1; side <= 1; side += 2) {
                        float a = start.w + side * start[axis];
                        float b = end.w + side * end[axis];
                        if (a < 0.0 && b < 0.0) return vec2(1, 0);
                        if (a < 0.0) interval.x = max(interval.x, a / (a - b));
                        if (b < 0.0) interval.y = min(interval.y, a / (a - b));
                    }
                }
                return interval;
            }

            vec4 expandWideLine(vec4 start, vec4 end, vec4 previous, vec4 viewport, float startEye, float endEye) {
                vec2 interval = clipLine(start, end);
                vec4 a = mix(start, end, interval.x);
                vec4 b = mix(start, end, interval.y);
                if (interval.x >= interval.y || a.w <= 0.0 || b.w <= 0.0) return vec4(2, 2, 2, 1);
                vec2 first = (a.xy / a.w * 0.5 + 0.5) * viewport.xy + viewport.zw;
                vec2 last = (b.xy / b.w * 0.5 + 0.5) * viewport.xy + viewport.zw;
                vec2 delta = last - first;
                bool xMajor = abs(delta.x) >= abs(delta.y);
                vec2 minor = xMajor ? vec2(0, 1) : vec2(1, 0);
                float span = max(abs(delta.x), abs(delta.y));
                if (span == 0.0) return vec4(2, 2, 2, 1);
                vec2 tangent = delta / span;
                lineEnds = vec4(first, last);
                linePrevious = first;
                if (interval.x == 0.0) {
                    vec4 prior = mix(previous, start, clipLine(previous, start).x);
                    if (prior.w > 0.0) linePrevious = (prior.xy / prior.w * 0.5 + 0.5) * viewport.xy + viewport.zw;
                }
                lineDepth = vec3(a.z / a.w, b.z / b.w, xMajor ? 0.0 : 1.0);
                lineEye = vec4(mix(startEye, endEye, interval.x) / a.w,
                        mix(startEye, endEye, interval.y) / b.w, 1.0 / a.w, 1.0 / b.w);
                int corner = gl_VertexIndex % 6;
                bool second = corner == 1 || corner == 2 || corner == 4;
                bool upper = corner == 2 || corner == 4 || corner == 5;
                vec4 clip = second ? b : a;
                // Follow the slope past each endpoint so the quad cannot cut off a widened pixel.
                vec2 expansion = minor * (upper ? 2.0 : -2.0) + tangent * (second ? 1.5 : -1.5);
                clip.xy += expansion * 2.0 * clip.w / viewport.xy;
                return clip;
            }
            """;

    static void writeViewport(ByteBuffer uniform, int offset, RenderArea view) {
        uniform.putFloat(offset, view.width()).putFloat(offset + Float.BYTES, view.height())
                .putFloat(offset + 2 * Float.BYTES, view.x()).putFloat(offset + 3 * Float.BYTES, view.y());
    }

    static final String FRAGMENT = """
            layout(location=4) flat in vec4 lineEnds;
            layout(location=5) flat in vec3 lineDepth;
            layout(location=6) flat in vec4 lineEye;
            layout(location=7) flat in vec2 linePrevious;

            vec2 rotateDiamond(vec2 p) {
                return vec2(p.x + p.y, p.x - p.y);
            }

            bool coversMinorPixel(float pixel, float position) {
                return abs(pixel - (floor(position - 0.5) + 1.0)) <= 0.5;
            }

            float wideLineEyeZ(bool snapCoverage) {
                int major = int(lineDepth.z);
                int minor = 1 - major;
                vec2 pixel = gl_FragCoord.xy;
                float tRaw = (pixel[major] - lineEnds[major]) / (lineEnds[major + 2] - lineEnds[major]);
                float t = clamp(tRaw, 0.0, 1.0);
                // OpenGL chooses the major-axis span with the center line and widens it along the minor axis.
                float minorPosition = mix(lineEnds[minor], lineEnds[minor + 2], t);
                if (snapCoverage) {
                    // Match the outline's half-pixel ties on OpenGL's eight-bit subpixel grid.
                    vec4 snapped = roundEven(lineEnds * 256.0) / 256.0;
                    float span = snapped[major + 2] - snapped[major];
                    if (span != 0.0) {
                        float snappedT = clamp((pixel[major] - snapped[major]) / span, 0.0, 1.0);
                        minorPosition = mix(snapped[minor], snapped[minor + 2], snappedT);
                    }
                }
                if (!coversMinorPixel(pixel[minor], minorPosition)) discard;
                // At a strip join, keep the common minor-axis pixels where the column still lies on the preceding segment.
                vec2 incoming = lineEnds.xy - linePrevious;
                float previousDistance = pixel[major] - linePrevious[major];
                if (tRaw < 0.0 && abs(incoming[major]) >= abs(incoming[minor])
                        && incoming[major] * (lineEnds[major + 2] - lineEnds[major]) > 0.0
                        && abs(previousDistance) <= abs(incoming[major]) && previousDistance * incoming[major] >= 0.0) {
                    float previousMinorPosition = mix(linePrevious[minor], lineEnds[minor], previousDistance / incoming[major]);
                    if (!coversMinorPixel(pixel[minor], previousMinorPosition)) discard;
                }
                pixel[minor] = floor(mix(lineEnds[minor], lineEnds[minor + 2], tRaw)) + 0.5;
                vec2 start = lineEnds.xy - pixel - vec2(0.0001, 0.00001);
                vec2 end = lineEnds.zw - pixel - vec2(0.0001, 0.00001);
                vec2 a = rotateDiamond(start);
                vec2 delta = rotateDiamond(end - start);
                vec2 divisor = mix(delta, vec2(0.0000001), equal(delta, vec2(0)));
                vec2 t0 = (-0.5 - a) / divisor;
                vec2 t1 = (0.5 - a) / divisor;
                vec2 near = min(t0, t1);
                vec2 far = max(t0, t1);
                float entry = max(near.x, near.y);
                float exit = min(far.x, far.y);
                if (exit <= max(entry, 0.0) || exit >= 1.0) discard;
                gl_FragDepth = mix(lineDepth.x, lineDepth.y, t) * 0.5 + 0.5;
                return mix(lineEye.x, lineEye.y, t) / mix(lineEye.z, lineEye.w, t);
            }
            """;

    private VulkanWideLines() {
    }
}
