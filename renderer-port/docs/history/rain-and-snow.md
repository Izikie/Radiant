# Rain and snow

## RenderPearl submission

At `537bcc59`, precipitation uses the 26.3 weather renderer's shared particle vertex layout, one indexed quad stream,
a depth-tested translucent pipeline with depth writes disabled, and separate precipitation and lightmap bindings.
Rain and snow each use the captured 1.8.9 texture and sampler state. The vertex stream carries Radiant's animation
offsets, tint, and packed light, and the shader applies the captured transform, alpha cutoff and fog.

Radiant submits each contiguous rain or snow batch in column order. Grouping all columns by texture would change
blending where the columns overlap. The weather draw stays ahead of translucent terrain in the main pass so weather
behind glass receives the glass tint. The 26.3 classic path draws weather after translucent terrain and clouds.
Reversing the Radiant order in the earlier control changed 322,672 pixels.

The production `check.py` passed 117/117, 122/122 and 106/106 populated frames
(`run-gy7npl_9`, `run-yfi9pcee`, `run-6bme4d61`). The mixed-weather fixture passed 180/180 populated frames
(`run-6illo4pq`), including 119 wet frames. These runs covered display lists and VBOs with render regions off and on,
with zero differing RGB pixels and zero Vulkan validation errors.

Every wet sample submitted 231 rain columns and 210 snow columns. The fixture recorded changing UVs for both textures,
27 packed lightmap coordinates per wet sample, and changing lightmap data across daytime drizzle, heavy precipitation
at night and a thunderstorm. It put stained glass and solid stone between the camera and the weather. The precipitation
height was 193 in the open and 198 under the roof.

```sh
python renderer-port/tools/terrain_parity.py run --seconds 12 --warmup 2 --init-script renderer-port/local/parity/fixtures/weather-renderpearl.init.gradle
```

In the VBO render-regions omission control (`run-piyrfwyc`), skipping rain changed 148,783 pixels during drizzle and
skipping snow changed 108,669 pixels during the two heavier stages. Disabling the weather depth test (`run-cuaeg0dy`)
changed 46,272 pixels across 20 wet frames. The first difference showed precipitation drawing over the solid roof
and wall. All dry samples matched in both controls.

## Native Vulkan measurements

At `975895a7` the Vulkan window draws Radiant's ordered, lightmapped precipitation batches between opaque and translucent terrain. OpenGL still presents the full game. On the RX 7900 XT at 854 × 480, all 201 mixed-weather samples and all 170 ordinary-route samples matched across display lists and VBOs with render regions off and on. The mixed fixture includes dry frames, daytime drizzle, nighttime heavy precipitation, adjacent Ice Plains and Plains, a roof and stained glass. The client confirmed precipitation heights of 193 in the open and 198 under cover. A VBO render-regions run reloaded filtered rain and snow textures during precipitation and matched all 47 samples. All nine positive runs reported zero Vulkan validation errors.

Omitting rain changed 420,076 pixels. Omitting snow changed 151,803. Both controls stayed exact during dry samples. Drawing precipitation after translucent terrain changed 322,672 pixels. Local run IDs are `run-icvtwei4` (four-mode mixed weather), `run-oc3puc5v` (production), `run-gkccpvhr` (reload), `run-h3f2swqf` (rain omitted), `run-rjmhdb35` (snow omitted) and `run-jiv5ck2n` (reversed order). The original fixture used the local `weather.init.gradle` override.
