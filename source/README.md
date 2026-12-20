> **Note (0.5.3):** this README documents the 0.4.0 Filament round; the project has since moved through
> 0.5.0–0.5.3 (v0.5.3: seamless sticky 3D scene, display-only channel-label chirality fix, system-wide
> panel relocated to ⋮, allocation-free Canvas + adaptive quality, tagged-photo logo). See
> `docs/REPORT.md` §0c in the bundle for the current state; build is vc29 / 0.5.3 (`RoomStage-Cinema-0.5.3.apk`).

# RoomStage Cinema 0.4.0 — Google Filament 3D Spatial Scene

**New in 0.4.0:** the spatial scene now renders with **Google Filament** (Google LLC,
Apache-2.0) — a physically based 3D engine — loaded from a procedurally generated
`room.glb` asset. The full 3D room (floor, grid, holographic rings, walls, 8 speaker
cabinets with drivers, listener capsule, heading indicator, Top Center orb, selection
ring, and 8 gain-bound beams) is a PBR scene with directional shadows, indirect
lighting, ACES tone mapping and FXAA. Beams, driver glow and the selection ring animate
from **real scene data** (gain, selection, facing) every frame.

**Two-layer rendering strategy** (hard requirement after three black-panel rejections in
0.3.1–0.3.3):
- **Layer 0 — Canvas (ALWAYS visible):** a premium aurora renderer — aurora floor, glow
  speaker glyphs, listener capsule, heading cone, gain-bound flowing beams with
  animated dash phase, drifting particle motes, selection pulse, collision-avoiding
  labels. Canvas drawing is proven on-device. **All master-prompt effects live here.**
- **Layer 1 — Google Filament PBR (progressive):** the full 3D room, hidden until a
  probe frame has been rendered **and** swapped successfully; only then does it
  cross-fade in over the canvas. Any Filament failure leaves the canvas untouched —
  the scene can **never** be black.

All prior 0.2.0 features are retained: ambience steering, yaw-only head tracking,
balanced leveling, independent final volume, optional Top Center, ROOM3/DYN2 codecs,
Shizuku system-wide media routing, HRTF assets, and all DSP/parameter ranges.

## Install and first listen

1. Pause playback, **lower system volume**, and stop the existing effect. Stop/reconnect can restore louder unprocessed audio.
2. Install `RoomStage-Cinema-0.4.0.apk`. **Same package** (`in.roomstage.cinema`); versionCode 25; pref keys `ambience` and `headtrack` (both absent → OFF), everything else migrates. **Signing:** an in-place update requires the **original preview certificate** (SHA-256 `f7317495…c31327a`). Rebuilds without the original keys fall back to a local development certificate that cannot update an existing install. Source-level migration preserves old scene/control data; actual installation and preference retention still need device confirmation.
3. Re-enable the Shizuku system-wide media effect. Use the same player/movie/headphones and run **Silence test**. Stop if original playback remains audible during that test.
4. For the first comparison: **protection ON, leveler100%, final volume0 dB, clarity OFF, Top Center OFF, Ambience steering OFF**, at low fixed system volume. Only then A/B the **Ambience steering** toggle (movie modes) at low volume — it defaults OFF and shows a first-listen notice.
5. The 3D scene opens in the spatial card. **Drag** to position a speaker, **two fingers** to change height, **drag empty space** to orbit the camera, **pinch** to zoom, **double-tap** to reset the camera. The camera is **visual only**; sliders edit actual positions. If the device cannot run Filament, the canvas scene remains visible (never black).
6. If too quiet, open **menu → Final volume & safety** (also available from Dynamics). Increase gradually, preferably 0.5–1 dB at a time. Range **−18…+6 dB**, default **0 dB = unity**. Keep protection ON.
7. To use height: in either movie mode enable **Virtual Top Center**, then select **Top Center · ON** to edit position, height, level, mute or solo. It starts OFF per layout. It is stereo-derived virtual height, **not Atmos**.

## What the meters mean

- **Reference −18 / leveled**: a 2 s average of actual samples after leveler/auto-preamp, BEFORE independent final volume and the final knee/peak limiter.
- **FINAL DSP out**: the existing 200 ms actual post-volume/post-protection RMS.
- **Volume**: smoothed independent user output adjustment. The leveler does not undo the knob.
- **BOOST LIMIT / CUT LIMIT**: leveler cannot attain reference within its −15…+6 dB gain bounds. **PEAK LIMITED**: final sample protection active.

Both meters are before the temporary routing Silence-test mute, Android system volume and DAC—not earphone SPL or LUFS.

## Leveler and feature preservation

Opura-informed 2 s amplitude-envelope averaging, smooth gain motion and slow actual-reference RMS calibration. The adaptation is not bit-identical Opura. Top Center shares the existing high-band mid budget. **No new sub or bass boost.** Existing modes, dialogue DSP, original source controls, mute/solo, settings/presets, routing safeguards and HRTF assets are retained.

## Head tracking (0.15)

Yaw-only world lock: the soundstage stays fixed in the room while you turn your head. `TYPE_GAME_ROTATION_VECTOR`, circular smoothing, Recenter, throttled `HEAD=10` IPC. Default OFF; first-enable notice in the app.

## Ambience steering (0.14)

One toggle in the movie card, `AMB1,0|1` codec, default OFF. When ON in a movie mode, a detector estimates diffuse content and applies one slow scalar gain (−2.0…+3.0 dB) to the existing surround contribution only. Stereo-derived: **not** discrete 5.1/7.1/Atmos.

## Google Filament — 3D scene (new in 0.4.0)

The 3D spatial scene uses **Google Filament 1.51.0** (Apache-2.0, Google LLC), loaded
from a build-time-generated `room.glb` (procedural glTF-2.0, no external model files).
The scene is a PBR render: metallic-roughness materials, directional sun with 4-cascade
shadows, a violet directional fill light, a strong indirect-light ambient, skybox, ACES
tone mapping, FXAA anti-aliasing. Beam emissive/visibility, driver glow and the
selection ring pulse are driven by **real scene gain and selection** via per-part
material parameters updated each frame.

**Rendering reliability (0.4.0 fix round):** the camera orbit radius is clamped to stay
**inside the 8×8 room** (`R = clamp(2.8/zoom, 1.6, 3.4)`, verified across the full
−180°–180° camera range and 0.55–1.8 zoom range: eye always within ±3.19, inside the
±3.9 walls). The orbit centres on the **listener's real position**, not a hard-coded
point. Walls are **double-sided** so inward-facing geometry can never be backface-culled
to black. Lighting is lifted (directional fill + strong indirect) so the room interior is
clearly visible and never a near-black frame. A per-frame viewport sync keeps the
Filament viewport matched to the TextureView size even if `onResized` is missed.

**Provenance:** AARs from Maven Central (`com.google.android.filament:filament-android`
and `gltfio-android`, version 1.51.0); native JNI libraries for arm64-v8a, armeabi-v7a,
x86, x86_64 vendored under `third_party/filament/jni/` with SHA-256 hashes in
`third_party/filament/PROVENANCE.md`. The ubershader materials are compiled into the
native library — no `.mat`/`matc` assets are needed.

**Failure safety:** the Filament layer is gated on a verified first frame — the
TextureView only cross-fades to full opacity after a frame has been rendered *and*
swapped. Because the camera is now guaranteed inside the room with lifted lighting, a
successful frame is a genuinely visible room, never black. If the engine cannot
initialize at all (unsupported GPU, missing native lib, etc.), the TextureView stays
transparent and the canvas scene remains fully visible — the scene can **never** be a
black panel. Diagnostics: the spatial card's `rendererMode()` reports `"Filament PBR"`
or `"Canvas"`.

## Evidence and limits

**697 named host functional checks/cases pass**, plus static/API/package/signature/alignment/zero-net-allocation smoke audits. On the same synthetic voice-plus-bass cases, actual voice-level modulation falls from **11.84–12.21 dB in 0.12 to 0.21–0.31 dB**.

No physical device/emulator/ADB tests were available to the builder. Installation/UI/capture, actual device compatibility, listening quality, battery, thermal cost and lip-sync remain unverified. **The 3D scene rendering on a real device is the user's acceptance check** — if Filament does not render on the device, the canvas fallback is always visible and the app remains fully functional.

## Build / source

`ANDROID_SDK_ROOT=/path/to/sdk bash run-tests.sh` needs **JDK 17** (Filament 1.51.0 is Java 17 bytecode), Python 3, OpenSSL, Android platform 35 / build-tools 35.0.0. The source ZIP excludes private keys. A fresh build generates a different certificate unless original keys are supplied privately and cannot update this APK in place.

First-party code Apache-2.0. Google Filament (Apache-2.0, Google LLC); Shizuku (MIT); AndroidX (Apache-2.0); SADIE II HRTFs (Apache-2.0, University of York). Preview software, no warranty.
