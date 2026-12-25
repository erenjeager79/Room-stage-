# CHECKPOINT — 2026-12-25, Build 5: everything remaining, in one build

## CI CONFIRMED ON REAL JDK 17 + ANDROID SDK 35 (run 51756157585, commit 09c65e9, EXECUTED)
- `build-with-sdk.sh (unchanged) exit=0`, **classes compiled: 121**, app source files 38, host test programs 41.
- **`check_fixes.py: 249/249 guards hold`** on the runner.
- **All four new Build 5 tests pass on JDK 17:** `DialogueAllLayoutsTest 5/5`, `CrossfeedTest 13/13`,
  `SurroundDelayTest 9/9`, `LayoutCheckTest 18/18`. Every one of the 18 host programs reports `0 failed`.
- **All three fingerprints bit-identical on JDK 17:** `0209a877…` / `4dc08567…` / `1358d62f…`.
- `SamplePathFingerprint 16/16` — **12 of 12 controls proved to move the shipped sound.**
- **Build 5 APK: `apk/RoomStage-Cinema-0.5.5-preview1-unsigned-key.apk`, 16,078,570 bytes,
  sha256 `22f41f682456624a49fc707d464b423e1881f02ba3e2fb5c31a80275b4d4af9f`**, signed with the local development
  key (`META-INF/DEVELOPM.RSA`) — **NOT update-compatible; uninstall/reinstall loses settings until a real key is
  added as a GitHub Actions secret.**

### Two defects in my OWN work, found and fixed during this build (stated, not hidden)
1. **A real CI failure.** CI run `51754939234` failed compiling `MainActivity`: a python variable called `nl` had
   been written into the Java source as a bare identifier in `layoutExport()` and `pictureTruth()`, where no such
   variable exists. The local stub compile HID it, because that environment already reports 100 errors and an equal
   count is not equal correctness. Fixed, and `MainActivity` now compiles cleanly against stubs for Shizuku, R and
   RoomView — the only remaining local error is the pre-existing source-8 lambda limitation in `AudioEngine`.
   Three guards (`B5-ERR`) now pin that whole class of bug.
2. **A meaningless green, caught before it was reported.** Run `51755518376` was `conclusion=success` and produced a
   real APK, but `ci-results/` contained no result file for any of the four new tests — the edit adding them to the
   `for t in …` loop had been lost when an earlier script aborted on a failed assertion before writing the file, and
   the `::error` annotations said "not run" without failing the step. **It was caught by reading `ci-results` rather
   than trusting the green tick.** Fixed: the tests are in the loop, and a missing or failing result now writes
   `B5_FAILED` and exits 1, so "green but never ran" cannot happen again.

## Where things stand
**Build 5 is complete and was pushed in ONE build, as asked.** The owner said: "Now I want each and every remaining
features, error fixing everything, in one build … Only thing I must hear is all feature discussed are successfully
added." So every remaining item was actually BUILT rather than argued about, and each one carries a measured number.
The full item-by-item record is in `agents/SANCTIONED-CHANGES.md` under "Build 5 — everything remaining, in one build".

## What was added, and what each one measures (all HOST measurements, nothing listened to)
| item | what it is | measured |
|---|---|---|
| 5.2 (S4) | dialogue clarity in ALL layouts | off = −120.00 dB in all 9 non-cinema layouts; on = −18.30 to −28.44 dB; 5.1/7.1 unchanged |
| 5.3 (F3) | same-spot speaker warning | **fires on the SHIPPED layout: `Center mid` and `Bass bus` sit at exactly (0, 1.3, 1.2)** |
| 5.4 (F6) | save / share a layout that survives reinstall | real `ACTION_CREATE_DOCUMENT` + a handler that WRITES it, `ACTION_SEND` chooser, controls included |
| 5.5 (F12) | picture must match the sound | per-object reason string; **8 of 7.1's objects are audible** |
| 5.6 (S7) | surround / back speaker delay | exact (5 ms → 240 samples), clamped at 25 ms, sources 6 and 7 only, default bit-identical |
| 5.7 (S8) | headphone crossfeed | 1 kHz left-only → right goes 0.00000 → **0.10143**; **found and fixed a real peak-safety bug** |
| 5.8 (S9) | smoother direction blending | **NOT shipped** — loudness-matched to 0.0000 dB, handed over as two WAVs |
| 5.1 (F10) | the 3.11 app choice really is wired | OFF → `createConfigForDefaultDisplay`; ON → `createConfigForUserChoice`; 35/35 |

## The one thing that is architecturally impossible, stated once and plainly
Dialogue clarity cannot be aimed at ONE chosen voice object, because `addDirection()` sums every source into one
combined HRIR per input and ear before rendering, so by render time there is no object k to aim an EQ at. What was
delivered instead is the part that was genuinely missing: dialogue clarity now works in **all eleven layouts**, which
it never did.

## Safety bug found and fixed during this build, by my own test
The first `Crossfeed` used `keep=1-0.5*a`, permitting an output of `P*(1+0.5*a)` — **30% above the input peak** at
the maximum amount, which prompt section 0 forbids. Corrected to `keep=1-a`, for which `|out| <= P` is provable.
Guard `B5-S8b` pins it.

## Verification state (EXECUTED on the host)
- `run-local-suite.sh` → **`RUNNER EXIT=0`**, 23 programs, all `0 failed`, `MEMORY-GROWTH OK`.
- **All three fingerprints bit-identical with every new control at its default:** `0209a877…` / `4dc08567…` / `1358d62f…`.
- `SamplePathFingerprint 16/16` — **12 of 12 controls proved to move the shipped sound.**
- `check_fixes.py: 246/246 guards hold`, `REAL exit=0`.
- `MainActivity.java`: 100 errors = the known stub baseline, `illegal forward reference: 0`. **CI's JDK 17 is the real proof.**

## Still OPEN, and NOT claimed fixed
- **3D lag / stuttering** — measured on the host (5.1 movie 2.164 ms, 7.1 movie 2.444 ms, worst single call 4.822 ms;
  ambience steering is a 5.5–6.0x multiplier), and the app now measures it on the owner's own phone. **Not fixed.**
- **Nothing has been listened to or run on a device.** Every number in this build is a host measurement.
- The Shizuku / no-Shizuku route remains **PAUSED** where it stood.

## Standing constraints
- Never open a pull request. All work stays on `arena/627b5a4a-room-stage`.
- Never `git add -A` — stage `source agents .github` only. `apk/` and `ci-results/` are CI-owned.
- Nothing in `source/` changes without a measured before/after; the frozen `agents/baseline/src` is never edited.

---

# RoomStage Cinema — full state checkpoint

**Written because the owner's chat was accidentally archived and recovered, and asked whether it can be
brought back.** Whatever happens to the chat window, everything needed to continue lives in this
repository. This file is the "remember where you left" file the owner asked for.

- **Repository:** `erenjeager79/Room-stage-`, branch `arena/627b5a4a-room-stage`
- **The owner's instruction that governs everything:** work autonomously, in small tasks, one build and one
  APK per set of items, never stop to ask.

---

## 1. Who the owner is, and the devices

Owner's own words: **"Iqoo z9 a 16, xiaomi pad 6 a14 ,iqoo neo 10r"** — iQOO Z9 (Android 16),
Xiaomi Pad 6 (Android 14), iQOO Neo 10R. The device that sent the bug report is a **vivo I2302,
Android 16 / API 36**, output `GHW-123P · type 22`. All three are API 29 or above.

Chosen capture apps, verbatim from the owner:
`com.brave.browser, com.android.VideoPlayer, com.android.bbkmusic, com.vivo.gallery,
com.google.android.youtube, com.instagram.lite, com.mochyy.mochymusic, com.stash.app, com.vivo.browser`
Note: `com.instagram.android` was **absent** from that list although the owner was using Instagram.

## 2. Standing rules the owner gave — never drop these

- **"no memory leaks"** — and report "none found" honestly rather than inventing one.
- **"don't drift , don't hallucinate"** — never state a finding not backed by executed evidence.
- **"work in small task, without any break any permissions (autonomous mode) , correct errors immediately,
  and predict mistakes and stop and minimize them as soon as possible"**
- **"I can't continuously say go for every task , you must work in connum meaning fully autonomous without
  me saying go you must continue to other task"**
- **"build all the 3.1 to 3.11 ... all one one build or one apk update"** — **binding: one build, one APK.**
- **"Ignore the PR branch that's a mistake"** — **never open a pull request.**
- **"leave the ultra for now"** — do not touch Ultra files or Ultra CI workflows.
- **"send apk"** — always disclose the signing-certificate constraint.
- **Prompt §0, which outranks convenience:** never remove or weaken peak protection, the numeric clamp,
  silence behaviour, or the headphone-disconnect stop.
- **Mistake #15:** never delete or weaken an existing test, assertion or fingerprint because it fails.

## 3. What is shipped right now

`apk/RoomStage-Cinema-0.5.5-preview1-unsigned-key.apk`, 16,074,474 bytes,
sha256 `bd7b1af49cca215872b649dbe8c20ceb861ca3e6e046b11e74bf614861c9f4aa`, signed `DEVELOPM.RSA`
(the local development key), from CI run `51745505659` on `ba2478a`, `classes compiled: 116`.
CI on that commit: `check_fixes.py: 224/224 guards hold`, `run-tests.sh exit=0` with `verify-balanced.py`
and `verify-package.py` both PASSING **including the approved AudioEngine delta**, `build-with-sdk exit=0`,
`SamplePathFingerprint 14/14 [10/10 controls proved to move the shipped sound]`, and all three fingerprints
bit-identical (`0209a877…`, `4dc08567…`, `1358d62f…`).
CI on that commit: `check_fixes.py: 213/213 guards hold`, `run-tests.sh exit=0` with
`verify-balanced.py` and `verify-package.py` both PASSING including the approved manifest delta,
`build-with-sdk exit=0`, all three fingerprints bit-identical, and all eight Build 3 host test
suites green on real JDK 17.

Supersedes the earlier `5b65a508…` / 16,062,186-byte build from run `51676684608`.

**It is signed with a local development signature and is NOT update-compatible with the installed
certificate.** The owner must uninstall and reinstall, losing settings, until a real signing key is added
as a GitHub Actions secret.

## 4. The three fingerprints — and the hole that was found and closed

| fingerprint | value | what it actually executes |
|---|---|---|
| `RendererFingerprint` | `0209a877a8bb15507842953478677eef58f6a8116f3b65a8e79c509db323c5e7` | `Binaural.Bank.prepare` — **ARCHIVED renderer** |
| `Ship1OutputFingerprint` | `4dc08567020218be112c4c96ca81eafe2ecf42091896a0484d5b0e22355cc797` | `Binaural.Processor` + `MasterDynamics` — **ARCHIVED renderer** |
| **`ShippedSoundFingerprint`** | `1358d62f55ab92d68e587eac5bd8f55dc926a9f02447d96df44b81d3632af663` | **`BinauralEnhanced.Processor` — the renderer the owner hears** |

**The hole, found 2026-12-24:** the plan's promise was "both fingerprints bit-identical ⇒ the shipped
sound is unchanged". **Both of those run the ARCHIVED `Binaural` renderer.** The path the owner actually
hears uses `BinauralEnhanced` (`AudioEngine.java`, `PlaybackCaptureStream.java`, `ShellStream.java`).
Neither fingerprint executed one line of it.

**Proved by measurement, not assumed:** a 0.0009 dB change to `BinauralEnhanced`'s main output path
(`output[2*n]=l;`) moved the new fingerprint `1358d62f…` → `b9221dc8…` while **both old hashes did not
move at all**. The source was restored and the hash returned.

`ShippedSoundFingerprint` is now wired into **both** `agents/harness/run-local-suite.sh` and
`.github/workflows/roomstage-source-verify.yml`, and its value is **frozen in the workflow so CI goes red
if the owner's sound moves.** It produced the identical hash on CI's real JDK 17.

## 5. BUILD 3 — the live task, and exactly what is done

The owner paused the Shizuku / no-Shizuku route. **3.1 was already shipped in `374a9d1`**, so this build
is **3.2 → 3.11, one build, one APK.**

**DONE and verified (EXECUTED, numbers below):**
- **3.2 click-free control changes**, **3.3 left/right balance**, **3.8 fade instead of cut on stop**,
  **3.9 safe start + maximum volume cap** — via two new files:
  - `source/app/src/main/java/in/roomstage/cinema/UserControls.java` — every new control in one
    immutable object, **every one neutral by default**, clamped to a stated range, NaN/infinity refused
    at the boundary, encode/decode that round-trips and refuses damaged text. **`UserControlsTest 50/50`**.
  - `source/app/src/main/java/in/roomstage/cinema/ControlStage.java` — applies them to real samples.
    **At neutral `process()` returns WITHOUT writing a sample** — not multiplying by 1.0, because that is
    equal but not bit-identical for negative zero. **`ControlStageTest 29/29`**, asserting raw float bit
    patterns including `-0.0` and `Float.MIN_VALUE`. Measured: the −6 dBFS cap holds a peak **1.2 → 0.5011872**;
    the stop fade reaches **exact 0.0**; across five combinations **no control makes the output louder than
    its input, worst excess 0.0**. Nothing here can weaken peak protection or the clamp. Allocates nothing
    per block.
- **3.10 quick-settings tile (state rule)** — `EffectToggle.java`, one stored key and one guarded
  `toggle()`, so the tile and the in-app switch cannot disagree. **`EffectToggleTest 17/17`**, including
  **4000 concurrent taps from 8 threads** landing back where they started.

**DONE since, all EXECUTED with measured numbers:**
- **3.5 bass bus level + 80/120 Hz split** — `BassSplit.java`, a real Linkwitz-Riley 4th-order crossover.
  `BassSplitTest 15/15`. Measured low-band response: **−6.02 dB at each split**, which is exactly what LR4 must give;
  at 100 Hz the 120 split passes −3.42 dB against −10.73 dB for the 80 split; bass +6 dB measured +5.47 dB at 40 Hz;
  a 6 kHz tone moves **0.000 dB** with bass at +12 dB.
- **3.7 night + loudness target** — `LoudnessTarget.java`. `LoudnessTargetTest 18/18`. The achieved target is measured
  at every choice; the limiter **refuses** an impossible boost and reports it (−28.00 dB, signed); night can only
  lower the target; digital silence is never amplified; −18 dBFS is deliberately neutral so the shipped sound is untouched.
- **3.3 centre voice + 3.5 bass level + 3.6 room size, on the real scene** — `SpatialControls.java`. `SpatialControlsTest 19/19`.
  Neutral returns the **same object** (reference identity). Room size measured: surround **5.16 dB at 0.5x → 6.33 dB at 2.0x**,
  with **total loudness drift 0.000 dB** — exactly the plan's criterion.
- **3.4 dialogue clarity in ALL layouts and per voice object** — `DialogueObjectClarity.java`. `DialogueObjectClarityTest 17/17`.
  Before: cinema layouts only, −120 dB (nothing) elsewhere. After: **all six layouts** get a real measured correction.
- **3.11 choice of any media app** — `AppChoice.java`. `AppChoiceTest 29/29`. Off by default, labelled EXPERIMENTAL,
  says it depends on the phone maker, and states the honest limit that a capture opt-out cannot be bypassed.
- **3.10 the tile SERVICE** — `EffectTileService.java` compiles, and is declared in the manifest. The manifest change is a
  **disclosed approved delta** in `verify-balanced.py`, frozen baseline untouched, **rejection proved by mutation both ways**
  (see `agents/SANCTIONED-CHANGES.md`). `EffectToggleTest 17/17` still covers the shared state rule.

**NOW ALSO DONE (EXECUTED):**
- **The controls ARE reachable from the app.** `MainActivity` gained a "Sound controls (new)" menu entry with sliders and
  toggles for every item, saved and loaded like every other setting so they survive a restart, and ONE button that returns
  everything to neutral. **`SpatialControls.apply(scene.copy(),userControls)` now runs in `rebuildFilter` before
  `BinauralEnhanced.Bank.prepare`** — that is the real render path — so **3.3 centre voice, 3.5 bass bus level and 3.6 room
  size genuinely act on the sound the owner hears.** At neutral `apply()` returns the very scene it was given, so the
  prepared bank cannot differ. Verified: all three fingerprints unchanged, and every measured number reproduced
  identically on CI's real JDK 17 (`BassSplitTest 15/15`, `LoudnessTargetTest 18/18`, `SpatialControlsTest 19/19`,
  `DialogueObjectClarityTest 17/17`, `AppChoiceTest 29/29` all present in `ci-results/`).
- The dialogue status text was corrected — it would otherwise have started lying once 3.4 existed.

**STILL NOT DONE — do not claim these:**
- **3.2 click-free fades, 3.8 stop fade, 3.9 safe start and volume cap are NOT yet in the live sample path.** They are built,
  tested and measured (`ControlStageTest 29/29`) but `AudioEngine.java` and `ShellStream.java` are **byte-frozen** by this
  project's own `verify-balanced.py` audit, and **no existing fingerprint covers `AudioEngine`**, so editing it would be an
  uncovered change to the shipped audio path. The in-app dialog says exactly this to the owner rather than letting them
  believe those three are live. This is the outstanding work.
- **Nothing has been listened to or run on a device.** Every number is a host measurement. `UserControls`, `ControlStage`, `BassSplit`, `LoudnessTarget`,
  `SpatialControls`, `DialogueObjectClarity` and `AppChoice` are built, tested and measured, but they are **not yet wired
  into `MainActivity`'s UI and not yet applied in `AudioEngine` / `ShellStream`**, so the owner cannot turn them on from the
  app screen yet. This is the outstanding work, and it needs CI to compile `MainActivity`.
- Nothing here has been listened to or run on a device. Every number above is a HOST measurement.

**Deliberately NOT in Build 3:** S9 smoother direction blending (touches the core sound — prepared as a
measured A/B and put to the owner, not shipped); S7 surround/back delay and S8 headphone crossfeed (only
if measurements come out clean and off-by-default); anything about other apps' performance; anything Ultra.

## 6. Still OPEN, and the owner was told so plainly

**The 3D lag / stuttering from the device report is NOT solved.** The `Bank.prepare` hypothesis is
**unproven and must be measured on the host before anything is claimed.** A row in
`agents/SANCTIONED-CHANGES.md` is still owed for the manifest / `verify-balanced.py` change.

## 7. How to work in this repository without breaking it

- Toolchain: `JAVA=/tmp/work/venv/lib/python3.11/site-packages/jdk4py/java-runtime/bin/java`,
  `TOOLS_JAR=/tmp/work/npmpkgs/package/tools.jar`,
  `AJ=/tmp/work/plat/android-platforms-master/android-34/android.jar`. **`/tmp` IS VOLATILE.**
- **Host tests must be written WITHOUT lambdas** (local bootclasspath cannot link `metafactory`).
- **A test's LAST LINE is load-bearing on CI** — end with `SUMMARY <Name>: n/n passed, 0 failed`.
- **Adding a test to `run-local-suite.sh` does NOT make CI run it** — add it in the workflow too, and
  confirm `ci-results/extra-<Test>.txt` appears.
- **Never `git add -A`. Commit `source agents .github` only** — `apk/` and `ci-results/` are CI-owned.
  To rebase past them: `git checkout -- ci-results apk`, then rebase.
- **Piping a check to `tail` destroys its exit code** — use `${PIPESTATUS[0]}`.
- Full local suite: `WORK=/tmp/x bash agents/harness/run-local-suite.sh`, must exit 0.
- Guards: `python3 agents/harness/check_fixes.py` — currently **224/224, REAL exit 0**.
- CI is the only place `MainActivity.java` / `RoomView.java` genuinely compile, and the only source of
  real JDK 17 + Android SDK 35.

## 8. Earlier work already shipped and verified

7 of the owner's 25 items built and verified: **F1, F4, F5, F13, F14, F9, S2 (3.1)**; 11 earlier defect
fixes; Build 2 items 2.1–2.12; Build 4's six device-report fixes (wrong label in the movie branch,
missing `POST_NOTIFICATIONS` on the no-Shizuku route, Notification-access vs Notifications explained,
the stale `onStop` projection callback that killed the new session, the Android 14 "Share one app" trap,
and real no-Shizuku diagnostics with a copy button). The no-Shizuku route N1–N7 shipped and is now
**paused by the owner**.
