# Sleeping chat Leave Bed button

Minecraft 26.3's `InBedChatScreen` registers Leave Bed as a renderable widget after initializing chat.
Radiant extracts its existing 200×20 widget after the chat input in the screen content stratum.
The widget uses the legacy position, sprites, label and hover color.

Production `check.py` at `14285fc0` matched 106/106 populated frames in the four configurations
with zero differing RGB pixels and zero Vulkan validation errors (`run-cev9vu33`).

The fixed-yaw 743×481 fixture opened sleeping chat on a synthetic player. It matched 198/198 populated frames,
including five with the button visible per configuration, with zero differing RGB pixels and zero Vulkan validation
errors (`run-9pjfar6k`). It checked the normal and hover sprites, the label glyphs and the pixels changed by the
button in the main OpenGL framebuffer. Clicking the button produced `STOP_SLEEPING` at the client packet queue,
where the fixture intercepted it so the synthetic player did not need a server-side bed.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/sleeping-chat-packet.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-sleeping-chat.py renderer-port/local/parity/runs/<fixture-run>
```
