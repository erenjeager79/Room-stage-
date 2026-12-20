> **Note (0.5.3):** APK identity below is historical (0.13 preview). Current artifact: `build/RoomStage-Cinema-0.5.3.apk`
> (versionCode 29, versionName 0.5.3, 16,037,610 B, sha256 db6883f8a263df7aeecfa4b985d0d282f71fc5d1227cb260b833e83ebe5f232e, dev-signed).
> Current suite: `run-tests.sh` 1088 PASS + Robolectric harness 4 tests OK. See `docs/REPORT.md` §0c.

# Cinema0.13 Balanced Top preview — verification

## Artifact identity

- APK: `RoomStage-Cinema-0.13-BalancedTop-preview.apk`, **635,774 bytes**.
- SHA-256: `f8f698206174f0e5e382c9240c5b95fc9e9356b9775caf2f1740007bd5bafae2`.
- Package `in.roomstage.cinema`; versionCode **13**, versionName `0.13-balanced-top-preview`. Min API26, target/compile API35; original API34/API36 shell-capture profiles retained. Helper version13.
- APK v2/v3 verification and zipalign pass. Certificate matches delivered0.12: SHA-256 `f7317495a0e9e38d20610d1fd66289309717bba3a39c177c4118acaa5c31327a`.
- ZIP CRC and key exclusion pass; all6 packaged assets byte-identical to0.12. Development/preview certificate, not a Play-store production release.

## Current host functional suite:697 named checks/cases PASS

| Suite | Count | Scope |
|---|---:|---|
| General DSP |33|Existing routing/conversion/presets|
| Capture-scope specification |27|Logical policy, not Android capture|
| Platform profiles |11|API-shape policy, not device compatibility|
| Four-corner |18|Existing layout/DSP plus updated array-dimension expectation|
| Full-scene |65|Existing scene/control behavior|
| Cinema matrix |149|Original top-OFF routing and low-band budgets|
| Current dynamics |111|Formats, gain bounds, controls, headroom, protection, real path|
| Dialogue |85|Existing Center-mid EQ/automation/isolation/integration|
| Steady-tone quality |30|Output RMS and distortion after long reference settling|
| **Balanced reference/final volume/top** |**150**|New contract, routing, migration, volume independence|
| **Bass/vocal modulation cases** |**18**|Actual-output voice stability with procedural bass beats|

Counts are named test checks/cases, not every per-sample safety assertion. The697 count does not include static checks, model runs, performance probes or negative-control baseline runs. Existing general checks include pre-existing local conversion/resampler behavior; no new resampler was added.

### Policy changes disclosed

The user explicitly chose smooth long-term reference leveling plus independent volume, superseding0.12 tight short-window output control. Its92 changing-output,165 target-window and97 onset/recovery suites are archived under baseline-0.12, not falsely reported as unchanged passing acceptance. Current111-check DynamicsTest uses a neutral0 dB scene trim for independent raw-render/master comparisons; FourCornerTest expects the appended top slot but the listener remains index8. The30 quality checks retain the same limits, now measuring after20 s warmup rather than2 s. Original tests are archived. This release is not a promise of100 ms passage normalization.

## Bass-plus-vocal experiment: reproduces and reduces pumping

Procedural signal: constant1 kHz vocal-like component, amplitude.16, plus.55-amplitude40/60/100 Hz bass bursts lasting100 ms every500 ms, with5 ms edge ramps. Mono/stereo at8/48/96 kHz gives18 cases. Recover voice amplitude independently from **actual final float output** via50 ms sine/cosine lock-in, observing the last6 s of36 s. Final volume0, protection/leveler100%, no spatial processing in this isolation test.

| Implementation | Observed max–min voice-amplitude range |
|---|---:|
| Archived0.12, exact same compiled probe |**11.8387–12.2133 dB**|
| Current0.13 production master |**0.2104–0.3069 dB**|
| Separately coded Opura math model, stereo cases |**0.3377–0.4800 dB**|

Current acceptance: <1 dB per production case; stereo production range must not exceed model by more than.5 dB. Baseline runs are labeled BASELINE, not current test failures. They demonstrate the previous controller follows bass beats under this signal. Model is a re-expression of inspected source behavior, not an execution or binary-equivalence test of original Kotlin/installed Opura. Original16-bit input quantization and full app normalization paths are not reproduced exactly. **This does not establish real-film listening quality, exact Opura equivalence or zero pumping on all material.** Final positive boost can cause separate limiter pumping.

## Reference/final-volume/top evidence

BalancedTopTest150 checks include:

- DYN1→DYN2 migration keeps flags/strength with outputDb0; DYN2 roundtrip and invalid/range handling.
- At8/44.1/48/96 kHz mono/stereo, measured long-term reference within.35 dB and independently measured unity-volume final output within.4 dB after30 s on reachable.25 sine input.
- Final200 ms meter matches independently recomputed actual post-clamp power EMA within.0001 dB.
- Switching final volume to+6 dB produces+6 dB actual output within.15 dB without shifting reference by>.15 dB.−6 dB cut remains independent; return to unity smooth. This specifically catches the old pre-leveler trim-cancellation problem.
- Leveler/protection OFF still honor independent volume. Heavy overload stays finite/sample-bounded and reports PEAK LIMITED. Quiet cap/silence/rearm/OFF remain bounded.
- Both movie modes: top starts OFF, old ROOM2 migrates with original listener/trim/layout, ROOM3 retains top controls. Existing ROOM1 migration also passes in FourCornerTest.
- Top enable changes actual high-band FIRs, leaves old low-band allocation unchanged, scales only the center dialogue transfer, produces mono content in solo, cancels anti-phase input, responds to position/level/mute and does not receive center dialogue EQ.
- Existing solo bass filters exactly unchanged with top ON vs OFF. No new sub/bass boost.
- Modern master output is exactly identical with old scene.trim−6 vs0: hidden pre-level attenuation is not applied.
- Combined top+clarity+volume live changes remain finite/sample-bounded. All9 legacy modes ignore the new movie-top controls and top solo flag.

## Quality / preservation / allocation

- Steady20/40/80/200/997 Hz tones at8/48/96 kHz: RMS within.5 dB, measured2nd–7th harmonic distortion <1%, observed maximum **0.0031%** in these tests. Warm20 s, measure2 s. This is a limited steady-tone test, not a claim of transparency or absence of artifacts during arbitrary changes.
- Top-OFF original132-bank/11-mode renderer fingerprint unchanged: `0209a877a8bb15507842953478677eef58f6a8116f3b65a8e79c509db323c5e7`.
- Entire Binaural.java verified equal to0.12 plus only approved top/center-budget and modern pre-trim removal edits. No hidden spatial rewrite. DialogueClarity, capture protocol/scope/platform, manifest and HRTF hashes frozen.
- Local/helper entire sources match0.12 after stripping only the newly added reference/final-volume telemetry. Capture/routing/test mute/AudioTrack writing are unchanged.
- Exact original preamp and knee/limiter code-region equality. Existing.944 sample protection and.90 response headroom remain; neither guarantees true-peak/acoustic/hearing safety.
- Static audits verify independent knob placement before final peak stage, reference feedback placement, shared final meter, UI/control persistence, helper version13, schema migration, optional top/no new sub, no normal-loop allocations and APK markers/integrity.
- Original general/clarity allocation probes pass. Additional topON+clarityON production loop:10,000 blocks each pass, **0 net allocated bytes** after measured48-byte probe overhead. No new convolution/FFT/audio buffering for the top feed. Host throughput is recorded, not an Android performance guarantee.
- Pinned Android16 source audit:9 files/35 signatures/constants/attribution checks pass; package/streaming static safeguards pass. No Binder/Android audio execution.

## Important unverified behavior and limits

No physical device, emulator, ADB or listening test was available. Installation/update preference retention, portrait UI/touch behavior, Shizuku access, exclusive system-wide Kodi/mpv/VLC capture, actual DAC response, generic-HRTF height perception, stop/reconnect levels, battery/thermal cost, underruns and lip-sync remain **unverified** on Xiaomi Pad6 Android14 and iQOO Z9 Android16.

−18 dBFS is now a **longer-term pre-final-volume/pre-limiter reference**, as approved, not a fixed final short-window output. Several-second adaptation, transient variation, gain caps and silence are intentional constraints. The final independent knob can raise output above reference and activate limiting; high boost may reintroduce pumping/distortion. RMS is not LUFS or earphone SPL. Generic HRTFs can color sound; centered top content is not a recovered height channel. Cannot promise error-free, maximum-clean, perfectly constant or hearing-safe sound.

First test at LOW system volume: install over Cinema without uninstalling, protectionON, leveler100%, final volume0, clarityOFF, topOFF; run Silence test. Only then raise final volume gradually and try optional Top Center. Existing preferences are not force-reset. The old pre-leveler trim is bypassed in the modern path, so gain staging can change even with final volume0. Meters precede routing-test mute/hardware volume/DAC. Stop/reconnect may restore louder dry playback.

## Reproduce / export

`ANDROID_SDK_ROOT=/path/to/sdk bash run-tests.sh` with JDK, Python3, OpenSSL, platform35 and build-tools35.0.0. Fresh current results and baseline comparisons in reports/, historical versions in baseline folders. SOURCE-MANIFEST.json hashes the source export; delivery SHA256SUMS hashes outer files. Private signing keys and the supplied Opura archive are excluded. A fresh source build generates a different certificate unless original keys are supplied privately; it cannot replace this APK in place.
