# Spectator menu hotbar

Minecraft 26.3 calls `SpectatorGui.extractHotbar` from
`Hud.extractHotbarAndDecorations`, after the crosshair. It extracts the
background and selection as `GUI_TEXTURED` sprites, then translates the GUI
pose for each slot icon and extracts its key label at the HUD position.
Radiant extracts the corresponding draws from `GuiSpectator.renderTooltip`
into the existing hotbar stratum. The title of the selected action is a
separate HUD draw in both versions.

Radiant retains the 182 × 22 background, 24 × 22 selection, and fractional
vertical fade position from 1.8.9. The slot pose translates spectator atlas
icons, player and team heads, and colored team fills. Key labels keep the
legacy shadow and alpha threshold. The hotbar reads the current alpha test and
blend state, including the blend disable after the legacy team color fill.

The OpenGL slot loop enables standard GUI item lighting. The disabled icons,
team fills, and key shadows exposed the resulting tint difference in the
first fixture run. Vulkan applies the current normal and the two GUI light
directions to the RGB tint before submitting each affected element. The
sprite texture and alpha remain inputs to the existing GUI pipelines.

## Same-frame comparisons

The focused fixture at `a9b16334` (`run-4josl1gc`) matched all 143 populated
frames, including 105 in which the spectator hotbar changed OpenGL reference
pixels. All four configurations had zero differing RGB pixels and zero Vulkan
validation errors.

| Configuration | Exact populated frames | Hotbar changed reference pixels |
| --- | ---: | ---: |
| Display lists | 39/39 | 29 |
| Display lists with render regions | 34/34 | 25 |
| VBOs | 35/35 | 25 |
| VBOs with render regions | 35/35 | 26 |

The fixture exercised the unselected root, the close-slot highlight, the player
and team pages, and the fade at automatic GUI scale and scale 1. It also
checked the near-expiry phase after the alpha test removed the last visible
pixels and the expired phase after the menu closed. It used default assets at
854 × 480 with shader packs, antialiasing, and anisotropic filtering off.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/spectator-hotbar.init.gradle --warmup 1 --seconds 1
python renderer-port/local/parity/fixtures/verify-spectator-hotbar.py renderer-port/local/parity/runs/run-4josl1gc
```

The shared GUI sprite helpers also passed the player-list regression in
display-list mode (`run-zg21bizm`). All 37 populated frames matched, including
26 with the player list visible.

The first production check at `a9b16334` (`run-aj2sj70x`) matched 99/100
populated frames. Its lone difference was the previously recorded block
gallery pixel at (479, 254). The focused fixture had zero differences there.

After both fixtures, production `check.py` rebuilt without overrides at
`a9b16334` (`run-zur3wpwj`). All 100 populated frames matched across the four
configurations, with zero differing RGB pixels and zero Vulkan validation errors.
