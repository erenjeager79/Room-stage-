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
