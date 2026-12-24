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
