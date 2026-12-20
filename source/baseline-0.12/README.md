# RoomStage Cinema 0.12 — continuous overall-output preview

This replaces the 0.11 settling-gated leveler following the report that actual movie output became less consistent. **At 100% strength, the full gain correction now responds continuously to actual final DSP output.** It no longer waits for a stable passage or relies on a small ±3 dB residual trim. Both output readouts use the same honest 200 ms RMS meter.

## Update and compare

1. Pause playback, **lower system volume**, and stop the existing effect. Stop/reconnect can restore louder dry audio.
2. Install **RoomStage-Cinema-0.12-ContinuousOutput-preview.apk** over the Cinema build from this conversation. **Do not uninstall first.** Same package/certificate, versionCode 12; existing scene and control preferences use the same storage/encoding. Installation/settings retention still need on-device confirmation.
3. Re-enable the Shizuku shell/system-wide media effect. Use the same Kodi/mpv/VLC player and movie passage. Run the **Silence test**; stop if original audio remains audible.
4. For the first comparison: **protection ON, leveler ON / 100%, Dialogue clarity OFF**, low fixed system volume. These are manual comparison settings, not a forced reset of your preferences.
5. Watch **DSP out** at the top and **measured DSP output** in Dynamics. They now read the same measurement; the top rounds to a whole dB, Dynamics to one decimal. Compare loud→quiet passages and rapid scene changes, not only steady tones. The Dynamics dialog updates live.
6. At full strength the goal is **roughly steady −18 dBFS RMS during active, reachable audio**. Brief transitions still vary. Silence must remain silence. **BOOST LIMIT** means the existing +6 dB gain cap prevents reaching the target; **CUT LIMIT / PEAK LIMITED** likewise explain constrained output.
7. If still poor, lower volume and stop or disable the leveler. Send a short account of the audible behavior plus the Dynamics status, device, player and scene. A screenshot alone cannot establish the full time history.

## What changed

- Full-authority actual-output feedback, with **no SETTLING gate or slow recovery hold**. The previous 1.5 s recovery / ±3 dB trim architecture is gone at full strength.
- Actual samples after gain, auto-preamp, knee, limiter and clamp feed a short 10 ms control envelope. The input measurement only anticipates large loud onsets; it does not decide upward recovery at full strength.
- Existing −15…+6 dB level-gain limits retained. Controller state itself is bounded, preventing hidden integrator windup. Silence blocks upward correction; peak limiting blocks positive feedback.
- Main output and Dynamics output now share one **unchanged 200 ms** actual-output meter. No slower cosmetic display smoothing was added to hide fluctuations. The faster control envelope is separate from that visible meter.
- Spatial renderer, HRTFs, stereo-derived 5.1/7.1 scenes, Center-mid dialogue processing and peak-protection algorithm unchanged. No added resampler, reflections, native code, lookahead or audio buffering.

## Evidence, not a listening guarantee

**883 current host functional checks pass**, including 92 continuous changing-output and 30 steady-tone distortion checks. The same new changing-audio harness run against archived 0.11 reproduces large quiet-output deficits. Across its 8 rate/channel cases, the shared 200 ms meter's 95th-percentile absolute target error falls from **9.63–9.71 dB to 0.77–0.82 dB**, including all transition windows. Independently measured 50 ms audio windows also improve; their all-transition 95th-percentile error remains **3.65–4.30 dB**, so this is not constant instantaneous output. These are synthetic host measurements, not recorded movie or on-device acceptance.

Some old expectations were intentionally superseded: quiet-passage gain must now recover promptly, and full correction is no longer restricted to ±3 dB. Original tests and source are archived in `baseline-0.11/`. See `VERIFICATION.md`, `CONTINUOUS-OUTPUT-DESIGN.md`, and fresh `reports/` for exact results and limits.

**Unverified on devices:** installation, UI interaction, Android/Shizuku capture, routing exclusivity, listening quality, DAC behavior, battery/thermal cost and lip-sync on Xiaomi Pad 6 Android 14 and iQOO Z9 Android 16. One APK is intended for both; compatibility is not guaranteed.

## Important limits

−18 dBFS RMS is digital average power, not LUFS, earphone SPL or a hearing-safe volume. Gain caps, silence, crest factor and peak protection can prevent attainment. Strong leveling reduces movie impact and can raise noise or cause audible gain modulation. Separate 0.944 linked sample protection is retained, but is not true-peak or hearing protection. Stop/reconnect can restore louder dry audio.

The common meter measures **DSP output before the temporary routing Silence-test mute**, Android volume and DAC. During the Silence test, it can still show active DSP output even though the processed route is muted; verify by listening at low volume and checking routing-test status. Input remains upstream and should fluctuate. No claim of matching Opura internals.

## Build and licensing

Use JDK, Python 3, OpenSSL, Android platform 35/build-tools 35.0.0: `ANDROID_SDK_ROOT=/path/to/sdk bash run-tests.sh`. Exported source excludes private signing keys. A fresh build generates a different certificate unless the original private key is supplied separately, and therefore cannot update this signed APK in place. `SOURCE-MANIFEST.json` verifies exported source files; delivery `SHA256SUMS` covers outer artifacts.

Earlier root design documents and baseline folders are historical; this README, `CONTINUOUS-OUTPUT-DESIGN.md` and `VERIFICATION.md` describe current behavior. First-party code Apache-2.0; dependency/HRTF notices retained. Preview software, no warranty.
