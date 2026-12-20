# Verification — RoomStage Cinema 0.10 corrective leveler preview

Session date: 2026-11-27. Intended targets: Xiaomi Pad 6 / Android 14 and iQOO Z9 / Android 16, USB-C DAC / KZ EDC Pro. No builder-side Android device, emulator, adb connection or listening test was used.

## Artifact / update identity

- APK: `RoomStage-Cinema-0.10-LevelerFix-preview.apk`
- Size: **631,678 bytes**
- SHA-256: `d24695c7b8e5e3a635943addad3b8aea7dc8a3d2af0affeb46b6d31a789a800d`
- Package/namespace: `in.roomstage.cinema`; label RoomStage Cinema.
- versionCode **10**, versionName `0.10-leveler-fix-preview`.
- minSdk 26, compile/target SDK 35. Background gates: API 34 / 36 only.
- Java/DEX, no native library/ABI restriction, dependency or permission added.
- Signing certificate SHA-256: `f7317495a0e9e38d20610d1fd66289309717bba3a39c177c4118acaa5c31327a`.
- Certificate extracted from this APK and released 0.9 APK: identical; also matches the earlier Cinema signing identity. Intended in-place update over supplied Cinema 0.8/0.9. Actual install/update/settings-preservation acceptance is NOT executed on-device.
- Final apksigner v2/v3, zipalign, aapt2 badging/binary manifest, APK CRC/DEX/assets/HRTF and private-key exclusion checks PASS.

Pause source, lower system volume and stop the effect before updating. Do not uninstall first. Releasing the route may restore louder dry playback.

## Scope / evidence for correction

The user reported audible volume inconsistency was present even before dialogue release 0.9. Screenshot meters alone do not establish its cause; input RMS is pre-DSP and should fluctuate with content. Source inspection and identical-harness synthetic tests exposed slow loud-onset control and stale detector/positive-boost retention across silence in the original leveler.

Only the leveler control/pause response is corrected. No claim is made that this conclusively diagnoses every device/player fluctuation or reproduces Opura, whose actual implementation was not supplied.

New controller:

- 10 ms symmetric power smoothing; 8 ms rising / 350 ms falling control detector.
- 12 ms gain reduction in dB; 1.5 s gain recovery, 200 ms hold and 0.35 dB deadband.
- Short pauses hold. After 600 ms below floor, clear stale detector; positive boost decays toward unity with 150 ms time constant. Attenuated gain is not raised during silence. Audible restart seeds fresh detection.
- Old 2 s RMS retained only for telemetry, no longer used as control bottleneck.
- −18 dBFS nominal RMS target, gain [0.178,2.0], strength and floor 0.0005 retained. Existing finite 0.6 s OFF glide retained.
- Auto-preamp, soft knee and final linked sample-limiter code sections unchanged: ceiling 0.944, release 80 ms, knee 0.95 before final limiter. No lookahead or extra audio buffering.

## Unchanged / intentionally changed

SHA-256 equality checks confirm these entire 0.9 source/assets remain unchanged: Binaural, DialogueClarity, AudioEngine, ShellStream, StreamProtocol, Scene, RoomView, CaptureScope, PlatformSupport, manifest, measured HRTF binary and provenance. Expected hashes are recorded in `baseline-0.9/UNCHANGED-SOURCES.json`. StreamService changes only the helper UserService version to 10. UI changes are version/control help/update notice, not new features or reset preferences.

`MasterDynamics.java` is intentionally changed; it is NOT claimed frozen to original Ship 1. New SHA-256:
`4b8add6b983fd81333e139eeacfd3ff5b892d34e4883ea67ec9475319c573c91`.

The old module is archived under `baseline-0.9/MasterDynamics.java` for reproducible comparison. Static tests compare exact protection/preamp code sections against it. Archived old tests with now-invalid silence/controller expectations are preserved separately rather than claimed unchanged passes.

Base spatial-bank corpus remains:
`0209a877a8bb15507842953478677eef58f6a8116f3b65a8e79c509db323c5e7` (132 prepared banks across all 11 modes).

The complete master-output fingerprint changes as intended with the controller; current 500-block corpus:
`1eb938406f24248ee21c56ccbc88b4a6155910f476690428d47cefd0ed88a1a1`.
This is not presented as equality with Ship 1/2 output.

## Comparative transition test

`LevelerSequenceProbe` is compiled/executed twice, once against archived 0.9 production MasterDynamics and once against corrected production MasterDynamics. The same tone/settings/phase/chain estimate is used. Prime 10 s with amplitude 0.03, then abruptly switch to 0.8 at 1 kHz (about +28.5 dB). Protection ON / leveler 100% / fixed chain estimate 0.5:

| Time window after jump | Old RMS | New RMS | Old/new relative to nominal target |
|---|---:|---:|---|
| 0–20 ms | 0.802782 | 0.584418 | +16.09 / +13.33 dB |
| 20–50 ms | 0.802110 | 0.181785 | +16.08 / +3.19 dB |
| 50–100 ms | 0.797974 | 0.128739 | +16.04 / +0.19 dB |
| 100–200 ms | 0.786231 | 0.129262 | +15.91 / +0.23 dB |
| 200–500 ms | 0.735923 | 0.130387 | +15.34 / +0.30 dB |

After boosted quiet material and 2 s silence, old gain stays 2.0; new gain is approximately 1.000081 and detector is rearmed. Following silence, tested 50–100 ms loud restart is approximately +0.33 dB relative target in the new version vs +15 dB in the original protection-OFF probe.

These are deterministic synthetic tests, not recorded movies, perceptual loudness measurements or device listening results. Separate sequence tests use an asymmetric stereo test signal and produce slightly different onset readings. The first 0–20 ms STILL substantially exceed the RMS target; the sample limiter ceiling is not an RMS loudness cap. No zero-overshoot promise is made.

## Executed build / tests

Manual SDK pipeline: aapt2, javac (Java 11 targeting Java 8), D8, packaging, zipalign and apksigner. Bootstrap/deprecation warnings only. Gradle configuration supplied; Gradle assembly not executed.

| Host functional suite | Passed checks |
|---|---:|
| DSP/routing/resampler/presets | 33 |
| Capture-scope specification | 27 |
| Platform-profile specification | 11 |
| Four-corner DSP/scenes | 18 |
| Mixed-band full-scene DSP/scenes | 65 |
| Cinema matrices/scenes | 149 |
| Current general dynamics/format/integration | 111 |
| Dialogue EQ/automation/pre-render/isolation | 85 |
| **Corrective sequence/pause/recovery/actual path** | **97** |
| **Total** | **596** |

The 111 general dynamics checks were adapted where the approved policy intentionally changes old behavior: sustained silence now clears rather than holds boost/estimate, nominal steady target checks allow asymmetric detector/deadband response within 1.2 dB, and cap/strength tolerances account for finite settling/deadband. Original expectations are archived under `baseline-0.9/tests/` and are not described as unchanged passes.

97 new checks cover mono/stereo at 8/44.1/48/96 kHz, fast quiet→loud correction, slow loud→quiet recovery, brief/long pauses, no gain increase during silence/subfloor noise, re-entry, repeated speech/pause/loud cycles, reset, OFF exact unity, hot samples, toggles/strength/chain-estimate changes and actual master-enabled 5.1/7.1 paths. The app itself remains 48 kHz stereo.

Additional evidence:

- New static integration/same-harness old/new comparison and frozen source/protection-section checks PASS.
- Both normal and active-dialogue production-loop allocation smoke checks PASS: measured counter overhead 48 bytes, observed 48 bytes over each 10,000-block run, net zero after measured overhead, three passes. Host timing varies; no phone battery/CPU inference.
- Retained capture/consent/UID-exclusion/foreground/watchdog/noisy cleanup, HRTF/dependency hashes, permissions, assets and package static checks PASS.
- Pinned Android 16 source audit: 9 hashes and 35 signature/constant/attribution checks PASS. Source audit, not reflection/OEM execution.
- Final signature/alignment/identity/certificate/CRC/HRTF/key-exclusion checks PASS.
- Source manifest hashes, ZIP CRC and private-key exclusion are verified at export.

## Known side effects / unverified acceptance

More rapid loudness reduction can reduce movie punch; slower recovery can temporarily leave the next quiet line lower. The deadband means the target is nominal, not exact. Noise above the floor may still rise; +6 dB boost cannot normalize arbitrarily quiet material; no repair of source clipping. Earliest transient overshoot remains without lookahead. Strong leveling or hard transient limiting can be audible. This is not LUFS normalization, true-peak limiting, hearing protection or an exact Opura port.

Input meter still reflects unprocessed captured audio and will fluctuate. Existing auto-preamp, dialogue/spatial interference, source dynamics and gain caps can affect final output even with the improved controller.

Not executed: actual Android install/update, UI/settings preservation, hidden API/Binder/OEM capture, Kodi/mpv/VLC compatibility, physical Silence test/exclusive headphone route, audible consistency/pumping/clarity/toggle acceptance, DAC/speaker leakage, source pause, Home/screen-off/reconnect, total latency/lip sync, real-device scheduling/underruns/CPU/thermal/battery/30-minute sessions, SPL/hearing safety. Android 14/16 profiles are retained, not newly device-certified.

Current evidence: `reports/`. Earlier baseline reports describe older versions only.
