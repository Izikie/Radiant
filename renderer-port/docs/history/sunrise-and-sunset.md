# Sunrise and sunset

At `b6fa98c4` the Vulkan sky draws Radiant's 18-vertex twilight fan between the upper and lower sky planes. The comparison replays the OpenGL fan in that same position with its original transform, packed vertex colors and blend factors.

On the RX 7900 XT at 854 × 480, the horizon sweep matched all 53 terrain-populated samples across display lists and VBOs with regions off and on. The fixture fixed the client time at 14,000 ticks for dusk and 22,000 for dawn and rotated the camera through both horizons. Omitting only the Vulkan fan produced 484,145 differing pixels at dusk and 435,696 at dawn. Under `renderer-port/local/parity/runs/`, see `run-ax1lk5do` for the sweep and `run-9rrlb4yc` for the control. The local fixture is `renderer-port/local/parity/fixtures/twilight-angles.init.gradle`.

The ordinary production route matched all 124 populated samples across the same four configurations (`run-b55wnl8u`). Both four-mode suites reported zero differing pixels across all samples and zero Vulkan validation errors.

## RenderPearl twilight pipeline

In 26.3, `SkyRenderer.renderSunriseAndSunset` draws an 18-vertex position-color
triangle fan on the active sky pass, after the upper disc and before the sun, moon
and stars. Twilight alpha scales the fan along Z, and a uniform supplies the
color tint.

At `221234f5`, RenderPearl binds the captured Radiant fan as a transient vertex
buffer and the captured projection-model-view matrix as a uniform. The packed
vertex colors and positions carry Radiant's tint and alpha-dependent fan shape.
The pipeline keeps Radiant's non-writing depth test and source-alpha RGB blend
with source alpha replacing destination alpha in the attachment.

Production `check.py` passed 118/118 populated frames in `run-4w_vulqi` with zero
differing pixels, zero maximum RGB channel error and zero Vulkan validation errors.
The fixture at `renderer-port/local/parity/fixtures/twilight-renderpearl.init.gradle`
swept both horizons at 14,000 and 22,000 ticks. It passed 112/112 populated frames in `run-cj7uicx2`
with zero differing pixels and zero Vulkan validation errors across display lists
and VBOs with render regions on and off. Before-and-after OpenGL readbacks
confirmed 54,136 to 111,969 gradient pixels carried through to the final
comparison in each of 99 samples, covering both times in all four configurations.
After removing the fixture overrides, production `check.py` passed 109/109
populated frames in `run-a_cnr485` with zero differing pixels, zero maximum
RGB channel error and zero Vulkan validation errors.

