# 0.12 continuous overall-output controller

## User-visible contract

Maintain roughly steady actual outgoing RMS level as active movie audio changes, not merely display a fixed target. Full strength aims for −18 dBFS RMS, within existing level-gain/silence/peak constraints. The actual-output loop must continue during changing content; no requirement for audio to settle first. Main and Dynamics output meters must agree apart from display rounding.

The user reported 0.11 was worse. Their screenshot showed approximately −31 dBFS top output, −28.8 dBFS Dynamics output, a +10.8 dB target gap, −4.8 dB attenuation, and SETTLING / zero residual trim. The screenshot does not provide an audio timeline. Code inspection identified a valid failure mechanism: repeated input changes retriggered a 0.5 s feedback hold, leaving the slow input-driven gain recovery dominant. The differing visible averages further obscured diagnosis. The new dynamic harness reproduces the large quiet deficits with the actual archived 0.11 class.

## Replacement architecture

### Actual output owns full-strength gain

After every existing <=32-frame substep, accumulate squared actual final floating-point samples, averaged across channels. The measurement is after applied gain, auto-preamp, soft knee, linked sample limiter and clamp. No input-predicted output substitutes for this measurement.

Two envelopes use those same actual final samples:

- **Control:** 10 ms exponential mean power, seeded from the first audible substep/reseeded after sustained silence. Its error is `20 log10(TARGET_RMS / sqrt(controlOutputPower))`.
- **Visible:** the existing 200 ms exponential mean power, independently audited against actual samples. It is not slowed down for cosmetic stability. Main and Dynamics both read `targetOutputDb`; the legacy helper `outputDb` is an alias of the same Bundle value.

The full-correction state in dB integrates control error with a 25 ms error constant, 0.05 dB deadband and maximum 240 dB/s change. State is clamped directly to `20 log10(.178)` through `20 log10(2)`. There is **no ±3 dB residual-trim limit, no settling/recovery timer, no nominal-change/disagreement freeze**, and no reliance on the 2 s input-telemetry detector for full-strength upward correction.

That full state sets desired level gain. Gain moves in dB toward it with a 3 ms reduction / 10 ms increase time constant, linearly interpolated sample by sample within each substep. The existing 10 ms input power measurement remains only a one-sided anticipation guard: if its proposed level is >3 dB below the correction state, it can reduce the state before output feedback catches a large loud onset. It cannot hold upward recovery. A real final-output controller, not merely faster attack constants, owns the full normal correction range.

At partial strength the existing unity-to-correction blend remains, using input-measured nominal gain and no full-output servo integration. The UI explicitly says the fixed target is not enforced below 100%. DYN1 preferences/defaults remain compatible. Legacy field/key `feedbackTrimDb` / `feedbackDb` is retained for telemetry compatibility but now carries full correction state; UI labels it **Control**, not a small feedback trim.

### Anti-windup / silence / protection

Clamping the correction state itself prevents hidden accumulation beyond the level-gain limits. Positive feedback is blocked when the sample limiter is active. Silence below the existing .0005 RMS floor does not integrate upward. Brief gaps hold gain; after 600 ms, detector/control state is invalidated and retained positive gain returns toward unity with the existing 150 ms return. Previously attenuated gain is not raised by silence. The fast output envelope is freshly seeded when audible material returns; the visible meter remains an honest decaying output measurement.

Separate response-based auto-preamp, knee, linked 0.944 sample ceiling, 80 ms limiter release and permanent numerical guard remain exact code-region matches to 0.11. No lookahead or audio buffer was added. Peak protection is not true-peak or hearing protection. First loud transient samples can exceed the RMS target substantially.

### Wiring and scope

AudioEngine is byte-for-byte source-identical to 0.11. ShellStream changes only its two output-meter alias assignments; capture, PCM conversion, renderer calls, routing-test mute, writing and lifecycle are unchanged. Main uses the same targetOutputDb source for the top summary, Dynamics and diagnostics. Helper version advances to 12. Same package/certificate and preference encodings.

Renderer, dialogue DSP, Scene, RoomView, capture profiles/protocol/scope, Android manifest and assets match frozen previous sources/hashes. No resampler, reflections, channel reconstruction, native code or replacement player. Existing local conversion support is unchanged.

## Tests and policy changes

`ContinuousOutputTest` checks actual independent 50 ms output windows during frequent 400/600 ms amplitude changes, not only final steady tones. It reports ALL-transition statistics separately from post-100 ms windows. Both mono/stereo at 8/44.1/48/96 kHz are exercised. It checks screenshot-like loud→quiet recovery, actual positive gain when needed, unreachable quiet cap, silence/restart, changing multi-tone material, and actual movie-mode 9/10 paths with dialogue OFF/ON. The same compiled harness runs with archived 0.11 MasterDynamics first on the classpath as a negative control; its BASELINE FAIL records are expected evidence, not failures of current code.

`ContinuousQualityTest` checks host output RMS and 2nd–7th harmonic distortion on steady 20/40/80/200/997 Hz tones at 8/48/96 kHz. Current worst THD is 0.7984% in these tests, below the predeclared 1% ceiling; no claim of distortion-free or perceptually transparent processing. Current output is within 0.5 dB on these tones.

Historical test policy changes are explicit, not hidden: the 8 old assertions requiring <15% gain recovery during the first 100 ms of quiet material are reversed to require prompt recovery, because slow recovery is the reported failure. The old ±3 dB feedback bound assertion becomes the actual full correction −15…+6 dB bound. Counts remain 97 and 165 for those suites, but they are not all byte-identical old-policy tests. Original copies are retained in baseline-0.11.

The full current suite passes 883 functional assertions plus static audits, source/package/signature checks and zero-net-allocation host smoke tests. See VERIFICATION.md for exact measurements and limitations. Host synthetic tests cannot establish movie listening, phone/tablet capture, battery, thermal cost, lip-sync or OEM compatibility. Stronger active leveling can compress intentional dynamics and modulate noise; user listening acceptance remains pending.
