# Open parity gaps

Sample 72 of the [wide gizmo fixture](history/world-rendering-sweep.md#line-rasterization-without-the-extension)
(`run-ya2jtmgu`) had 3,976 inventory tutorial toast background pixels
that were black in OpenGL and RGB (33, 33, 33) in Vulkan.
The slab baseline (`run-ej246t6z`) also had a one-pixel VBO outline difference before the slab
pose and seven one-level green differences on the far right during the display-list render-regions
miss phase. Neither recurred in the [corrected slab run](history/block-selection-outline.md#slab-warmup-coverage).
The [live player rerun](history/world-rendering-sweep.md#local-and-remote-players) matched 211/224 frames.
Each of the 13 differing frames had one enchanted-sword pixel off by one channel level. The plain-sword
control had a single frame with one-level blue differences on 41 player model pixels in front F5. The original
rear F5 sleeve patch had 32 pixels off by one green level. The nearest-filter glint control had one sword pixel
with a 14-level blue difference. A separate fixed front F5 replay with linear filtering reproduced blue 171
versus 172 at (375, 196). Its first glint layer measured a one-float-step difference in interpolated U
across a filter rounding threshold. Earlier intermittent world differences are listed in the world sweep.
The hotbar decoration fixture also had one VBO frame with one-level RGB differences above the hotbar.
The initial selected item name production check had a single VBO render-regions frame with one-level
green differences on 37 first-person hand pixels. Sky shader compilation uses Radiant's shaderc path.
The short-window overlay message camera sweep had three one-pixel differences outside the message.
The initial HUD title production check had one differing display-list world pixel while the title was inactive.
The tab icon pass's hotbar regression had a display-list render-regions frame with one-level green
differences on 717 first-person hand pixels.
The first production check with both windows hidden (`run-l50ufewf`) had one VBO frame with one-level
red differences on 156 pixels in the lower right. The four-mode rerun matched 107/107 frames (`run-6_u0kulg`).
The slot fixture with a mouse-following preview had one display-list render-regions frame with two differing
player preview pixels outside the slot content. The tab and destroy-slot tooltip fixture with a mouse-following
preview had one display-list render-regions frame with a four-level green difference on one player preview pixel.
The survival inventory background fixture had three single-pixel differences inside the player preview at the
same mouse pose, including one coordinate and RGB difference that recurred in two configurations.
The player inventory effects fixture had one missing VBO preview sleeve pixel with no active effects. It did not
recur in the VBO rerun.
The initial Delete World production check (`run-qwvvzuxc`) had one block gallery frame in VBO render regions
with one-level green differences on 277 pixels in the lower right. The four-configuration rerun matched
103/103 frames (`run-7p_v26_b`).
The worldless comparison covers `GuiDisconnected`, `GuiScreenWorking` with default and custom backgrounds,
`GuiConnecting` in both connecting and authorizing states, `GuiDownloadTerrain` with default and custom backgrounds,
the Delete Server confirmation, Direct Connect,
the Add Server and Edit Server forms, Multiplayer, the title screen and its OpenGL warning link confirmation,
Singleplayer world selection and its save list error screen, the two resource loading error dialogs,
the out-of-memory screen,
the Delete World confirmation, Rename World, Create New World,
Superflat customization, Superflat Presets, Customized world settings,
Customized world presets, Options, and the Video Settings,
Music & Sounds, Controls, Skin Customization, Chat Settings, Language, and Resource Packs screens reached from Options,
the Details, Quality, Animations, Performance, Other, and Shaders submenus reached from Video Settings, the Reset Video
Settings confirmation reached from Other, and the incompatible resource-pack confirmation reached from Resource Packs.
The [standalone loading progress screen](history/loading-progress-screen.md) also matches at the
[window back buffer](history/window-framebuffer-blit.md), including the stretch and clipping at odd dimensions.
The [startup splash](history/startup-splash.md) is compared at the window back buffer, including
the clipping from its rounded GUI viewport.
The [Vulkan title panorama](history/title-panorama.md) matched 101/101 title frames and 700/700 cubemap and
blur snapshots across all four configurations at `2315fda8` (`run-32o28z11`). An earlier animated display-list
run had one 433-pixel title discrepancy (`run-qdczcq7w`). It did not recur in the four-mode run or the
97-pose sweep. The sweep matched all 679 snapshots and differed at one splash-text pixel at (532, 137)
(`run-69wtbnja`, sample 66). The glyph transform fix at `ee575fac` matched the deterministic replay
and 1,008 title frames across all four configurations (`run-50ljf7ab`).
The Controls pass's post-fixture production rebuild (`run-dj39_l1r`)
missed one yellow splash-text pixel at (732, 83) on the opening title
frame in display-list mode. Earlier single-pixel splash differences are
recorded in the [worldless title screen history](history/worldless-title-screen.md).
The [worldless window sweep](history/worldless-window-composition.md) found
358 differing RGB pixels in the upper-right panorama at 743 × 481
(`run-7ka1gcwk`, display lists, sample 7). At 744 × 482 it found 239 pixels
in the same region and a separate 494-pixel title difference (`run-ywrbp2y8`,
VBO render regions, samples 7 and 72). OpenGL's back buffer matched its own
main framebuffer on both even-size samples. The [title alpha and crop fix](history/title-panorama.md#cubemap-alpha-and-the-final-crop)
matched all snapshots and window pixels when replaying the three phases isolated by the later animated capture
(`run-c_oz8ht8`, `run-ulwmq5v3`). The earlier 433-pixel sample and the worldless sweep differences have
no intermediate snapshots to identify their cause. The [live resize comparison](history/title-panorama.md#live-resize)
matched all 96 title and loading presentations at odd and even sizes, including all 32 first frames after resize.
The [animated window sweep](history/title-panorama.md#animated-window-comparison) matched 4,096 title frames
with only final window readbacks. The [cold-start sweep](history/title-panorama.md#cold-start-window-comparison)
matched 64 title frames with one window comparison per launch. The earlier differences still need a reproduction.
The [achievement notification](history/achievement-toast.md) matches after screen composition.
The final worldless screen fixture matched 120/120 captures across all four configurations, including Cape,
the OptiFine message, shader compatibility warnings, Shader Options and the shader-pack version confirmation.
[Shared screen fixture](history/worldless-shader-options.md#verification)

The [live world and pause lifecycle](history/live-window-composition.md) matches at the window back buffer
in all four configurations. Broader live gameplay and the intermittent title and world-rendering differences
still need verification.
