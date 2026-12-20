# Cinema 0.12 continuous overall-output preview — verification

## Artifact

- `RoomStage-Cinema-0.12-ContinuousOutput-preview.apk`, **631,678 bytes**.
- SHA-256: `b7aeff30af66db41dfb2d4aead2d557530a22addb944dc777814868415c9d158`.
- `in.roomstage.cinema`, versionCode **12**, versionName `0.12-continuous-output-preview`; min API 26, target/compile API 35. Existing API34/API36 shell-capture profiles retained; helper version12.
- APK v2/v3 signature verification and zipalign pass. Same preview certificate as delivered 0.11: SHA-256 `f7317495a0e9e38d20610d1fd66289309717bba3a39c177c4118acaa5c31327a`.
- APK ZIP CRC, dependencies, identical assets vs 0.11 and no packaged signing keys pass. This is a development/preview signature, not a Play-store release.

## Current functional suite: 883 assertions PASS

| Suite | Count |
|---|---:|
| General DSP/routing/conversion/presets | 33 |
| Capture scope specification | 27 |
| Platform profile specification | 11 |
| Four-corner DSP/scene | 18 |
| Full-scene | 65 |
| Cinema matrix/DSP/scenes | 149 |
| Current dynamics/format/integration | 111 |
| Corrective sequence/pause/recovery/actual path | 97 |
| Output-target/meter/caps/strength/stability | 165 |
| **New continuous changing-output checks** | **92** |
| **New steady-tone output/distortion checks** | **30** |
| Existing dialogue | 85 |

Existing general tests include pre-existing conversion/resampler behavior; no new resampler was added. Earlier 0.10 dynamics-policy changes remain archived. In 0.12, 8 assertions in the 97-check sequence suite intentionally switch from requiring slow quiet recovery to requiring prompt correction; one assertion in the 165-check suite changes the obsolete ±3 dB residual-trim bound to the actual full gain-correction bounds. All original 0.11 tests/source are archived. Do not interpret the counts as every historical assertion being unchanged.

## Dynamic evidence: same harness, real output samples

These are procedural synthetic signals, not recorded movie dialogue or on-device captures. The same `ContinuousOutputTest` is run against current and archived 0.11 MasterDynamics with unchanged spatial code. Archived BASELINE FAIL lines in the log are intentional negative-control comparisons; the current suite fails normally on any failed current assertion.

### Frequent changing levels: eight rate/channel combinations

Mono/stereo at 8, 44.1, 48 and 96 kHz; recurring sine amplitudes .7/.14/.4/.18/.6/.25/.8/.16, changing every 400 or 600 ms. Each output window is measured independently from final samples, not predicted gain.

| Absolute target-error statistic | Archived 0.11 | Current 0.12 |
|---|---:|---:|
| Common 200 ms visible-meter p95, **all transitions included** | 9.626–9.709 dB | **0.773–0.816 dB** |
| Common meter worst, all transitions included | 10.690–10.764 dB | **0.947–1.370 dB** |
| Independent 50 ms audio-window p95, **all transitions included** | 13.967–14.126 dB | **3.649–4.301 dB** |
| Independent 50 ms audio-window p95, first100 ms of each change excluded | 13.868–14.027 dB | **0.116–0.139 dB** |
| Changing multi-tone output p95, first150 ms excluded | 12.631–12.687 dB | **0.050–0.056 dB** |

Ranges span the 8 rate/channel cases, not confidence intervals. Not an assertion that arbitrary movie audio will stay within these bounds. The all-transition short-window error remains materially larger than the 200 ms meter's error: brief dips/overshoots are real, not hidden in the acceptance writeup.

### Screenshot-style stale-attenuation check

After 2 s of loud .8 sine, drop to a reachable .14 sine for 600 ms. For the 8 kHz mono example, successive 50 ms actual-output windows in 0.11 remain **−33.46…−32.32 dBFS**. Current 0.12 reads **−29.58, −19.37, −17.23, −18.08, −18.02, −17.99… dBFS**. This demonstrates removal of persistent attenuation, but also the real initial dip/brief overshoot. Every measured 50 ms window after 200 ms must be within 2 dB across all 8 cases; the actual applied gain must amplify the reachable quiet signal.

### Actual spatial path

Binaural.Processor modes9/10, dialogue OFF/ON, input amplitudes .8/.35/.65/.4 changing every320 ms. Independently measured 64 ms output windows starting128 ms after each change:

- Archived 0.11 p95 absolute target error **7.054–7.057 dB**.
- Current 0.12 p95 **0.044–0.045 dB**.

These are deliberately target-reachable sine passages to isolate control behavior; not source separation, dialogue clarity or real-film acceptance. The original 165-check measured-output suite also passes, including independent final-output EMA matching, headroom, cap/limiter anti-windup, silence, partial-strength/OFF/reset and stable-material tests.

### Transient / distortion limitations

Retained quiet10s→loud probe with protection ON: first0–20 ms RMS remains **+8.80 dB above the target**, 20–50 ms −0.83 dB, 50–100 ms −1.73 dB, 100–200 ms −0.74 dB, 200–500 ms +0.03 dB. No lookahead and no instantaneous −18 dBFS ceiling. The numerical/sample peak ceiling remains independently enforced.

Steady 20/40/80/200/997 Hz tones at 8/48/96 kHz: RMS within0.5 dB, measured harmonic2–7 distortion below1%, worst **0.7984%**. This checks a limited set of host tones, not broad perceptual transparency; faster leveling may audibly compress impact, modulate noise or alter envelopes.

## Preservation / audits

- Renderer fingerprint unchanged: `0209a877a8bb15507842953478677eef58f6a8116f3b65a8e79c509db323c5e7` (132 banks / 11 modes).
- Frozen renderer, DialogueClarity, Scene, RoomView, capture scope/protocol/platform, manifest and HRTF hashes pass. All packaged assets byte-identical to 0.11.
- Preamp/knee/limiter code regions match 0.11 exactly. AudioEngine entire source is unchanged. ShellStream entire source matches 0.11 after only the two deliberate output-meter alias replacements.
- Static current-control checks confirm actual post-clamp sample feedback, full gain-range authority, no settling/recovery hold, bounded integrator, downward-only input guard, peak/silence gates, one shared visible-meter source, UI/helper wiring/version and no normal-process allocation.
- Host production loop allocation smoke tests: 10,000 blocks, general and clarity-ON paths, **0 bytes net** after subtracting separately measured48-byte probe overhead. Not a device CPU/scheduling/heap/battery guarantee.
- Android16 source audit: 9 pinned files / 35 signatures/constants/attribution checks. Static package/routing safety checks pass. Binder/hidden API access and audio capture were not executed.

## Not verified / first on-device test

No Android device/emulator/ADB or physical listening test was available. Installation/in-place preference retention, UI interaction, Shizuku access, exclusive system-wide capture of Kodi/mpv/VLC, DAC/headphone response, stop/reconnect levels, underruns, lip-sync, battery/thermal cost and OEM behavior remain **unverified** on Xiaomi Pad6 Android14 and iQOO Z9 Android16.

Install over the existing Cinema without uninstalling, at LOW system volume with playback paused and effect stopped. Re-enable capture; run Silence test. Compare the same passage at protectionON/leveler100%/clarityOFF. Both output readouts now refer to the same200 ms actual DSP measurement, rounded differently. The meter is pre-Silence-test mute, pre-hardware-volume and pre-DAC, not SPL. True silence and gain/peak limits override the target. −18 dBFS RMS is neither LUFS nor hearing protection. Listening acceptance is pending.

## Reproduce / export

`ANDROID_SDK_ROOT=/path/to/sdk bash run-tests.sh` requires JDK, Python3, OpenSSL, Android platform35 and build-tools35.0.0. Fresh current results and baseline comparison are in `reports/`; earlier milestones remain under baseline folders. `SOURCE-MANIFEST.json` hashes exported files, delivery `SHA256SUMS` hashes outer artifacts. Export excludes private signing material; a fresh build generates a different certificate and cannot update this signed APK without original keys supplied privately.
