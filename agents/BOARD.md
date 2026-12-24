# BOARD — RoomStage Cinema AAA run (live)

Updated 2026-12-24, after the app's code was compiled and executed in this workspace.

## Scope in force (owner, 2026-12-24)
* **Ultra is out of scope** ("leave the ultra for now"). `ultra/` and the Ultra workflows are untouched.
* **Goal 3 = the performance of the RoomStage app itself**: sound quality, volume, clarity, surround feel,
  5.1 / 7.1 speaker placements, the buttons, the virtual speaker placements and presentation, the special
  effects. **Not** other apps on the device — those appear only as the safety guardrail P6.
* Owner's instruction: add all the proposed improvements and test them one by one, using both the local
  route and GitHub when necessary, fully autonomous.

## Phase 0 — done

| Exit criterion (prompt 5) | State |
|---|---|
| 1. Codebase map | **done** — `agents/00-codebase-map.md`, corrected the same day |
| 2. Frozen baseline + measured values | **done** — `agents/baseline/src/` (24 files, byte-identical to `source/`), `SHA256SUMS.txt`, and now real measured values in `agents/baseline/local-run/` |
| 3. Execution paths traced | **done** by reading, and the audio chain was then executed |
| 4. Existing test suite run unchanged | **done twice, by two compilers.** Here (real `javac` 8 + `android.jar`): all 21 host programs, all PASS, ~70 s. On a GitHub runner (real `javac` 17 + Android SDK 35): the repository's own `run-tests.sh`, **exit 0**. `RendererFingerprint` = `0209a877a8bb15507842953478677eef58f6a8116f3b65a8e79c509db323c5e7` in **all three** — upstream pinned value, local javac 8, runner javac 17 |
| 5. Findings verified | **started** — `agents/11-findings-verified.md`; 4 suspicions confirmed, 4 of my own earlier claims refuted |
| 6. Nothing in `source/` changed | **true** — `git status --short source ultra .github` is empty |
| 7. `agents/` written | **done** |

## What runs here now (no device, no listening)
* Real `javac` (OpenJDK 8 `tools.jar` from npm) + `android.jar` + a JRE from PyPI.
* `bash agents/harness/run-local-suite.sh` compiles the unchanged app sources and all 21 host programs,
  runs them, and runs `agents/harness/RoomStageProbe.java`, which measures placements, levels, effects
  and the room codec on the real code. Writes nothing inside `source/`.
* Not compiled here: `RoomView`, `MainActivity`, `StickyRoomHost`, `StreamService`, `ShellStream` — Filament
  1.51.0 is Java 17 bytecode. **They ARE compiled on the GitHub runner**: workflow
  `.github/workflows/roomstage-source-verify.yml` (added 2026-12-24) runs the repository's own
  `build-with-sdk.sh` with JDK 17 and Android SDK 35 — exit 0, **all 17 app files compiled, real APK built**
  (`ca80161901e2beaffd66533101d72d506d2e34c8bf27083d5c238790f05d48a7`), then its own `run-tests.sh`
  — exit 0 — and then our measurement probe, whose 217 output lines match the local run number for number.

## Confirmed so far (evidence class in brackets)
1. "Center mid" and "Bass bus" are the same point in **both** cinema layouts, both active [EXECUTED].
2. **REFUTED 2026-12-24 — my claim that two objects are named "Top Center" and that one cannot be selected is WRONG.** Executing all 11 layouts shows never more than one "Top Center" on screen, and object 9 is correctly not drawn and not hit-tested where it is not a speaker. Withdrawn.
3. The listener's mute/solo flags are never saved or restored [EXECUTED].
4. "Dialogue clarity" changes nothing outside the 5.1 / 7.1 layouts, although it is offered there [EXECUTED].
5. In 5.1-style the drawn markers say "SL"/"SR" for the two **unused** objects and "BL"/"BR" for the real surrounds [EXACT SOURCE].
6. Leaving a cinema layout silently throws away the user's positions, levels, mute and solo [EXACT SOURCE].
7. Opening a local file, or pressing Play, switches off the running system-wide effect [EXACT SOURCE].
8. One stored value appears under two different labels [EXACT SOURCE].
9. "Surround difference level" changes total loudness by only 0.45 dB across its whole range [EXECUTED].
10. Good news: 5.1 and 7.1 placements are symmetric and at cinema-standard angles; left/right rendering is
    correct; the room view is not mirrored and the facing arrow agrees with the audio; distortion 0.0000 %;
    0 bytes allocated per block [EXECUTED / COMPUTED].

## Refuted — my own earlier claims, withdrawn
position sliders missing · slider numbers not following a drag · ambience steering on by default ·
the room view mirrored and the arrow reversed.

## GitHub route — working
Workflow `.github/workflows/roomstage-source-verify.yml`, added 2026-12-24, runs on every push to this
branch. It builds and tests `source/` only, never touches `ultra/`, never modifies `source/`, and writes
its results back to this branch under `ci-results/`. Latest run `51604563119`: every step green.
Read the results with `ci-results/LATEST.txt` and the `::notice` annotations on the run.

## Next
1. Finish the "test one by one" pass on the remaining suspects, each with an evidence class.
2. Fix the confirmed Goal-3 defects one at a time, each with a before/after number from both routes and
   the whole suite re-run, `source/` kept runnable at every step.
3. Then the improvements the owner asked for, one at a time, off by default, proved not to degrade anything.
