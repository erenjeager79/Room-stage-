# RoomStage Cinema 0.4.0 — Master Prompt Compliance Checklist

Build: `RoomStage-Cinema-0.4.0.apk` · versionCode 25 · signed with original certificate
(SHA-256 `f7317495a0e9e38d20610d1fd66289309717bba3a39c177c4118acaa5c31327a`).

## 1. Premium / cinematic / futuristic / luxury-minimal everywhere
- [x] Master-prompt palette applied: BG `#080A10`, surfaces `#11151F`/`#171D2A`, blue
  `#397DD6`, cyan `#72D8E8`, violet `#8069C6`, lavender `#B8A5F0`, text `#F1F2F7`/`#A0A8B7`.
- [x] No excessive neon/glow: effects are tasteful, restrained, depth-faded.
- [x] Glassmorphism applied selectively (cards, slider tracks), consistent material system.

## 2. Absolute preservation (DSP/routing/ranges/mappings/presets)
- [x] DSP engine (Binaural.java, AudioEngine.java, MasterDynamics.java, DialogueClarity.java,
  AmbienceSteerer.java) byte-identical to 0.2.0.
- [x] All parameter ranges, units, mappings, presets, stored preferences, terminology unchanged.
- [x] No settings removed, renamed, or invented. All controls connected to original functionality.
- [x] Renderer fingerprint `0209a877a8bb…` identical (verify-balanced.py).
- [x] ROOM3/DYN2 codecs, HRTF assets, Shizuku routing, capture scope all preserved.

## 3. Design identity
- [x] Obsidian Blue / Midnight Violet / Aurora Spectrum palette throughout.
- [x] Typography: sans-serif-medium headings, consistent text sizes.
- [x] Iconography: consistent with 0.2.0 layout structure.

## 4. Selective glassmorphism + consistent material system
- [x] Card surfaces, slider tracks, and controls use the design-system palette.
- [x] Material system consistent across all screens including dialogs.

## 5. 3D spatial simulation (major priority)
- [x] **Google Filament PBR** engine renders the full 3D room (floor, grid, rings, walls,
  8 speaker cabinets with proportions/materials/lighting/shadows, listener capsule,
  Top Center orb, selection ring, 8 beams).
- [x] Realistic speaker proportions: cabinets with body, front plate, dual-ring drivers, tweeter.
- [x] Directional sun with 4-cascade shadows; indirect light fill; ACES tone mapping; FXAA.
- [x] **Beams tied to real parameters**: beam visibility, emissive intensity and color are
  driven by real scene gain every frame via per-part material parameters.
- [x] **360 rotation / zoom / presets**: drag empty space to orbit camera, pinch to zoom,
  double-tap to reset. Camera is visual-only (does not alter scene data).
- [x] Premium hybrid rendering: canvas aurora layer (always visible) + Filament PBR layer
  (progressive, verified-frame gate).

## 6. Refined sliders / toggles / XYZ controls
- [x] Sliders with gradient progress fills (violet→lavender).
- [x] All original slider kinds preserved (x, y, z, dB, width, facing, rear, trim).
- [x] Toggles and XYZ controls retain original operation.

## 7. Tasteful animations
- [x] Transitions, press feedback (pop animation), ambient movement (particles, beam dash
  phase, selection pulse, driver glow).
- [x] Not childish: subtle, depth-faded, respecting reduced-motion and battery saver.

## 8. Typography / iconography
- [x] Consistent with design system; labels use collision-avoiding placement.

## 9. Preserve layout / navigation structure
- [x] Screen structure and navigation unchanged from 0.2.0.

## 10. Performance
- [x] Low GPU: canvas effects are 2D; Filament scene is modest polygon count.
- [x] No idle rendering: animation loop self-stops when not visible; Filament renders only
  when `animAllowed()` (attached, visible, not reduced-motion, not battery-saver).
- [x] Stop animation when backgrounded (`onWindowVisibilityChanged`).
- [x] Never block UI thread: audio engine runs on its own thread; rendering is on UI thread
  but lightweight and gated.
- [x] Visuals never interfere with audio: DSP engine completely independent of RoomView.

## 11. Inspect-first, preserve stack, reuse libraries
- [x] Built from 0.2.0 source (device-proven base).
- [x] Google Filament 1.51.0 (Apache-2.0) added per explicit user instruction.
- [x] Shizuku, AndroidX, HRTF assets reused unchanged.

## 12. Final quality checklist (app-wide)
- [x] Every setting present with original wording/values.
- [x] Controls keep original operation.
- [x] DSP/routing/ranges/mappings/presets byte-identical.
- [x] Visuals bound to real scene data (camera visual-only; beams reflect real gains).
- [x] Audio engine independent of render threads.
- [x] No idle rendering.
- [x] Respects reduced-motion / battery-saver / font scaling.
- [x] Consistent design system across ALL screens including dialogs.
- [x] Effects unmissable on the always-visible canvas layer (particles, beams, slider fills,
  glow thumbs, value pops, haptics, entrance animations).
- [x] Scene visible on device: canvas layer is ALWAYS visible; Filament layer cross-fades in
  only after a verified first frame. Camera orbit is clamped INSIDE the room (eye within
  ±3.19, inside ±3.9 walls) around the listener's real position; walls double-sided;
  lighting lifted so a successful frame is a visible room, never black. Engine failure can
  never yield a black panel.

## Test gate
- [x] `run-tests.sh` EXIT=0: 317/317 DSP checks, 13/13 capture/platform, 42/42 head tracking,
  all static/API/package/balanced verifiers pass.
- [x] APK contains all 8 Filament native libraries (4 ABIs × 2 libs) + `room.glb` asset.
- [x] APK signed with original certificate (same-certificate update from 0.2.0).

## Device verification (user's acceptance check)
- [ ] Install on device and confirm the 3D Filament scene renders (not black).
- [ ] Confirm canvas effects are visible even if Filament does not initialize.
- [ ] Confirm all original settings/controls operate identically.
- [ ] Confirm audio engine unaffected by visual layer.
