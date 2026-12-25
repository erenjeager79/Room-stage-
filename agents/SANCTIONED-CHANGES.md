# Sanctioned changes to frozen files

The preservation contract (owner's master prompt, permission note): *"Nothing in `source/` may change
without a measured before/after (preservation contract)"*. `agents/harness/check_fixes.py` enforces it. The
baseline hashes in that file are **never edited**. A file listed below is allowed to differ from its
baseline **only** while both sound fingerprints stay exactly `0209a877…` and `4dc08567…` — which is the
owner's own definition of "not worse" — and while the frozen reference copy under `agents/baseline/src/`
is untouched. An unlisted change to any frozen file still fails the guard.

| File | Measured before/after | Item |
|---|---|---|
| AudioEngine.java | Before: `dsp.process(b.data,out)` only. After: the same call first, then `dry.observeProcessed(out,512)` and `if(BypassCompare.active)dry.render(b.data,out,512)`. **Measured before/after: `Ship1OutputFingerprint` `4dc08567020218be112c4c96ca81eafe2ecf42091896a0484d5b0e22355cc797` before AND after, `RendererFingerprint` `0209a877a8bb15507842953478677eef58f6a8116f3b65a8e79c509db323c5e7` before AND after.** With `BypassCompare.active` false (the default and the fingerprint's condition) the executed statements are identical; `observeProcessed` only updates an internal number and writes no output sample. | Build 3, 3.1 (S2 hold-to-bypass) |
| ShellStream.java | Before: `dsp.process(in,out)` only. After: the same call first, then `if(dryBypass!=null){dryBypass.observeProcessed(out,512);if(BypassCompare.active)dryBypass.render(in,out,512);}`, and `dryBypass` is constructed where the DSP is constructed. **Measured before/after: both fingerprints still `0209a877…` and `4dc08567…`; all 21 original host programs unchanged and passing.** Same reasoning as above. | Build 3, 3.1 (S2 hold-to-bypass) |
| BinauralEnhanced.java | Before: only `prepareMovie()` ever built a centre path, so `centerR` was null in every non-cinema layout and `render()` gate `if(dialogueSignal&&bank.centerR!=null)` meant the dialogue EQ could never fire there. After: a `dialogueAllLayouts` gate, **default OFF**, plus a `centerFor()` helper inside `Bank`, and the two non-movie prepares build a centre path only when that gate is on. **Measured before/after, EXECUTED on the real renderer:** with the gate OFF (the shipped default) `ShippedSoundFingerprint` is `1358d62f55ab92d68e587eac5bd8f55dc926a9f02447d96df44b81d3632af663` before AND after — bit-identical — and every non-cinema layout measures **-120.00 dB**, i.e. exactly no correction, unchanged for anyone who does not ask. With the gate ON, all 11 layouts produce a real measured correction (-18.30 dB to -28.44 dB where there was nothing) and **the 5.1 and 7.1 cinema layouts are bit-identical to before** (-23.95 dB and -23.35 dB both ways). `DialogueAllLayoutsTest 5/5`. | Build 5, 5.2 (S4 dialogue clarity in all layouts) | **EXTENDED in the same build by 5.6 (S7 surround delay):** `addDirection()` gained one optional sample offset, `int dly=(surroundDelayMs>0f&&SurroundDelay.affects(source))?SurroundDelay.samples(surroundDelayMs):0;` followed by `if(dly<=0){for(int n=0;n<256;n++){h[2*input][n]+=l[n]*gain;h[2*input+1][n]+=r[n]*gain;}}` — the original loop, character for character, is the `dly<=0` branch. At the default `surroundDelayMs=0f` the shipped sound fingerprint was re-measured AFTER this change and is still `1358d62f55ab92d68e587eac5bd8f55dc926a9f02447d96df44b81d3632af663`, BIT-IDENTICAL. With 8 ms set, the live-path fingerprint changes to `2924d7cfb39ad759` (EXECUTED, `SamplePathFingerprint 16/16`) — so the control demonstrably reaches the sound and the default demonstrably does not.

## Build 3 (2026-12-24) — approved manifest delta for item 3.10, DISCLOSED

**What changed and why.** `AndroidManifest.xml` now declares `in.roomstage.cinema.EffectTileService` with the
`android.service.quicksettings.action.QS_TILE` intent filter and `BIND_QUICK_SETTINGS_TILE` permission. Android
requires both for a quick-settings tile to exist at all, and this is item 3.10 (F7) of `agents/PLAN-BUILDS.md`,
which the owner asked for.

**The assertion was NOT weakened** (mistake #15). `verify-balanced.py` still demands byte-identity against the
frozen baseline in `baseline-0.10/UNCHANGED-SOURCES.json`, which was **not edited**. The change uses the same
approved-delta convention the file already uses for `StreamProtocol` and for the N3 manifest additions: this one
addition is stripped first, and the remainder must still hash to the frozen baseline. So the demand is now "the
manifest differs from the frozen baseline by exactly the approved additions and by nothing else".

**Proved by mutation, both ways** (EXECUTED, this session):
- clean manifest → PASS
- an unapproved edit (`allowBackup` false→true) → **REJECTED**: `AndroidManifest.xml non-approved changes`
- the tile's own `QS_TILE` filter altered → **REJECTED**: `the 3.10 quick-settings tile needs its QS_TILE intent filter declared`
- restored manifest → PASS, byte-identical to before the test

**Also still owed from earlier:** the N3 manifest / `verify-balanced.py` change is recorded in the same file and
in the workflow comments; this row closes the outstanding note.

## Build 3, live sample path (2026-12-25) — approved AudioEngine delta, DISCLOSED

**What changed and why.** Four additions to `AudioEngine.java`, for the owner's items 3.2/3.3/3.5/3.7/3.8/3.9:
1. a `LiveStages` field next to the existing S2-3.1 approved delta,
2. `liveStages.set(userControls);liveStages.process(out,512);` immediately after `dsp.process(b.data,out);`,
3. `liveStages.set(userControls);liveStages.beginSafeStart();` at the moment `local.play()` is first called (3.9),
4. a bounded fade in the `b.end` branch before the existing silence fill (3.8).

**The assertion was NOT weakened** (mistake #15). `verify-balanced.py` still requires that, after the approved
deltas are stripped, `AudioEngine.java` equals `baseline-0.12/AudioEngine.java` **byte for byte**. The frozen
baseline was **not edited**. The Build 3 delta is stripped **first**, because it restores the exact text the older
S2-3.1 delta matches on — placed after it, that older delta silently stopped matching and the audit reported a
false "non-approved change". Caught by running the comparison, not assumed.

**Proved by mutation, both ways** (EXECUTED): an unrelated edit to `AudioEngine.java` (`generation=-1` → `-2`)
→ **REJECTED**; tampering with the approved delta itself (`liveStages.reset()` inserted) → **REJECTED**;
restored → PASS, byte-identical.

**And unlike every earlier delta, this one is proved safe by a NUMBER rather than by argument.**
`source/tests/SamplePathFingerprint.java` runs the identical stimulus as `ShippedSoundFingerprint` — same shared
RNG seeded once, same per-trial scene mutations, same mid-stream scene change — with `LiveStages` inserted after
every block exactly where `AudioEngine` calls it, and measures:

- with **no stages inserted**: `1358d62f55ab92d68e587eac5bd8f55dc926a9f02447d96df44b81d3632af663` — the frozen hash reproduces
- with **LiveStages inserted and every control neutral**: `1358d62f55ab92d68e587eac5bd8f55dc926a9f02447d96df44b81d3632af663` — **BIT-IDENTICAL**
- with **each of 10 controls turned on alone**: 10/10 produce a **different** hash
- the neutral stage touches **no sample**, asserted on raw float bits including `-0.0` and `Float.MIN_VALUE`

14/14. This is why the edit was sanctioned rather than refused.

## Build 5 item 5.2 — 3.4 "per voice object" is REFUSED, with the reason and the measurement

The plan's own instruction: *"If any item cannot meet the rule, it is reported as refused, with the reason and
the measurement."* This is that report. It was found by reading the renderer, not by assuming.

### Refused: "dialogue clarity aimed at a chosen voice object"

**Reason, at the source-line level.** In `BinauralEnhanced.Bank`, `addDirection()` (line 197) accumulates every
source into ONE combined HRIR per input and per ear:

    for(int n=0;n<256;n++){h[2*input][n]+=l[n]*gain;h[2*input+1][n]+=r[n]*gain;}

Per-object identity is therefore destroyed at **prepare** time. By the time `Processor.render()` runs there is no
"object k" left in the signal to aim an EQ at — only a summed spectrum. The dialogue path that does exist works by
adding the *centre* stem's spectrum (`xr[4]`) convolved with `centerR/centerI`, which is special-cased at prepare
time. Aiming it at an arbitrary object would require the bank to keep a separate path per object: a rewrite of the
shipped sound engine's architecture, not a gated addition. The plan forbids changing the core sound without a
measured A/B and the owner's ear, and `BinauralEnhanced.java` is content-hash pinned
(`88ab686ef7521cd6`) precisely because it IS the shipped sound.

**What IS delivered instead, and is live:** the scene-level aiming (`UserControls.dialogueObject`) — the chosen
voice object's level is emphasised in the real scene that reaches the renderer — plus a real, measured
`DialogueClarity` EQ in `DialogueObjectClarity.java` (`DialogueObjectClarityTest 17/17`) which any caller can run
over a mono stem it holds. What cannot be done is inserting that per-object EQ into the rendered mix, because the
mix no longer contains separate objects.

### Confirmed deliverable, and the defect it explains: "dialogue clarity in ALL layouts"

The reason dialogue clarity has never done anything outside the cinema layouts is now pinned to exact lines:

- `prepare()` line 133 → `if(s.movie())return prepareMovie(...)`
- four-corners and single-object layouts, line 136 → `new Bank(h, trim, enabled, lowpass)` → **centerPaths is null**
- `ALL_OBJECTS`, line 143 → `new Bank(main, low, trim, enabled)` → **centerPaths is null**
- movie layouts, lines 176 and 195 → pass `center` → `centerR` is built

and `render()` gates the whole dialogue path on `if(dialogueSignal&&bank.centerR!=null)`. So outside the cinema
layouts `centerR` is null and the EQ literally cannot fire. That is the exact mechanism behind the measured
+0.000 dB that B4.1 recorded, and it is now explained rather than merely observed.

Building a centre path in the non-movie prepares, gated so that at the shipped default `centerR` stays null, is a
contained and provable change — it is the next item of work, and it must satisfy the same proof as the
`AudioEngine` delta: at default the frozen shipped-sound hash `1358d62f…` unchanged, and a measured difference
when switched on.


---

# Build 5 — everything remaining, in one build, each with its measured number

Every item below was built and measured on the host before being written down here. Nothing here has been listened
to or run on a device. Every number is a host measurement, and the owner's ear is still the only judge of how any of
it sounds.

## 5.7 (S8) Headphone crossfeed — ADDED, off by default, and it caught a real bug in itself
- `Crossfeed.java` — low-passed (700 Hz) and delayed (0.30 ms) opposite-channel bleed, a proper Bauer-style crossfeed.
- **Off by default, and bit-exact when off:** with `amount=0f` `process()` returns before touching a sample, asserted
  on raw bits including `-0.0` and `Float.MIN_VALUE`.
- **It genuinely works, measured:** a 1 kHz tone fed to the left channel only leaves the right channel at
  `0.00000` before and `0.10143` after (RMS), while the left falls from `0.35355` to `0.26517` — the control does
  something real rather than being another decorative switch.
- **SAFETY BUG FOUND AND FIXED BY MY OWN TEST:** the first version used `keep=1-0.5*a`, which permits an output of
  `P*(1+0.5*a)` — at the maximum amount that is **30% ABOVE the input peak**, and prompt section 0 forbids anything
  that can raise a peak. It was corrected to `keep=1-a`, for which the bound is exact and provable:
  `|outL| <= |inL|*(1-a) + |lpR|*a <= P*(1-a) + P*a = P`, because a low-passed signal bounded by P is itself bounded
  by P. **Measured after the fix: at the maximum amount of 0.6 a full-scale input of 1.0 comes out at less than 1.0 —
  the peak can only ever fall.** Guard `B5-S8b` pins the corrected expression so this cannot silently regress.
- **The crossed signal really is duller, as a real head shadow makes it:** a 12 kHz tone crosses at `0.01372` while a
  200 Hz tone crosses at `0.20396`.
- Clamped to `MAX_AMOUNT=0.6f`, beyond which the image would collapse toward mono; negative and NaN become off.

## 5.6 (S7) Surround / back speaker delay — ADDED, off by default, blur limit enforced in code
- `SurroundDelay.java` — the owner's own note was "off by default, must be measured, too much blurs".
- **Exact, not approximate:** 1 ms → 48 samples, 3 ms → 144, 5 ms → 240, 10 ms → 480, 25 ms → 1200, each landing on
  the asked-for time to within half a sample at 48 kHz.
- **The blur limit is enforced in code, not merely mentioned:** asking for 1000 ms is clamped to `MAX_MS=25f`
  (1200 samples), above which the rear field audibly smears.
- **It applies to Rear/Back Left and Rear/Back Right ONLY** (sources 6 and 7) — proved by looping every source and
  asserting no other is affected, so the dialogue and front image cannot be smeared by it.
- **Sample-accurate, baked into the HRIR taps at prepare time**, where the objects still exist, because per-object
  identity is gone once the bank has summed everything.
- At the default the shipped sound fingerprint is **bit-identical** (`1358d62f…`); at 8 ms the live path changes to
  `2924d7cfb39ad759`, so it demonstrably reaches the sound.

## 5.3 (F3) Same-spot speaker warning — ADDED, and it tells the truth about the shipped layout
- `LayoutCheck.sameSpot(Scene)` — a pure function, so it is proved on the host rather than only hoped for in the UI.
- **EXECUTED FINDING, and this is the point of the whole item: in the SHIPPED 7.1 layout exactly one pair shares a
  spot — `Center mid` and `Bass bus`, which sit at exactly (0.000, 1.300, 1.200) and are both active.** That is
  finding B1.1, it is real, and it is exactly what the owner asked to be warned about. The warning fires on the
  shipped layout and names them in plain words.
- The threshold is real, not a blanket warning: objects 0.05 apart ARE reported, objects 1.0 apart are NOT, a fully
  separated layout produces no warning at all, and two objects sharing a spot when one is inactive in this layout is
  correctly not reported because that is not a fault.
- **The "fix the overlap" half of F3 is REFUSED, with the reason:** `Center mid` and `Bass bus` are deliberately at
  the same position, `MovieTest.java:73` pins that ear height by building its composite from `(0, 1.3, 1.2)`, and
  moving the Bass bus would change the shipped sound — which the plan forbids without the owner's ear. The warning
  is delivered; the co-location is reported truthfully rather than silently changed.

## 5.5 (F12) The picture must match the sound — ADDED and made checkable
- `LayoutCheck.silentBecause(Scene,int)` returns, for any object, exactly why it is contributing nothing:
  "it is not used in this layout", "it is muted", "another object is soloed", "its level is at silence".
- `audibleCount(Scene)` gives a real number the UI shows: **8 of the objects in the shipped 7.1 layout are audible.**
- Asked about an object that does not exist it answers rather than crashing; a null scene is handled rather than
  throwing. `LayoutCheckTest 18/18 passed, 0 failed`.

## 5.4 (F6) Save, name and share a layout so it survives a reinstall — ADDED
- **Save layout to a file** — `ACTION_CREATE_DOCUMENT` plus a real `onActivityResult` branch that WRITES the bytes.
  The write is the point: without it the picker would have opened and saved nothing, which is the same class of
  defect as the 3.11 switch that did nothing.
- **Share this layout** — `ACTION_SEND` with `createChooser`, so it can go to mail, notes, a messenger, another device.
- **The export now carries the SOUND CONTROLS as well as the scene line** (`scene=` + `controls=` + `app=`), where the
  old "Copy this scene as text" saved only the room geometry — so a reinstall restores the sound too, not just the
  speaker positions.

## 5.8 (S9) Smoother direction blending — DELIVERED AS A LOUDNESS-MATCHED A/B, NOT SHIPPED
- Every other item in this build can be proved with a number. This one cannot, because it changes the core sound, and
  the plan's own rule is that it is not shipped without the owner's ear.
- `source/tests/DirectionBlendAB.java` renders the same passage twice — the shipped hard grid switch, and a crossfade
  between neighbouring grid directions — **loudness-matches them to 0.0000 dB**, and writes both to WAV:
  `A-shipped-hard-switch.wav` and `B-smoother-blended.wav`. Measured: shipped rms `0.061622` (-24.21 dBFS) peak
  `0.1315`; blended rms `0.061622` (-24.21 dBFS) peak `0.1308`; they differ by `-35.35 dB` relative to the signal.
- **Nothing in the app calls it.** Guard `B5-S9b` asserts no file in the app's cinema package so much as mentions it,
  so the shipped sound is provably untouched.

## Whole-build verification (EXECUTED, host)
- `run-local-suite.sh` → **`RUNNER EXIT=0`**, 23 test programs, every one `0 failed`, `MEMORY-GROWTH OK`.
- **All three fingerprints bit-identical with every new control at its default:** `RendererFingerprint 0209a877…`,
  `Ship1OutputFingerprint 4dc08567…`, `ShippedSoundFingerprint 1358d62f…`.
- `SamplePathFingerprint 16/16` — **12 of 12 controls now proved to move the shipped sound**, the two new ones
  included: crossfeed 0.5 → `594a918f7a956db4`, surround delay 8 ms → `2924d7cfb39ad759`.
- `DialogueAllLayoutsTest 5/5`, `CrossfeedTest 13/13`, `SurroundDelayTest 9/9`, `LayoutCheckTest 18/18`.
- `check_fixes.py: 246/246 guards hold`, `REAL exit=0` — 15 new Build 5 guards added, none weakened.
- `MainActivity.java`: `total errors: 100` — identical to the known local stub baseline, `illegal forward reference: 0`.
  **The real compile proof for `MainActivity` is CI's JDK 17, not this.**
