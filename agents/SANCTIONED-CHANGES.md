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
