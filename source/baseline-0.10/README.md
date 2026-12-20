# RoomStage Cinema 0.10 — corrective leveler preview

This update addresses the user's report of inconsistent volume already present before the dialogue release. It changes the **master leveler response and pause handling**, not the spatial/dialogue processing or the existing auto-preamp/peak-protection algorithm. It is not a verified Opura source port.

## Install

1. Pause the movie, lower system volume and stop the current effect. Route release/reconnect may restore louder dry audio.
2. Install `RoomStage-Cinema-0.10-LevelerFix-preview.apk` over Cinema 0.8/0.9 from this conversation. Same `in.roomstage.cinema` package and signing certificate; versionCode 10. **Do not uninstall first.** Installation acceptance is not device-tested here.
3. Existing scene, presets, leveler toggle/strength, protection and dialogue settings are retained; no forced setting migration/reset.
4. For the first test, use **protection ON**, **leveler ON / 100%**, **Dialogue clarity OFF**, low system volume. These are comparison instructions, not automatic changes to your preferences.
5. Enable the effect via Shizuku wireless-debugging/ADB shell mode; run the existing Silence test. Use the same player, movie passage and DAC as before. Stop if original audio continues during Silence test.
6. Compare a quiet passage followed by a loud one, and speech after a pause. Keep system volume fixed. If too compressed, reduce strength to 50–70% after testing full strength. If still worse, disable only the leveler, keep protection ON, and send diagnostics.

**The Input meter is before processing and will still fluctuate.** It is not a leveled-output meter. Judge the sound, output meter and applied leveler gain together. A moving input meter is not itself a leveler failure.

## What changed

The old control path used a 2-second RMS average followed by roughly 0.6-second symmetric gain smoothing. It could carry quiet-passage boost into loud passages for too long. Long silence held that old estimate/boost indefinitely.

0.10 uses:

- 10 ms symmetric power smoothing to reduce 32-frame waveform-phase ripple.
- Asymmetric control power: 8 ms rise, 350 ms fall.
- Gain reduction in dB with a 12 ms time constant when sound becomes too loud.
- Slower 1.5 s gain recovery, with a 200 ms hold after active reduction and a 0.35 dB deadband to reduce constant gain riding.
- Brief pauses hold. After 600 ms below the silence floor, the stale detector is invalidated and positive boost returns toward unity (150 ms time constant). Previously attenuated gain is NOT raised during silence. New audible material seeds a fresh estimate.
- The 2-second RMS remains telemetry only; it no longer delays gain reduction.
- Existing leveler OFF glide still reaches exact unity in 0.6 s. Strength, −18 dBFS nominal RMS target, 0.178…2.0 gain range and 0.0005 silence floor are retained.

These time constants are not a guarantee that output reaches the target after exactly that many milliseconds; multiple detector/control stages and the input waveform matter. Asymmetric detection/deadband means steady output need not equal exactly −18 dBFS. This is RMS leveling, not LUFS normalization or isolated dialogue compression.

## What did not change

Renderer and dialogue EQ source files, scene/source geometry, HRTFs/provenance, resampler/local-engine code, capture helper audio path, scope, permissions and platform profiles are byte-for-byte unchanged from 0.9. The helper service version increments to load the corrected DSP binary.

Inside `MasterDynamics`, the existing final knee/limiter, filter-based preamp, peak ceiling/release and full-scale safety guard code sections are unchanged. The master module as a whole is intentionally changed for this corrective release; it is no longer the frozen original Ship 1 module. That old version is preserved under `baseline-0.9/` for reference and comparative tests.

- ON sample ceiling 0.944 (~−0.5 dBFS), limiter release 80 ms, tanh knee 0.95 retained.
- +6 dB maximum boost retained: arbitrarily quiet material may remain quiet.
- Dialogue clarity remains optional, with your saved setting. Existing phase/interference limitations remain.
- 5.1/7.1-style modes remain stereo-derived, not discrete movie surround/Atmos.
- Android 14/API34 and Android 16/API36 background gates retained; Shizuku shell UID 2000 required. Normal Android mixed stereo PCM; passthrough/direct/exclusive USB/offload/protected paths may be unsupported. No universal OEM/player support is promised.
- Spatial bypass does not disable master dynamics. No new audio buffers, lookahead, native code, dependencies, resampler or capture permissions.

## Test evidence and limitations

A same-harness synthetic test primed each old/new module with 10 seconds of quiet 1 kHz tone, then abruptly raised amplitude from 0.03 to 0.8 (about +28.5 dB). Protection ON, leveler 100%, fixed chain estimate:

| Window after level jump | Old output relative to nominal RMS target | Corrected output |
|---|---:|---:|
| 20–50 ms | about +16.1 dB | about +3.2 dB |
| 50–100 ms | about +16.0 dB | about +0.2 dB |
| 200–500 ms | about +15.3 dB | about +0.3 dB |

This is evidence of faster correction in the specified test, not a promise about every movie or the user's device. **The first 0–20 ms still overshoots the RMS target substantially**: no lookahead was added. Peak limiting is not loudness leveling, true-peak protection or hearing protection. A limiter/compressor can audibly change transients; source clipping cannot be repaired.

A 2-second pause after boosted quiet material now brings gain close to unity and clears the stale estimate; the old module held approximately 2× boost. New tests cover short pauses, long silence, re-entry, loud→quiet recovery, repeated speech/pause/loud cycles and actual 5.1/7.1 master-enabled paths.

**596 functional host checks pass**, including 97 new corrective sequence checks. Some old controller-specific expectations were intentionally revised for the approved new policy; original tests are retained historically. Allocation/static/pinned API/signature/alignment checks also pass. Real-device capture/listening/toggle stability, total latency/lip sync, battery and thermal behavior remain untested by the builder. Stronger loudness control can flatten movie impact, change noise audibility or still pump on some content.

See `VERIFICATION.md`, `LEVELER-FIX-DESIGN.md` and `reports/`. Earlier release documents/reports live under baseline folders and do not describe current controller behavior.

## Rebuild

Source ZIP includes actual measured HRTF assets, pinned runtime dependencies, original/current tests, reports and licenses; no private signing material. JDK, Python 3, OpenSSL, Android platform 35 and build-tools 35.0.0 required:

```sh
export ANDROID_SDK_ROOT=/path/to/android-sdk
bash run-tests.sh
```

Executed pipeline: aapt2/javac/D8/zipalign/apksigner, not Gradle assembly. A self-rebuilt APK with a new key cannot update this signed APK in place.
