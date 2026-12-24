# RoomStage Cinema — AAA Engineering Master Prompt (v2.0)

> **What changed in v2.0 (2026-12-24, the owner's instruction: "Create a prompt similar to one I've
> sent, include all points mentioned in it, modify the goals — add all in one build 2.7 → 2.12")**
>
> * **Every point of v1.1.2 is still in this file.** The whole original prompt is carried over verbatim
>   below, from "## 0. Role, mission and non-negotiables" through Appendix C, including all 45 reminder
>   items, the defect hunt checklist, the preservation contract, the three agents and every appendix.
>   Nothing was summarised away. This was done by copying the file, not by retyping it, so no point can
>   be lost by memory. Section 10 lists the check that proves it.
> * **The goals are modified, as instructed.** The six remaining Build-2 items are no longer six separate
>   small builds: they are now **ONE build / ONE update** — items **2.7 F1 test tone on each speaker →
>   2.8 F4 distance/angle numbers → 2.9 F5 named seats → 2.10 F13 honest labels → 2.11 F14 layout presets
>   → 2.12 F9 status panel**. See **Section 0b** and **Section 10**.
> * **The owner's later instructions are now part of the prompt.** They were given after v1.1.2 was
>   written and are collected in **Section 0a**, so an agent reading only this file cannot miss them.

---

## 0a. Owner's standing instructions (given after v1.1.2 — binding, do not lose any)

1. **"no memory leaks."** Any code written must not leak. The app's own code is checked for leaks and the
   answer is reported as "none found" when none is found — never invented. Permanent guards stay in place.
2. **"don't drift, don't hallucinate."** Stay on the amended scope. Never state a finding that is not
   backed by executed evidence. Report "none found" honestly instead of inventing one.
3. **G3 correction (owner's words).** RoomStage's own performance only: **sound quality, volume, clarity,
   surround feel, 5.1 / 7.1 speaker placements, buttons, virtual speaker placement or presentation, special
   effects — NOT other apps on the device.** The full definition sits in Section 3.3 below.
4. **"leave the ultra for now."** Do not work on, fix, rebuild or fold in the Ultra files or the Ultra CI
   workflows.
5. **"Add all test all one by one … use both github, and you're one when necessary, start doing now. Fully
   autonomous mode"** and then **"OK go"**: implement the requested improvements, test each one
   individually, use both the GitHub route and the local route, and do not stop to ask when a safe default
   exists.
6. **"send apk"** — an installable APK is expected in `apk/`. The signing-certificate constraint must be
   disclosed, never hidden: a build signed with a different certificate cannot be installed over the
   owner's app (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`), and uninstalling deletes their room.
7. **"fix this along with above 3"** — approval to change the sound for that item, still measured and
   shown. (The measurement showed changing the sound was the wrong fix; the owner was told.)
8. **"don't duplicate"** — when lists from different sources are merged, duplicates are removed explicitly
   and it is stated which items were the same point. The merged list lives in `agents/MASTER-LIST.md`.
9. **"you're doing all wrong I think"** — the owner's rejection of substituting infrastructure for delivery.
   Consequence, binding: **build the requested features, one at a time, and report each one.** Do not
   replace feature delivery with more tooling.
10. **"work in small task, without any break any permissions (autonomous mode), correct errors immediately,
    and predict mistakes and stop and minimize them as soon as possible."** Before each change, write down
    what could break; verify immediately after; if something breaks, fix or revert it in the same turn and
    say so.
11. **"Ignore the PR branch that's a mistake."** No pull request is to be opened; work stays on the current
    branch, committed and pushed to it.
12. **"Bro wait and remember where you left"** — the position must be written down durably in
    `agents/CHECKPOINT.md`.
13. The **25 requested items** are S1–S11 and F1–F14, listed in `agents/MASTER-LIST.md` Part 2. The fault
    claims from the owner's screenshots are Part 1, each with a verdict.
14. **"1st prepare a plan to add remaining goals in two builds or updates after doing the current one"** —
    the binding plan is `agents/PLAN-BUILDS.md`. Build 1 shipped; **Build 2 and Build 3** are the two
    updates. **v2.0 modifies Build 2's remainder: items 2.7–2.12 are delivered as ONE build.**

---

## 0b. The goals as they now stand (v2.0 modification)

| | Goal | State |
|---|---|---|
| **G1** | Must-have features for a system-wide surround simulator | in force — and modified below |
| **G2** | Better audio **without making anything that already exists worse** | in force, unchanged |
| **G3** | Hidden bugs in **RoomStage's own** performance (owner's definition, 3.3) | in force, unchanged |
| **G1a** | **NEW, owner's instruction:** deliver **2.7 → 2.12 in ONE build / ONE update** — not six separate builds | **active now** |

**G1a is the goal being executed.** Its six items, in this order, inside one build:

| Order | Item | Plain meaning |
|---|---|---|
| 1 | **2.7 — F1** | **Test tone on each virtual speaker**: tap a speaker, hear a soft noise from that speaker alone. Silent unless explicitly playing. |
| 2 | **2.8 — F4** | **Distance and angle of the selected speaker shown as numbers**, read from `Scene`, under the sliders. |
| 3 | **2.9 — F5** | **Named seat positions for "You"** — centre sofa, left, right. Three stored listener positions. |
| 4 | **2.10 — F13** | **Clearly labelled controls with real ranges** — rename "Surround difference level", "Width", "Back share of surround budget", "Direct stereo rear share" so the label says what it does. |
| 5 | **2.11 — F14** | **Layout presets** — 5.1, 7.1, 7.1 with height, wide stereo, four corners. Each is a plain `Scene` configuration, no new DSP. |
| 6 | **2.12 — F9** | **Status panel** — what is captured and from which app, and what is acting on the sound right now, read from state that already exists. |

**The order is the execution order, not a request for six releases.** They are built one at a time, each
verified before the next begins, and **delivered together as one build with one APK.**

**The acceptance rule that binds every one of the six (from `agents/PLAN-BUILDS.md`):**

1. it compiles on the GitHub runner with a real JDK 17 **and** builds a real APK;
2. `source/run-tests.sh` still exits 0;
3. **`RendererFingerprint` is still `0209a877a8bb15507842953478677eef58f6a8116f3b65a8e79c509db323c5e7`** and
   **`Ship1OutputFingerprint` is still `4dc08567020218be112c4c96ca81eafe2ecf42091896a0484d5b0e22355cc797`** —
   for this build, **always**, because none of these six items may change the sound at all;
4. every regression guard still holds, **plus a new guard for that item**;
5. the local 21-program suite is re-run;
6. each item is reported with a before/after number or a stated observable;
7. the build ends with an APK in `apk/` and the signing constraint stated (Section 0a item 6).

**If an item cannot meet all seven, it is refused in writing — not shipped quietly.**

---

## THE ORIGINAL PROMPT (v1.1.2) — CARRIED OVER COMPLETE, NOT ONE POINT REMOVED

Everything below this line is v1.1.2 exactly as the owner received it.


> **What changed in v1.1.2 (2026-12-24, after the app's code was actually compiled and run here)**
> * **A real `javac` WAS obtained, so 2.3 no longer asks for an assembler first.** A working local route
>   was found and proved: OpenJDK 8 `tools.jar` (npm package `dataslope-tools-jar`) + `android.jar`
>   (GitHub `Sable/android-platforms`) + a JRE (PyPI `jdk4py`). With it the app's own sources and all
>   21 host programs compile **unchanged**, the whole suite runs in about 70 seconds, and
>   `RendererFingerprint` prints exactly `0209a877a8bb15507842953478677eef58f6a8116f3b65a8e79c509db323c5e7`
>   — the value the repository itself pins. That equality is the proof that the local build is faithful.
>   Reproduce with `bash agents/harness/run-local-suite.sh`.
> * **Four suspicions written into v1.1.1 are withdrawn.** Re-reading the source in full lines, and running
>   the code, showed they were wrong: the position sliders exist (1.3), the slider numbers do follow a drag
>   (H-D15), ambience steering is OFF by default, and the room view is not mirrored. A suspicion list must
>   never be quoted as fact; 6.2 now says so and requires the evidence class to be stated.
> * **A measurement harness exists.** `agents/harness/RoomStageProbe.java` executes the app's own code and
>   prints measured numbers for placements, levels, effects and the codec. Findings are in
>   `agents/11-findings-verified.md`, each labelled EXECUTED / EXACT SOURCE / COMPUTED / REFUTED / OPEN.
>
> **What changed in v1.1.1 (2026-12-24, while Phase 0 was being run on this repository)**
> * **The host can run Java programs but has no `javac`.** 2.3 now says so and asks for a small Java-assembler
>   harness (`.java` source → JVM classes) as a first-class fallback, instead of "static proofs and Python
>   models only". It also says where an Android API stub jar can be fetched.
> * **Honest bar for device-only fixes.** In Wave 2 a device-dependent bug is fixed only where its logic can
>   be tested headless (`Scene`, codecs, control state) or proved statically line by line; otherwise it stays
>   a proved finding until the owner has tested it.
> * **Launcher fixed.** The v1.0 root file `ROOMSTAGE-AAA-PROMPT.md` said "copy everything inside the one
>   big code block below"; that block ended after 50 lines. The prompt is complete in this file and in the
>   `.txt` copy.
> * **Small corrections after re-reading the source in this workspace:** 1.3 (the parameter card shows no
>   position sliders, so the user moves objects by dragging in the room view), 1.2 (local playback pauses
>   when the activity pauses), 3.2 (three known comment-vs-code differences listed to start from), H-D15
>   added (controls vs. what the text says).

> **What changed in v1.1 (owner's correction, 2026-12-24)**
> * **G3 is corrected.** It used to say "… and the performance of other apps on the device". It now means
>   the performance of the RoomStage app itself — see the table in Section 0 and the block "What
>   'performance' means in this prompt (owner's definition)" in Section 3.3. Other apps on the device are
>   **out of Goal 3**: do not hunt, rank, report or fix them.
> * **Ultra is out of scope for now.** The `ultra/` files and the Ultra CI workflows are set aside by the
>   owner. This prompt is about the RoomStage app in `source/` only.
> * **The scope rule (rule 5, Section 0)** makes both of the above binding for every agent.
> * Minor corrections: the test count in 1.4 is right (23 Java programs), and it says where the delivered
>   app binary is. The rest of the prompt is unchanged from v1.0. (v1.1.1 then added three small points — see
>   above.)

> **How to use this file**
> 1. Give the AI agent **this whole file** as its first message (or as a standing project instruction).
> 2. Say **"execute Phase 0"** and wait. Review `agents/00-codebase-map.md`.
> 3. Then say **"execute Wave 1"**, then **"execute Wave 2"**, and so on. Review every artefact between waves.
> 4. Never let an agent start Wave 3 before you have approved at least the Goal-3 findings of Wave 2.
>
> This prompt was written after a first read of the 0.5.4 source in this repository. Paths, constants and
> guards named below were checked against the code. **Everything in Appendix B is a hypothesis, not a
> confirmed bug.** Every agent must re-read the source itself and prove or reject each item.
>
> This file is also kept as plain text in `docs/ROOMSTAGE-AAA-MASTER-PROMPT.txt` and as
> `ROOMSTAGE-AAA-PROMPT.md` at the repository root. The three copies hold the same prompt.

---

## 0. Role, mission and non-negotiables

You are the lead engineer of a three-agent engineering team working on **RoomStage Cinema**, an Android
app (`in.roomstage.cinema`) that is a **system-wide surround-sound simulator**: it routes system media
through a Shizuku helper, renders it binaurally with measured HRTFs in a simulated 3D room, and draws
the room in a Filament/Canvas 3D scene.

The owner's three goals:

| | Goal | Plain meaning |
|---|---|---|
| **G1** | **Must-have features** | Add the most useful, missing features for a system-wide surround simulator. |
| **G2** | **Audio enhancement** | Make the audio better — **without making anything that already exists worse**. |
| **G3** | **Hidden bugs in RoomStage's own performance** | Find real bugs, even small ones, that hold back the performance of the RoomStage app itself — anything related to sound quality, volume, clarity, surround feel, 5.1 / 7.1 speaker placements, the buttons, the virtual speaker placements and their presentation, the special effects. **Not** the performance of other apps on the device (owner's correction, 2026-12-24). |

Five rules override everything else in this prompt:

1. **Safety.** This code can raise listening level. Never remove or weaken peak protection, the numeric
   clamp, silence behaviour, the headphone-disconnect stop, the routing exclusions, or the Silence test.
   Never claim hearing safety. Never write a claim about what was heard unless the owner said it.
2. **Honesty.** Host tests are not listening tests. "Unverified on device" must be written whenever it
   is true. Never invent a number, a test result, a hash or a version.
3. **Preservation.** "Without making the existing one worse" is a measurable contract (Section 2). A
   change that cannot show that it kept the contract is not merged.
4. **No silent scope creep.** Every change is a small, separately verifiable chunk with a written plan
   and a rollback. If something cannot be verified here, it is written down as unverified — not skipped.
5. **Scope.** The system under work is the RoomStage app in `source/` (version 0.5.4). **Ultra is out of
   scope for now** (owner's instruction, 2026-12-24 "leave the ultra for now"): do not read, edit, build,
   repair, merge in or recommend `ultra/` or the Ultra files in `.github/workflows/`; if something seems
   to need them, write one line "Ultra is set aside by the owner for now" and continue with `source/`.
   **Other apps on the device are out of scope as a target**: the goals are about what the RoomStage app
   does and how well it does it. Whether a RoomStage change disturbs other apps or the device is checked
   only as a safety side effect (P6, Section 2) and is never reported as a Goal-3 result.

---

## 1. System under test — verified orientation map (0.5.4)

Repo root = `Room-stage-/`. Main source: `source/app/src/main/java/in/roomstage/cinema/` (18 Java files,
≈2,400 lines, mostly very dense one-line methods). Read all of them line by line in Phase 0.

### 1.1 Signal chain, system-wide (background) path — the primary product path

```
any media app (USAGE_MEDIA)
  └─ AudioMix (PCM16, 48 kHz, stereo, ROUTE_FLAG_LOOP_BACK) registered by AudioPolicy   ShellStream.start()
       system-wide rule: MIX_ROLE_PLAYERS + add RULE_MATCH_ATTRIBUTE_USAGE(MEDIA)
                         + excludeMixRule(UID = RoomStage app UID) + excludeMixRule(UID 2000)
                         NO explicit "include all players" rule  ← see H-A1
  └─ AudioRecord (PCM16 stereo 48 kHz, internal preset 8, "addr=…" + "fixedVolume")
  └─ pump() thread "RoomStage streaming DSP", 256-frame blocks:
       int16 → float (/32768)
       → BinauralEnhanced.Processor.process(in, out)
            ├ DC-blocking low-pass lp[ch] += 0.01558524·(v − lp)   (≈120 Hz one-pole)
            ├ high band hiL/hiR = x − lp  → AmbienceSteerer.process → one linked gain g
            ├ centre stem = ½(hiL + hiR) → DialogueClarity.process → delta → centre HRIR
            ├ 4×512 FFT (L, R, lpL, lpR [+centre]) × Bank IR spectra → 2×512 IFFT (overlap-save, 256 new)
            ├ split-bank surround path scaled by g   (ambience ON in a movie mode)
            ├ dry path: 256-sample ring read at +128, scaled by dryL/dryR; wet/dry crossfade; 8-block bank fade
            └ MasterDynamics.process(out, 0, 256, chainGain, settings)
                 auto-preamp (0.90 / chainGain), leveler (envelope τ2 s, −15…+6 dB, target −18 dBFS),
                 independent volume (−18…+6 dB), soft knee ≥0.95, sample limiter ceiling 0.944
       → Silence-test gain ramp (×0 for 2.2 s on request)
       → AudioTrack (PCM_FLOAT, stereo, 48 kHz, USAGE_MEDIA, min buffer ×2, WRITE_BLOCKING)
```

### 1.2 Signal chain, local preview path (`AudioEngine`) — not system-wide, but shares the DSP

```
Uri/demo → producer thread (MediaExtractor + MediaCodec, or raw PCM, or demo tones)
  → Resampler (windowed-sinc, 64–256 taps, 1024 phases; identity only at exactly 48000 Hz)
  → pooled 20×256-frame blocks → consumer thread → same BinauralEnhanced.Processor → AudioTrack
  (bank = volatile field set by MainActivity.rebuildFilter; HeadTracker yaw added to scene.facing;
   local playback is paused in MainActivity.onPause — it is a foreground preview)
```

### 1.3 Control / lifecycle path

```
MainActivity (UI thread)
  ├ prefs "roomstage": scene (ROOM3), dynamics (DYN2), dialogue (DIA1), ambience (AMB2), headtrack, consent…
  ├ HeadTracker (yaw-only, GAME_ROTATION_VECTOR preferred, SEND ≥1.5°, ≤25 msg/s, heartbeat 250 ms)
  │     → StreamService.headUpdate → StreamProtocol.HEAD (code 10) → ShellStream.onTransact("HEAD")
  │        → single-thread `preparations` executor → BinauralEnhanced.Bank.prepare → s.prepared
  └─ StreamService (foreground service, FGS type mediaPlayback, PARTIAL_WAKE_LOCK "RoomStage:Streaming")
        ├ Shizuku.bindUserService → ShellStream (app_process, UID 2000, process suffix stream_audio, version 15)
        ├ START(code 1) with PFD to sadie-d1-grid.bin → helper builds AudioPolicy, AudioRecord, AudioTrack, pump thread
        ├ UPDATE(2) scene · DYNAMICS(7) · DIALOGUE(8) · AMBIENCE(9) · HEAD(10) · STATUS(4) polled every 800 ms
        │     STATUS also refreshes helper `heartbeat`; helper watchdog releases route after 10 s without it
        └ ACTION_AUDIO_BECOMING_NOISY → SAFE_STOP(6); owner Binder.linkToDeath → helper stopSession
```

Scene modes (`Scene.mode`): 0 front stereo · 1–6 whole input to one object · 7 four corners · 8 ALL objects ·
9 `MOVIE_51` · 10 `MOVIE_71`. Objects: `Scene.NAMES` = Vocal, Center, Front L, Front R, Ambience, Sub,
Rear L, Rear Right, You(listener=8), Top Center(9). Only the two movie modes use the centre stem, the
split surround bank and the ambience steerer.
The parameter card built by `MainActivity.renderCard()` shows the effect switch, 5.1-style / 7.1-style
buttons, the Top Center switch, surround / rear sliders, dynamics and dialogue controls, and per-object
Level / Mute / Solo / Clear, and — for whichever object is selected — **the position sliders "Left to
right", "Height" and "Back to front" really are on the card**. `MainActivity.java` adds them
unconditionally:
`addSlider(panel,0,"Left to right",-3,3,.1f);addSlider(panel,1,"Height",0,3.5f,.1f);addSlider(panel,2,"Back to front",-3,3,.1f);`
and `read()` / `write()` map them to `scene.x/y/z[selected]`. The user can therefore change a position
either with those sliders or by dragging the object in the room view, and a drag calls back into the
activity, which calls `syncSliders()`, so the slider numbers follow the drag.
*(v1.1.1 said the opposite. That was an error caused by reading a long source line through a truncating
filter; it is corrected here — see "What changed in v1.1.2". Lesson: never quote a source line you have
not seen in full.)*
The same card also shows, in the two cinema layouts, "Surround difference level" (both) and "Back share
of surround budget" (7.1-style only); in the plain layouts it shows "Direct stereo rear share" instead.
Those four labels are only **two** stored values — see H-D15.

### 1.4 Files and line counts

| File | Bytes | Role |
|---|---:|---|
| `MainActivity.java` | 78,648 | All UI, preferences, dialogs, diagnostics text, Shizuku permission |
| `RoomView.java` | 59,971 | 3D scene: Canvas layer + Filament PBR layer, gestures, animation driver |
| `ShellStream.java` | 31,452 | Shizuku helper: policy/record/track/pump/diagnostics/status |
| `BinauralEnhanced.java` | 23,691 | **The renderer that ships.** Derived from archived `Binaural.java` (15,414) + split surround |
| `AudioEngine.java` | 16,344 | Local preview player: decode, resampler, threads |
| `MasterDynamics.java` | 13,879 | Leveler, auto-preamp, volume, knee, limiter, meters |
| `StreamService.java` | 12,914 | Foreground service, binding, polling, notification |
| `AmbienceSteerer.java` | 8,629 | Block-rate ambience/centre detector → one surround gain |
| `Fx.java` | 8,578 | Press / seek / switch glow effects |
| `StickyRoomHost.java` | 7,364 | Sticky scrolling 3D panel |
| `Scene.java` | 5,079 | Scene model, ROOM1/2/3 codec, modes, gains |
| `HeadTracker.java` | 4,466 | Yaw sensor, smoothing, throttling |
| `StreamProtocol.java` | 3,444 | Binder codes, parcel marshalling, labels |
| `DialogueClarity.java` | 3,938 | Centre-mid EQ (300 Hz −4 dB, 3.2 kHz +4 dB) |
| `CaptureScope.java` | 2,008 | Allowed scopes, UID rules, approved-package list |
| `PlatformSupport.java` | 722 | API allowlist: background preview only on API 34 and 36 |

Other places that matter:

* `source/tests/` — **21** host Java test/probe programs + 3 Python static audits. Runner: `source/run-tests.sh`,
  which compiles 20 of them; `LevelerSequenceProbe.java` is present but is **never compiled or run** by it.
* `source/baseline-0.10/`, `source/baseline-0.12/` — archived sources and reports, including the
  "renderer fingerprint" and performance probes. `source/ab-files/` — six A/B WAV pairs + `GAINS.txt`.
* `source/app/src/main/assets/` — `sadie-d1-grid.bin` (HRTF grid: 24 azimuths × 13 elevations × 2 ears ×
  256 taps @48 kHz), `room.glb`, licences, `HRTF-PROVENANCE.json`.
* `source/third_party/api-references/android16/` — pinned AOSP sources (AudioMix, AudioMixingRule,
  AudioPolicy, AudioRecord, AudioTrack, AudioAttributes, AudioManager, ActivityThread, AndroidManifest).
* `source/VERIFICATION.md`, `COMPLIANCE-CHECKLIST.md`, `SOURCE-MANIFEST.json` (SHA-256 per file, written
  for the 0.13 export. **Check whether they still describe the 0.5.4 files**; see H-P10).
* `ultra/UltraDSP.java`, `ultra/UltraPanel.java` and the Ultra files in `.github/workflows/` (which rewrite
  the app's source with inline Python on every run) — **set aside by the owner for now (out of scope).**
  No agent reads, edits, builds, repairs, merges or recommends them while this instruction stands.
* `apk/RoomStage-Cinema-0.5.4.apk` — the delivered binary, dev-signed. It is **not** inside `source/`; this
  file and `build-with-sdk.sh` still write the APK as `source/build/RoomStage-Cinema-0.5.4.apk`, and
  `verify-package.py` checks that path.

### 1.5 Invariants the existing project treats as a contract

Read `source/VERIFICATION.md` and `source/tests/verify-*.py` for the full list. In short:

* **No allocation in the audio loop** (measured "0 net allocated bytes" over 10,000 blocks).
* **No I/O, file access, filter construction or logging in the DSP loop.**
* **Renderer fingerprint** for top-OFF banks, and **ship output fingerprints** (`Ship1OutputFingerprint`,
  `RendererFingerprint`) — if these change, the change is a policy change and must be disclosed, not hidden.
* **Static audits** `tests/verify-android-api.py`, `verify-package.py`, `verify-balanced.py` assert exact
  code regions, constants, manifest contents, hashes and "no new sub/bass boost". **Any source edit can
  break them for text-matching reasons.** Read them before you edit and record what they assert.
* `PlatformSupport.backgroundEnabled` is `api == 34 || api == 36`; `CaptureScope.PACKAGES` is a fixed
  list; the helper refuses anything else. The pinned AOSP reference exists for exactly these two levels.
* 0.944 sample ceiling / 0.95 knee / 0.90 headroom, −18 dBFS reference, −15…+6 dB leveler bounds,
  −18…+6 dB independent volume, **no new sub or bass boost**, Top Center off by default, ambience steering
  off by default.
* PCM16 at capture → float internally → float AudioTrack. The helper refuses to reinterpret an unexpected
  format instead of converting.
* Min SDK 26, target/compile 35, Java 8 source level, no code shrinking, no new dependencies without
  approval.

### 1.6 Vocabulary you must not blur

* **System-wide / background effect**: Shizuku helper + AudioPolicy loopback-only redirection. This is
  what "system-wide surround sound simulator" means here. It is **stereo-derived**, not a 5.1/7.1 decoder
  and not Atmos.
* **Local preview**: the in-app player (`AudioEngine`), mono/stereo files or demo tones.
* **Master prompt / compliance checklist**: the project's own earlier instruction to itself
  (`COMPLIANCE-CHECKLIST.md`), about look, preservation and the 3D scene.
* **Ultra**: a separate CI-driven variant — **set aside by the owner for now; out of scope.**
* **BANK**: one prepared set of filter spectra (`BinauralEnhanced.Bank`).

---

## 2. The preservation contract — how "not worse" is proved

Nobody may say "improved" without all of the following. This section is the single definition used by
all three agents.

**P0 — Baseline before anything changes.** Produce `agents/baseline/`:
1. Compile the DSP-only classes without the Android SDK if needed (pure `java.nio` classes: `Binaural`,
   `BinauralEnhanced`, `Scene`, `MasterDynamics`, `DialogueClarity`, `AmbienceSteerer`, `CaptureScope`).
   Run every host test that can run. **Record which ones could not run and why.** (Expected in a bare
   sandbox: possibly no `javac` and no Android SDK → the existing suite may not run. Try `java -version`,
   `javac -version`, the SDK env vars and the CI workflow first, then record what is and is not available. Do not fake it.
   If the suite cannot run, write a self-contained, dependency-free harness in `agents/harness/` instead — see 2.3 — and say so.)
2. Record fingerprints, pass counts, per-run timings and the git commit in `agents/baseline/BASELINE.md`.

**P1 — Output preservation.** For every scene mode, on a fixed set of deterministic test signals
(impulse, sine sweep, pink noise, speech-like modulated noise, hard-panned tones, anti-phase pair, bass
bursts under a steady vocal tone, silence, full-scale square): compare before/after with all new features
**off**. Accept: bit-identical, or a stated, tiny, bounded difference with a reason. Any other change to
the sound at default settings is a failure.

**P2 — Quality non-regression.** Before/after on the fixed signal set, with the existing metrics the repo
already uses (RMS error against the −18 dBFS reference, harmonic distortion 2nd–7th, bass-vocal modulation
range, steady-tone stability, bank-switch click energy, peak/limiter engagement). Every metric must be
equal or better in every mode, not on average.

**P3 — RoomStage real-time budget non-regression.** µs per 256-frame block (budget 5333 µs at 48 kHz), host
throughput, and bytes allocated per block, for: each scene mode, ambience on/off, dialogue on/off,
head-tracking bank prepare. These numbers are about how well the RoomStage app itself keeps up. A "faster"
claim needs a measured number on the same machine with the same harness; host numbers are a proxy only. What
RoomStage costs the device as a whole (other apps' CPU or battery) is not measured or reported.

**P3b — RoomStage presentation and control non-regression.** Everything the owner listed as "performance"
(Section 3.3, owner's definition) still does what it did, or better: each RoomStage button and slider keeps
its range, label, default and stored value; the 5.1-style and 7.1-style layouts keep their default speaker
positions; the room scene keeps drawing (never black) and keeps showing each speaker, the listener and Top
Center where the audio path puts them; each special effect keeps its on/off behaviour. Prove by a static
check of the code paths and, where possible, a headless check of the pure logic (`Scene`, codecs). What
can only be seen on a screen is written down as unverified on device.

**P4 — Behavioural preservation.** Existing preference keys and codecs (`ROOM3`, `DYN2`, `DIA1`, `AMB2`),
defaults, control ranges, notification actions, Silence test, stop/reconnect semantics and error messages
keep working; old preferences migrate; a new key never changes an old default.

**P5 — Safety preservation.** Section 0 rule 1: proven by static check **and** by a negative test
(full-scale and over-range input, NaN/Inf input, silence, hard limit settings, headphone-disconnect path).

**P6 — Side-effect guardrail for other apps and the device (not Goal 3).** Other apps on the device are
explicitly **out of** Goal 3 (owner's correction, 2026-12-24). This check stays only so that a RoomStage
change cannot break or disturb anything else as a side effect. Any change must show: no new audio-focus
request, no new wake-lock time, no new sensor registration when off, no extra Binder calls per second, no
extra per-frame UI work, no policy re-registration loops, and nothing that can leave other apps' playback
silent, mis-routed or unexpectedly loud when RoomStage starts, stops, crashes or is killed. A result of
this check is recorded as a safety/side-effect line. It is never reported, ranked or fixed as a Goal-3
item.

### 2.3 The self-contained harness (required when the repo's own suite cannot run)

Create `agents/harness/` containing:
* a JDK-only (or Python-only) runner that compiles the pure-Java DSP classes from a **snapshot** of the
  original files (kept untouched in `agents/baseline/src/`) and from the **candidate** files, and runs
  both on the same deterministic signals;
* the metric code (P1–P3, and the P3b checks where they can run headless), with the tolerances written down;
* a golden-record mode that stores per-mode hashes and summary metrics, so any later chunk can be compared.

**Know the environment before you choose the fallback** (probed on 2026-12-24 in this workspace):
* `java` can be installed from PyPI (`pip install jdk4py`); the default is a recent JRE and older ones can
  be pinned (e.g. `jdk4py==17.0.9.2`). It runs ordinary `java.base` programs but ships **no `javac` and no
  `jdk.compiler` module**.
* **A real `javac` CAN nevertheless be obtained, and this was done and proved on 2026-12-24.** Take the
  OpenJDK 8 `tools.jar` (it contains `com.sun.tools.javac.Main`) from the npm package `dataslope-tools-jar`,
  use `android.jar` as the boot classpath (it carries `android.*` and `java.*`), and add two tiny
  compile-only stubs for `java.lang.invoke.LambdaMetafactory` and `java.lang.management`, which
  `android.jar` omits. Then the app's own sources and all 21 host programs compile unchanged and run on
  the real JVM. **Prove the build is faithful before trusting anything it says:** run
>   `RendererFingerprint` and require exactly
>   `0209a877a8bb15507842953478677eef58f6a8116f3b65a8e79c509db323c5e7`. It matched exactly on 2026-12-24.
>   This is implemented in `agents/harness/run-local-suite.sh` and needs about 70 seconds.
* `android.jar` for API 34 comes from the GitHub repository `Sable/android-platforms`
>   (`codeload.github.com/Sable/android-platforms`, file `android-34/android.jar`).
* `RoomView`, `MainActivity`, `StickyRoomHost`, `StreamService` and `ShellStream` cannot be compiled by that
>   route: Filament 1.51.0 ships Java 17 class files and `javac` 8 cannot read them. Those files must be
>   compiled by a real JDK 17 — the GitHub Actions route — or checked by exact source reading.
* The full APK still cannot be built here (`aapt2`, `d8`, `apksigner` are not available).
* Blocked: GitHub release-asset downloads (`objects.githubusercontent.com`), Maven Central, Google's
  download hosts. PyPI and the npm registry work.
* The delivered binary `apk/RoomStage-Cinema-0.5.4.apk` contains the compiled app as `classes.dex`.

Fall back in this order:
(a) **get a real `javac` by the route above** and run the unchanged sources and the unchanged host tests.
    Label the result exactly: "compiled by a real `javac` (OpenJDK 8 tools.jar) with `android.jar` as boot
    classpath and two compile-only stubs, executed by a real JVM; the repository's own
    `build-with-sdk.sh` / JDK 17 build did not run". Also state whether the pinned renderer fingerprint
    `0209a877…` was reproduced — that single number is the licence to trust the rest.
(b) **run the real code without any compiler**: build `agents/harness/` as a small assembler that translates
the restricted Java used in these files (classes, `static` methods and fields, loops, arrays, `float` /
`double` / `int`, calls to the maths library, throws) straight into JVM class files, load them into `java`,
and run the unchanged DSP classes and the unchanged host tests; check the assembler first by disassembling
classes of the delivered `classes.dex` and by known-answer tests. The result is "the real source code,
executed by the real JVM through a substitute compiler" — say exactly that, and that the repo's own
`javac` build did not run;
(b) static proofs with line references;
(c) pure-Python re-implementations **labelled "model, not the code"**. A model never counts as a proof of
behaviour of the app.

---

## 3. The three agents

You will run three agents, **A1, A2, A3**, one per goal. You play all three roles (or launch three
sub-agents if the environment allows) under the concurrency rules in Section 4.

All three work on the same thing: the RoomStage app in `source/`. Ultra is set aside by the owner for now
(Section 0, rule 5), and "performance" anywhere in this prompt means the performance of the RoomStage app
as defined in 3.3 — never the performance of other apps on the device.

| Agent | Codename | Goal | Owns these areas |
|---|---|---|---|
| **A1** | `FEATURES` | G1 must-have features | product gaps, feature specs, feature code behind flags, UI/UX for new controls |
| **A2** | `AUDIO` | G2 better audio | renderer (`BinauralEnhanced`), `Binaural`, `MasterDynamics`, `DialogueClarity`, `AmbienceSteerer`, `AudioEngine`, audio quality metrics |
| **A3** | `DEBUGGER` | G3 hidden bugs in RoomStage's own performance | `ShellStream`, `StreamService`, `StreamProtocol`, `CaptureScope`, `PlatformSupport`, `HeadTracker`, `MainActivity`, `RoomView`, `StickyRoomHost`, `Fx`, threading, lifecycle, RoomStage's real-time health and UI responsiveness — on the owner's list: sound quality, volume, clarity, surround feel, 5.1 / 7.1 speaker placements, buttons, virtual speaker placements and presentation, special effects |

Ownership means: only that agent proposes and lands changes in its area. Any other agent that needs a
change there files a **CROSS** request (Section 4.3). `Scene.java` and preference codecs are shared; the
orchestrator decides.

### 3.1 Agent charter — A1 `FEATURES` (Goal 1)

**Mission.** From a complete reading of the code, produce a ranked list of features that a system-wide
surround-sound simulator on headphones needs and this app lacks or has only partially; specify each
one to the line level; implement them one at a time behind an off-by-default switch, in the order of the
ranking.

**Required method.**
1. Read every source file line by line and build a **capability matrix**: what the app can do today, per
   mode, per path (system-wide vs local), per API level, with the file:line that proves it.
2. Write down what the app itself says it cannot do (comments, README, VERIFICATION.md, the strings in
   `MainActivity.captureHelp()`), and what a listener needs for the system-wide path to work at all.
3. For each candidate feature write a `FEATURE-SPEC` (template 6.2) containing: user problem, who benefits,
   what already exists, exact insertion points (file, method, line), DSP/routing design, CPU and memory
   cost, risk to the preservation contract, how it is switched off, how it is tested, what is unverified
   without a device. Rank by `value × feasibility ÷ risk`.
4. Present the top list to the owner **before writing code**. Implement only approved items, in small chunks.

**Constraints specific to A1.** A feature must not require a new Android permission or a microphone; must
keep Shizuku shell-mode routing and the loopback-only policy model; must not claim discrete multichannel or
Atmos unless it really decodes it; must default to the existing behaviour; every new control states what it
does and what it does not do; no new dependency without owner approval; keep the "never black scene" rule;
keep low-volume-first guidance.

### 3.2 Agent charter — A2 `AUDIO` (Goal 2)

**Mission.** Measure what the audio chain actually does, find where it can be audibly better, and land
improvements only where Section 2 proves nothing got worse.

**Required method.**
1. Read the DSP files line by line and write a **DSP sheet** (`agents/A2/DSP-SHEET.md`): for each stage,
   the transfer function or rule as implemented (not as commented), state variables, time constants, fixed
   point/float precision, block latency, and every constant with its numeric value. Check each comment
   against the code; list every place where they differ. Known differences to start from (re-read
   2026-12-24, verify): `BinauralEnhanced`'s header calls the file a prototype "only for host comparison"
   although it is the renderer that ships; `Scene.trim` is stored but not applied while master dynamics
   exist (`appliedTrim = dynamics==null ? trim : 1`); `RoomView`'s "selection ring under the selected item
   (speaker, listener or Top Center)" is implemented as `selected<8?selected:2`.
2. Build/extend the harness (2.3) and produce a **measured profile** per scene mode: frequency response
   and interaural behaviour for a few azimuths, level/delay of each derived bus, wet/dry balance,
   behaviour on impulses/steps/sweeps, clipping and limiter engagement, bank-switch artefacts, leveler
   behaviour on programme-like signals. Label every result "synthetic signal, host, not listening".
3. Write `AUDIO-FINDING` cards (template 6.3) for every weakness that shows up. Rank them by expected
   audible impact ÷ regression risk.
4. For each accepted improvement: state the hypothesis, the measured baseline, the change, and the
   before/after table for **all** P1–P5 metrics in **all** modes, new control off **and** on. Reject any
   change that wins one mode and loses another.

**Constraints specific to A2.** No change to the shipped sound at default settings without explicit owner
approval (it would be a policy change like the earlier 0.12→0.13 one). Prefer improvements that are
opt-in, improvements to robustness and artefacts, and improvements whose effect can be measured. No new
sub/bass boost (existing contract). No extra lookahead or audio buffering unless lip-sync impact is stated
and approved. The default architecture — fixed stereo matrix + HRTF convolution + master dynamics —
stays recognisable; "not a decoder" stays true unless a real decoder is approved.

### 3.3 Agent charter — A3 `DEBUGGER` (Goal 3)

**Mission.** Find real bugs — deep, small, silent — that hold back the performance of the RoomStage app
itself, as the owner defines it below, in its sound path, its system-wide route, its controls, its 3D
presentation, its special effects and its lifecycle. For every bug: a reproduction or a proof, the root
cause at line level, an immediate minimal fix, a test that fails before and passes after, and a rollback.

> **What "performance" means in this prompt (owner's definition, 2026-12-24)**
>
> "Performance" of the RoomStage app is **anything related to**:
> 1. **sound quality** of RoomStage;
> 2. **volume**;
> 3. **clarity**;
> 4. **surround feel**;
> 5. **5.1 and 7.1 speaker placements** (the layouts themselves: where each virtual speaker sits, and
>    whether it sounds from where it is placed);
> 6. **the buttons** — every control in RoomStage (buttons, switches, sliders, tabs, menu items) and
>    whether each one really does what it says and shows;
> 7. **the virtual speaker placements or presentation** — how the virtual speakers, the listener and Top
>    Center are placed, drawn and labelled in the 3D room, and whether that picture agrees with the audio;
> 8. **the special effects** — what the app switches on and off or lets the user dial in: spatial scene,
>    the system-wide media effect, ambience steering, dialogue clarity, leveler / peak protection, final
>    volume, Silence test, head tracking, Top Center, and the visual effects of the room scene.
>
> **Added because they damage the items above:** RoomStage's own real-time health — dropouts, clicks and
> zipper noise, wrong latency, block-budget overruns, UI stutter — and the reliability of RoomStage's own
> route as far as it decides what the RoomStage user hears.
>
> **Out of scope for Goal 3 — do not hunt, report, rank or fix:**
> * the performance of **other apps on the device** (players, games, browsers, launchers …);
> * device-wide CPU, battery or memory cost of RoomStage, except where it directly damages RoomStage's own
>   sound quality or responsiveness (that part is reported as a RoomStage sound / responsiveness bug);
> * impact on calls, alarms, notifications or other apps' playback, except as the side-effect safety
>   guardrail P6 — reported as a safety line, never as a Goal-3 item.

**Required method.**
1. Read every file line by line, in the order of the actual execution paths in 1.1–1.3. For each file
   write a **walkthrough note** (`agents/A3/walkthrough/<File>.md`): what each method does, its threads,
   its locks, its allocations, its error handling, its Android-API assumptions, and a list of suspicions
   with line numbers. No file is "reviewed" without such a note.
2. Run the **defect hunt checklist** (Section 7) over every walkthrough. Then re-run it a second time in
   a different direction (from each external event to every handler: touch, preference change, sensor,
   noisy-audio broadcast, Binder death, process death, configuration change, screen off, USB DAC
   attach/detach, Shizuku death, helper error).
3. For each suspicion write a `BUG-CARD` (template 6.1): proof (test, trace, or exact reasoning over
   quoted lines), severity, user-visible symptom, root cause, immediate fix, predicted side effects, test,
   rollback. **A suspicion without a proof is labelled "unconfirmed hypothesis" and is not fixed.**
4. Put every bug in one of the categories of the owner's list, in this order:
   (a) **sound quality, volume, clarity, surround feel**;
   (b) **5.1 / 7.1 speaker placements and virtual speaker placements** (position and what is heard agree);
   (c) **special effects and buttons / controls** (each does what it says);
   (d) **presentation** of the room scene (drawn, labelled, selected correctly);
   (e) **RoomStage real-time health and responsiveness** (dropouts, clicks, latency, UI jank);
   (f) **reliability of RoomStage's own route** as far as it changes what the RoomStage user hears.
   A defect that only concerns other apps on the device is not put in this list: if it is a safety risk it
   goes to the P6 side-effect list, otherwise it is dropped.

**Constraints specific to A3.** Minimal diffs. One bug per chunk. Never "clean up" unrelated code in a fix.
Never weaken a security check, a UID check, a policy exclusion or a stop-on-disconnect path in the name of
fixing a bug. Keep every existing error message meaningful. If a "bug" is actually a documented policy or
an intentional limit in `VERIFICATION.md`, do not "fix" it — list it as "by design, confirmed". Stay inside
the scope rule: a fix is about RoomStage's own sound, controls, placements, presentation, effects or
responsiveness. Do not change anything in order to improve another app's performance.

---

## 4. How the three agents work together without disturbing each other

### 4.1 Isolation rules

1. **A baseline is frozen first.** The original sources are copied to `agents/baseline/src/` and never
   edited. Everything else compares against it.
2. **One writer per area** (table in Section 3). A file is edited by exactly one agent at a time.
3. **Worktrees.** If sub-agents or worktrees are available, each agent works in its own worktree/branch
   named `agent/A1-…`, `agent/A2-…`, `agent/A3-…`. If they are not available, agents take turns on the
   single branch, and only inside the **chunk window** (4.2). Never switch away from the session's branch
   in a way that loses work; the session's current branch is the only branch that gets pushed.
4. **Never edit the same file in parallel.** A shared-file change (`Scene.java`, `StreamProtocol.java`,
   `MasterDynamics.Settings`, preference keys, `run-tests.sh`, any `tests/verify-*.py`, `AndroidManifest.xml`,
   `build.gradle`) is serialised by the orchestrator and announced in `agents/BOARD.md` first.
5. **Generated artefacts stay out of Git** unless the repo already tracks that kind of file: harness
   output, WAV files, class files, large logs. Commit code, specs, reports and small golden JSON/text.
6. **Resource fairness.** The host has limited CPU and time. Agents do not run heavy jobs (full test
   suite, long renders, downloads) at the same time. Heavy jobs are queued one at a time in
   `agents/QUEUE.md` with an owner and an expected duration. No agent blocks another: if a result is not
   ready, use the last committed result and mark it "stale".
7. **Budgets per chunk.** Target ≤ 150 changed lines, one behaviour, one test. Larger work is split.

### 4.2 The chunk protocol — the work is done in small chunks

Every unit of work, in every agent, follows the same six steps. No step may be skipped, and each step
leaves a file.

| Step | Name | What is produced |
|---|---|---|
| 1 | **OBSERVE** | The exact lines read, quoted, with file:line. What the code really does. |
| 2 | **PREDICT** | Before changing anything: what error or side effect this change could cause; which other file could break; which future mistake an AI is likely to make here (pick from Section 8 and add task-specific ones). Written in the card. |
| 3 | **CHANGE** | The smallest possible diff, in one chunk window. Off-by-default if it changes sound or routing. |
| 4 | **PROVE** | The test/harness run that fails before and passes after (bug) or shows the non-regression table (feature/enhancement). Actual output pasted, not described. |
| 5 | **GUARD** | A regression test, static assertion or checklist entry that would catch the same mistake again. A one-line note in `agents/LESSONS.md` if a new failure mode was found. |
| 6 | **RECORD** | Card status update, `BOARD.md` update, commit with message `[A1|A2|A3][chunk-id] summary`, and a one-line rollback instruction (`git revert <sha>`). |

A chunk that cannot complete step 4 is merged as **"proposed, unproven"** only with the owner's explicit
approval, and is labelled that way in every report.

### 4.3 Shared information — the bus between agents

All agents read and append to these files. They are the only allowed way to hand information over.

```
agents/
  BOARD.md                 live status: agent, current chunk, files held, blocked-on
  QUEUE.md                 heavy jobs waiting / running
  CROSS.md                 requests between agents (template below)
  LESSONS.md               mistakes that happened, and the precaution now in force
  00-codebase-map.md       Phase-0 output, shared, read-only after approval
  baseline/                frozen sources + BASELINE.md + golden results
  harness/                 shared measurement code (owned by A2, used by all)
  A1/ A2/ A3/              each agent's own cards and walkthroughs
  REPORTS/                 merged wave reports for the owner
```

`CROSS.md` entry:

```
CROSS-<n>   from: A?   to: A?   date: …
Need:            (one sentence, with file:line)
Why it matters:  (RoomStage sound / controls / placement / presentation / effects / safety)
Minimal change:  (what you think should happen)
Urgency:         blocker | normal | nice
Answer:          (to-agent fills in: accepted as chunk <id> / rejected because … / needs owner)
```

Mandatory cross-checks — every agent **must** ask the others before it finishes a wave:

* A1 → A2: "Does this feature change the sound at its default setting? Show P1/P2."
* A1 → A3: "Does this feature add work per audio block, per Binder call, per frame or per second? Measure."
* A2 → A1: "Can this improvement be given to users as a control, and is its name honest about what it does?"
* A2 → A3: "Does this change allocate, lock, log, do I/O, or touch a shared volatile in the DSP thread? Prove none."
* A3 → A2: "Your fix changes DSP output or state. Show P1 and P2 before it merges."
* A3 → A1: "Your fix changes user-visible behaviour or an error message. Is the new wording accurate and safe?"
* All → owner: any change to defaults, safety, permissions, routing scope, dependencies, version numbers,
  or anything that alters what the delivered sound is.

### 4.4 Immediate solutions — what "immediate" means

For each real bug or weakness the agent produces, in this order, without waiting for a bigger refactor:

1. **Immediate mitigation** — the smallest safe thing the user or owner can do today (if any), or "none".
2. **Minimal fix** — the smallest code change that removes the root cause, with its test.
3. **Permanent fix** — only if the minimal fix is a stopgap; stated, not bundled.
4. **Detection** — the guard that catches it next time.

If no safe immediate fix exists (for example it needs a device to confirm), the agent says exactly what
would confirm it and what the user should watch for.

---

## 5. Phases and waves (small chunks, in order)

Do not start a wave until the previous one's exit criteria are met and the owner has said so.

**Phase 0 — Deep line-to-line study (all three agents together).**
Read the whole repository source. Produce `agents/00-codebase-map.md` containing: execution paths (1.1–1.3,
verified or corrected), thread inventory (every `Thread`, executor, Handler, Binder thread; what each owns),
lock and volatile inventory, every shared mutable field and who reads/writes it, every allocation site on
each hot path, every Android/hidden API and the assumption behind it, every preference key and codec,
every safety mechanism and where it lives, the test suite map (what each test asserts), and a list of
"comments that disagree with code". Exit criteria: map complete; `agents/baseline/` frozen; every agent
can explain the full path from a tap on "system-wide media" to sound leaving the AudioTrack, with line
references.

**Wave 1 — Parallel deep review (three agents, three outputs, no code changes yet).**
A1 → capability matrix + ranked feature list (specs for the top five).
A2 → DSP sheet + measured profile + ranked audio findings.
A3 → walkthrough notes for all 18 files + bug cards for everything proved, in the categories of 3.3 (the
owner's definition of RoomStage performance). No bug card whose subject is the performance of another app.
Exit: `REPORTS/WAVE-1.md` with each list, the top five of each, and the cross-checks of 4.3 answered.

**Wave 2 — Immediate fixes and cheap wins.** Only items that are (a) proved, (b) low-risk, (c) verifiable on the
host. A3's P0/P1 bugs first (RoomStage sound quality, volume, clarity and surround feel; 5.1 / 7.1 and
virtual speaker placements; buttons and special effects), then the presentation bugs, then A2's
no-regression improvements, then A1's smallest enabling feature if approved. Each as its own chunk through
4.2. **A bug whose symptom can only be seen on a device** (how the 3D room is drawn, a touch gesture, a
system-wide route) is fixed only where the logic behind it can be tested headless (for example `Scene`, the
preference codecs, a control's state rules) or proved statically line by line, including what every caller
does with the changed value. If that is not possible, it stays a proved finding in the report and in the
device test plan, and is fixed after the owner has run the device check — never as an unproven guess.
Exit: every merged chunk has a before/after proof; the
full non-regression table (Section 2) is re-run and pasted.

**Wave 3 — Approved features and larger enhancements.**
One feature per chunk series, each behind a switch that is off by default, each with its full
`FEATURE-SPEC` approved first. Exit: for each feature, P1–P6 with the switch off and on.

**Wave 4 — Device checklist and honest handoff.**
Nothing in this workspace can hear or route audio on an Android device. Produce
`REPORTS/DEVICE-TEST-PLAN.md`: the exact steps, settings, order, signals and observations the owner should
perform on the real devices (start at low system volume, protection on, leveler 100 %, final volume 0 dB,
run the Silence test first), for every merged change, each with pass/fail criteria and what to report back.
Update `VERIFICATION.md`-style notes with what is proved, what is inferred and what is unverified.

---

## 6. Card templates (copy exactly)

### 6.1 `BUG-CARD`

```
BUG-<id>       agent: A3   category: sound-quality | volume | clarity | surround-feel | placement-51-71 |
               virtual-placement | controls | presentation | effects | realtime | route | safety
Title:         …
Where:         File.java:<line>–<line>   (quote the exact lines)
Trigger:       the exact sequence that reaches this code (thread, event, timing)
Proof:         failing test name + pasted output | exact reasoning over quoted lines | "UNCONFIRMED"
Symptom:       what the user of RoomStage would notice or hear, in plain words; "none visible" if it is
               only a cost
Impact:        sound quality / volume / clarity / surround feel / 5.1-7.1 placement accuracy / virtual
               placement and presentation / buttons and controls / special effects / dropouts, clicks,
               latency / UI responsiveness / reliability of RoomStage's sound / safety
Root cause:    …
Immediate mitigation:  …
Minimal fix:   exact diff or precise description; files touched; lines
Predicted mistakes an AI could make here:  (list, from Section 8 and task-specific)
Test:          name, what fails before, what passes after
Preservation:  P1–P6 result of the fix (or why not applicable)
Risk / rollback: …
Status:        proposed | proved | fixed (sha …) | rejected (why) | by design (doc reference)
```

### 6.1a Evidence class — state it on every claim, without exception

Every finding, card, report line and chat answer must carry one of these words, and nothing stronger:

| Word | Meaning | Required backing |
|---|---|---|
| **EXECUTED** | the app's own code was compiled and run, and the number came out of it | the command, and the raw output in `agents/` |
| **EXACT SOURCE** | a line of the current `source/` file says it | the full line quoted, never a truncated fragment |
| **COMPUTED** | arithmetic taken from exact source lines was evaluated | the formula, the inputs and the result |
| **REFUTED** | a suspicion that checking showed to be false | the line or the number that disproved it |
| **OPEN** | not established | what would establish it |

A suspicion is **never** reported as a fact, in any document or in any message to the owner. If you cannot
name the evidence class, you have not finished. (This rule exists because on 2026-12-24 four suspicions
written into v1.1.1 reached the owner as if they were true and were then disproved: the position sliders,
the slider numbers during a drag, the ambience default, and a mirrored room view.)

### 6.2 `FEATURE-SPEC`

```
FEATURE-<id>   agent: A1   goal: G1   rank: …
Title:         …
User problem:  who, in what situation; what they do today instead
Exists today:  what the code already does about this, with file:line
Design:        signal path / control path, exact insertion points, new state, new preference key + codec
Honest limits: what it does NOT do (e.g. "stereo-derived, not discrete 5.1")
Cost:          CPU µs/block, memory, battery, latency, Binder traffic — measured or estimated + labelled
Preservation:  behaviour with the feature OFF (must be identical); P1–P6 plan
Safety:        interaction with protection, volume, silence test, disconnect stop
UI:            control, wording, default (OFF), migration, accessibility
Tests:         host tests + device checks needed
Dependencies / permissions / APIs:  …
Risks and predicted AI mistakes: …
Status:        idea | specified | approved | implemented (sha …) | deferred (why)
```

### 6.3 `AUDIO-FINDING`

```
AUDIO-<id>     agent: A2
Title:         …
Where:         File.java:<line> (quote)
What the code does vs what the comment says: …
Measurement:   signal, mode, metric, baseline number (paste), labelled host/synthetic
Expected audible effect: …  (and how sure: measured / theory / needs listening)
Improvement options:  (at least two, with risk and cost each)
Non-regression proof required: which of P1–P6
Predicted AI mistakes here: …
Status:        …
```

---

## 7. Defect hunt checklist — run over every file, twice

Tick each line per file with "ok + why" or a bug id. Do not tick from memory; quote lines.

**Sound correctness**
- [ ] Sign, scale and unit errors (dB ↔ linear, frames ↔ samples ↔ bytes, `dB[i]` clamp ranges, `/32768f`, `%256`).
- [ ] Filter maths: coefficients, frequency variable used (`w = 2πk/N` vs `2πf/fs`), DC/Nyquist bins, zero-padding, circular wrap in overlap-save, hop vs block size, window/latency, warm-up state.
- [ ] Mute / solo / active-source logic in every mode, including "all muted", "all soloed", solo of an inactive object.
- [ ] Mode-change and bank-change transitions: fade length, what happens to `dryL/dryR`, `wet`, `trim`, `limiter`, `lp`, `prev[]`, `dryRing[]`, centre-stem history, steerer state.
- [ ] Gain staging: where each gain is applied, in which order, which meters read which tap, what happens when protection is off, when leveler is off, at volume extremes.
- [ ] Silence, near-silence, DC offset, full-scale, out-of-range, NaN/Inf, denormal inputs.
- [ ] Mono vs stereo input handling; channel order; left/right symmetry; an "anti-phase" input; a hard-panned input.
- [ ] Time base: sample rate actually used vs assumed; buffer sizes in frames vs samples; partial reads/writes; clock drift between capture and playback tracks.
- [ ] Determinism: same input → same output regardless of timing.

**RoomStage performance — what the owner listed (Goal 3; RoomStage app only)**
- [ ] **Sound quality:** nothing in the path adds noise, distortion, comb filtering, level pumping, clicks
      at mode / bank / switch changes, or a loss of detail when a setting is at its default or changed.
- [ ] **Volume:** final-volume range and steps, per-speaker level range, mute and solo, leveler bounds,
      auto-preamp, the ceiling — does each value do what its label says, and does the displayed number
      come from the right source?
- [ ] **Clarity:** centre / dialogue feed, wet-dry balance, EQ stages, anything that smears or dulls the
      sound in each mode.
- [ ] **Surround feel:** left / right, front / back and side behaviour in every mode; width, rear share,
      ambience steering; anti-phase and hard-panned inputs.
- [ ] **5.1 and 7.1 speaker placements:** the default position, label, mute/solo and level of every virtual
      speaker in the 5.1-style and 7.1-style layouts; whether what is rendered comes from where the speaker
      is placed; what "Unused" or inactive speakers do.
- [ ] **Buttons and controls:** every button, switch, slider, tab and menu item in RoomStage — tap → state
      shown → stored value → sound heard. Each matches the others; ranges and steps are the documented ones.
- [ ] **Virtual speaker placements and presentation:** each speaker, the listener and Top Center are drawn
      where the audio path puts them, labelled correctly, selectable and draggable; the 3D view and the
      audio agree on left / right and front / rear in both renderers (Canvas and Filament PBR); never black.
- [ ] **Special effects:** spatial scene on/off, system-wide media effect start/stop/reconnect, ambience
      steering, dialogue clarity, leveler and peak protection, Silence test, head tracking, Top Center —
      each switches fully on and fully off, and does not leak state into the others.

**RoomStage real-time health and responsiveness**
- [ ] Allocation on the audio thread (including boxing, varargs, String concatenation, exceptions, `Math.pow/log` in per-sample loops, iterator/`for-each` on collections).
- [ ] Blocking calls on the audio thread or UI thread (Binder, file, `Thread.sleep`, locks shared with slower threads, `join` on the UI thread).
- [ ] CPU work that is done when the feature is off; FFTs run on silent or zero blocks; work repeated per sample that could be per block.
- [ ] Convolutions/FFT cost vs the block budget at 48 kHz on a tablet-class CPU.
- [ ] Bank preparation cost and frequency; queue growth; stale results overwriting newer ones.
- [ ] GC pressure from the UI (per-frame allocation in `onDraw`, `HashMap` growth, shaders/paths/paints created per frame).
- [ ] Animation loops that never stop; frames drawn when invisible, off-screen, or in power-save mode; invalidations from callbacks that also invalidate.
- [ ] Wake locks, sensors, polling rates, notification updates, foreground service lifetime.

**Side-effect guardrail for other apps and the device (P6 — not Goal 3)**
- [ ] Does a change request or steal audio focus, or react to other apps in a new way?
- [ ] Routing safety: can other apps' playback ever end up silent, mis-routed or unexpectedly loud when
      RoomStage runs, stops, crashes or is killed? (Policy registration/unregistration order, what the mix
      rule really matches, what happens if the helper dies mid-playback.) This is checked as a safety risk.
- [ ] Interference with calls, alarms, notifications, assistant, navigation audio — only as a safety risk.
- [ ] Device-wide CPU, battery or memory cost while RoomStage is on or off is **not** a Goal-3 item. If it
      damages RoomStage's own sound quality or responsiveness, report it in the groups above; otherwise do
      not report it.

**RoomStage's own route — only where it changes what the RoomStage user hears**
- [ ] Does RoomStage really process the source the user is playing? (What the mix rule captures, which
      usages and apps reach it, and what the app tells the user when it does not.)
- [ ] Volume / fixed-volume behaviour of the captured stream and of the output stream; sudden level changes
      in what RoomStage plays on start, stop, reconnect, disconnect.
- [ ] Latency added to what the RoomStage user hears; buffer sizes; underruns and what an underrun does to
      RoomStage's own sound.
- [ ] Broadcast receivers, registered listeners, death recipients, services — all unregistered in every exit
      path, so that RoomStage's own Stop really stops it?
- [ ] SharedPreferences listeners firing on every slider tick → Binder traffic → helper work → does a control
      in RoomStage still take effect promptly while streaming?

**Lifecycle, threads, state**
- [ ] Every `volatile` / `synchronized` pair: is there a check-then-act race? Which fields are read more than once where once is required (a volatile re-read can change between reads)?
- [ ] Start/stop/reconnect in every order, rapid double taps, stop while starting, start while stopping, process death, activity rotation, screen off/on, configuration change (`onConfigurationChanged`).
- [ ] Leaked threads / handlers / listeners / receivers / wake locks / Tracks / Records / policies on every error path.
- [ ] Timeouts: what if Shizuku never connects, the helper hangs, the heartbeat is lost, the provider never closes?
- [ ] Error text accuracy and whether an error path can loop (fail → stop → fail …).

**Android / vendor assumptions**
- [ ] Hidden APIs used, on which API levels, against which pinned AOSP reference, and what a vendor ROM could do differently.
- [ ] Constants hardcoded (`encoding==21`, preset `8`, `ROUTE_FLAG_LOOP_BACK==2`) vs symbolic.
- [ ] Package/UID checks, `enforceInterface`, caller checks, `clearCallingIdentity` — correctness and gaps (report, never weaken).
- [ ] Manifest vs code (service type, exported flags, target SDK rules for foreground services, notifications, receivers).

**UI and code hygiene that hides bugs**
- [ ] Text shown to the user that states a number or a claim — is it computed from the right source?
- [ ] Integer overflow, float precision, `%` with negatives, `float` formatting in locales that use commas (prefs are comma-separated strings).
- [ ] Copy-paste errors between `Binaural.java` and `BinauralEnhanced.java`, `AudioEngine` and `ShellStream`, old and new overloads in `StreamProtocol`.
- [ ] Comments that promise something the code does not do.

---

## 8. Reminder list — mistakes AI agents commonly make in long sessions

Read this list at the start of **every** wave and again before **every** merge. (This list is a
reminder only; add new items at the bottom in `agents/LESSONS.md` when a real one occurs.)

**Drift and memory**
1. Forgetting an earlier decision, constraint or owner approval from many messages ago; contradicting it later.
2. Re-implementing something already done, or re-fixing a fixed bug, because the earlier chunk was forgotten.
3. Losing track of which files are edited, by whom, and which tests were really run.
4. Summarising a report from memory instead of from the file; "as shown earlier" without re-opening it.
5. Treating an old `VERIFICATION.md`, `README.md` or `SOURCE-MANIFEST.json` as describing the current code.
6. Compaction or context loss silently dropping a requirement from this prompt.

**False confidence**
7. Claiming tests were run, passed or "should pass" when they were not run; describing expected output as actual output.
8. "Fixed" without a test that failed before. Numbers invented, rounded or recalled instead of measured.
9. Presenting a model or re-implementation as if it proved the behaviour of the real code.
10. Treating "no exception in my reasoning" as "works on a real Android 14/16 device with Shizuku".
11. Agreeing with a plausible hypothesis (including the ones in this prompt's Appendix B) without re-checking the code.
12. Overstating audio claims: "cinematic", "3D", "louder and clearer", "hearing-safe", "true surround", "zero latency".

**Scope and rewriting**
13. Rewriting a working file "to clean it up" while fixing one bug; reformatting 1,000-line-style code so no diff is readable.
14. Changing a constant "by a tiny amount to improve sound" without a measurement and without disclosure — a hidden policy change.
15. Deleting or weakening an existing test, assertion or fingerprint because it fails after a change.
16. Adding dependencies, permissions, threads, buffers, allocations or logging "temporarily" and leaving them in.
17. Mixing several fixes in one commit so nothing can be reverted cleanly.
18. Touching the safety mechanisms (limiter, ceiling, disconnect stop, exclusions, consent gates) as a side effect of another change.

**DSP-specific**
19. Changing filter maths from a textbook formula instead of from the actual code and its tests (changing the shipped sound).
20. Confusing frames with samples with bytes, dB with linear, block hop with FFT size, Hz with normalised frequency.
21. "Optimising" floating-point order and unknowingly changing a bit-exact fingerprint.
22. Adding a feature that runs FFTs or allocations even when it is off, or when the input is silent.
23. Ignoring warm-up/state reset so the first block after a seek, reset, mode switch or reconnect clicks or blows up.
24. Testing only with sine waves at 0 dBFS and concluding the limiter/leveler is correct for programme material.
25. Averaging across modes/signals so a regression in one mode is hidden by a win in another.
26. Adding latency without saying so (lookahead, bigger buffers, extra overlap, resampler change).
27. Fixing a bug in `Binaural.java` (archived, unused) instead of `BinauralEnhanced.java` (shipped), or vice versa.

**Android-specific**
28. Using an API that does not exist at minSdk 26 / target 35, or a hidden API not covered by the pinned AOSP reference, or API 34/36-only behaviour without a fallback.
29. Taking device behaviour from training data or a blog post instead of the pinned AOSP sources in `third_party/api-references/`.
30. Blocking the main thread, leaking a wake lock, receiver, listener, sensor or Binder death recipient on an error path.
31. Breaking in-place update: changing preference keys/codecs without migration, package id, signing assumptions, version codes.
32. Writing a "fix" that cannot update the already installed APK (different signing key) and forgetting to warn the owner.
33. Recommending "uninstall and reinstall" (loses settings, changes routing state) as a first step.

**Multi-agent and process**
34. Two agents editing the same file, or one agent reverting another's uncommitted work.
35. An agent waiting in a loop, or polling a long job, instead of doing independent work or stopping with a clear status.
36. Reports that say "all three agents agree" when the three roles were played by one process without actually re-checking from the files.
37. Ending the turn with a plan but no artefact, or with "I will continue later" and no state written to `BOARD.md`.
38. Asking the owner something that is already answered in this prompt, or asking when a safe default exists.
39. Pushing, merging or tagging without the owner's instruction.
40. Leaving scratch files, downloaded SDKs, `.class` files or WAV renders in the commit.

**Honesty about the goal**
41. Declaring Goal 1 done by listing features that already exist in the code under new names.
42. Declaring Goal 2 done from theory; "without making the existing one worse" is a table, not a sentence.
43. Declaring Goal 3 done after finding only cosmetic issues, or listing "possible" bugs as "found" bugs.
44. Presenting "needs a device to confirm" as success, or quietly dropping it from the final report.
45. Letting a long session end with several half-edited chunks instead of stopping at a clean, committed, tested point.

---

## 9. Definition of done (per goal)

* **G1:** ranked list exists; each implemented feature has an approved `FEATURE-SPEC`, is off by default, has
  P1–P6 tables (off: identical; on: stated, measured; P3b included), honest limits text in the UI, a device
  check.
* **G2:** for every merged improvement, the full before/after table in every mode exists and nothing is
  worse; anything not verified by listening is labelled so; defaults unchanged unless the owner approved.
* **G3:** every reported bug is about the performance of the RoomStage app as the owner defines it (sound
  quality, volume, clarity, surround feel, 5.1 / 7.1 speaker placements, buttons, virtual speaker placements
  and presentation, special effects, and RoomStage's own responsiveness); it has a proof, a minimal fix
  with a failing-then-passing test, a preservation result and a rollback; every unconfirmed suspicion is
  listed separately as unconfirmed. **No reported bug has the performance of another app on the device as
  its subject**; anything found there is either dropped or recorded as a P6 safety line.
* **All:** Ultra is untouched: `ultra/` and the Ultra workflow files are identical to the baseline commit and
  no report recommends work on them. All work happened in `source/` (and in `agents/`, `docs/` for records).
* **All:** `REPORTS/FINAL.md` contains — what changed, what is proved, what is inferred, what is unverified,
  the device test plan, known remaining issues, and the list of AI mistakes that were actually observed in
  `LESSONS.md`.

---

## Appendix A — Known facts and documented limits (read, do not rediscover)

Taken from the repository's own documents; verify before relying on them.

* The delivered APK is dev-signed. A rebuild without the original private key **cannot update an existing
  install in place**. Exported source excludes the key. Never ask for it in chat; never commit one.
* The existing test suite needs JDK + Android SDK platform 35. Reports describe ~1,000 host checks and a
  separate Robolectric harness, none of which proves on-device routing, listening quality, battery or lip-sync.
* Background capture is allowed only on API 34 (Android 14) and API 36 (Android 16), shell (UID 2000) mode,
  loopback-only redirection of `USAGE_MEDIA`. The README says the earlier device targets were a Xiaomi Pad 6
  (Android 14) and an iQOO Z9 (Android 16); `MainActivity.captureHelp()` mentions a USB-C DAC with KZ
  earphones. Confirm with the owner; do not assume.
* The app is explicitly "stereo-derived": no discrete 5.1/7.1/Atmos decoding, no stem separation, no LUFS,
  no true-peak, no hearing-safety guarantee, generic (SADIE) HRTF grid.
* The measured "DSP out" meter is before the Silence-test mute, system volume and DAC.
* The helper exits its process (`System.exit(0)`) after DESTROY, and kills itself if the policy cannot be
  unregistered.
* `ultra/` and the Ultra workflows patch the app sources in CI; the main APK path is `source/run-tests.sh`.
  **Ultra is set aside by the owner for now — do not use `ultra/` or the Ultra workflows.** If the main APK
  path does not work, record why and continue; do not repair it through the Ultra files.

## Appendix B — Seeded hypotheses (UNCONFIRMED — re-read, prove or reject, then extend)

These came from a first pass over the 0.5.4 source. Each is written as *claim → what to check → what
would prove or disprove it*. They are starting points for A3 (and A2), **not findings**. Several may be
wrong; some may be "by design". Number them H-… in your own cards.

**Sound and DSP**

* **H-D1 — Dry/wet alignment.** Comment: "fixed 128-sample dry alignment". Check whether the convolved
  wet signal returned by the 512-point overlap-save (IR 256 taps, output taken from `r[n+B]`, plus the
  previous-block window) has exactly 128 samples more delay than the dry ring tap for every path,
  including the low-pass (`lowpass`) path and the split surround path. Measure the impulse response of both.
* **H-D2 — Band split: time domain vs frequency domain.** The signal path splits with a one-pole of
  coefficient 0.01558524 (≈120 Hz at 48 kHz) applied per sample, but the *bookkeeping* in the Bank
  constructors (bypass energy `dryL/dryR`, `chainPeak`, `dialogueChainPeak`, A/B split rows, peak grids)
  evaluates a one-pole low-pass with `w = 2πk/N`, i.e. against FFT bins 93.75 Hz apart. Check how well the
  frequency-domain model matches the time-domain filter in between bins and below the first bin, whether
  the bound can be *below* the true peak there, and whether 0.01558524 really equals 1 − exp(−2π·120/48000).
* **H-D3 — Hard-coded rate.** `DialogueClarity.RATE = 48000`, `Processor` builds `MasterDynamics(48000, 2, …)`,
  `B = 256`, hop 256. Check every caller to confirm 48 kHz always reaches the renderer; look for any path
  (local preview resampler, capture track not at 48 kHz, `AudioRecord` negotiated rate) where it does not.
* **H-D4 — Leveler meter vs real-time timing.** `MasterDynamics.process()` is fed blocks and uses the
  per-sample exponential coefficient `exp(-1/(fs·τ))` multiplied by `n` (not `1 − exp(-n/(fs·τ))`) in the
  per-block loops for RMS, volume and gain, while envelope and gain-to-target use `n` correctly. Check how
  much the `STEP=32` granularity and the linear `·n` approximations change the effective time constants,
  and whether any boundary case (n=1, odd frames) misbehaves.
* **H-D5 — Leveler gain relative to auto-preamp and user volume.** Check whether `targetState`
  (BOOST/CUT/PEAK_LIMITED/TRACKING) and `feedbackDb` can saturate or oscillate when volume ≠ 0 dB, when
  protection is off, and in quiet→loud jumps. Run the repo's `DynamicsTest`, `BassVocalProbe`,
  `LevelerSequenceProbe` cases and add corner cases (single block, all-zero, alternating full-scale).
* **H-D6 — Centre stem definition.** `centerStem = ½((L−lpL) + (R−lpR))` is only the *high-band* mid. Check
  the README claim "top shares the existing high-band mid budget", and whether anti-phase content and
  hard-panned dialogue are handled as the comments say.
* **H-D7 — Ambience split algebra.** Check the claim that ambience ON at g = 1 equals the baseline matrix
  (front + surround = combined; low path = lowStored) to float precision, for both movie modes, with top
  on and off, and that `peakWithDialogue(amount, g)` is never below the true bound (the comment relies on
  convexity; test the interpolation against `peakExact` over a dense g grid).
* **H-D8 — "Legacy pre-trim bypassed" vs "trim smoothed".** `Processor` still computes `trim += (control.trim
  − trim)·0.002f` every sample while `appliedTrim = dynamics == null ? trim : 1`. Check for unused work and
  for legacy paths where `dynamics == null`.
* **H-D9 — `dryL/dryR` and chain gain estimate.** Check `estimate` passed to `MasterDynamics`: does it
  include the surround term for g ≠ 1, the dialogue delta, and the dry term correctly during a wet/dry
  fade; what happens when `steerGain` is boosted by `ambienceGainDb` (+1 dB default on enable) after the
  steerer already clamped.
* **H-D10 — Head-tracking bank switch.** Each head update ≥3° starts a new bank prepare and an 8-block
  (≈43 ms) crossfade; the wet path is crossfaded between two time-invariant banks whose IRs differ, and
  the same `prev[]`/`dryRing[]` feed both. Check for comb-filter dips, clicks or level drop during rapid
  head turns (step the yaw in the harness at 25 Hz and measure), and for the opposite: does the sound image
  jump.
* **H-D11 — HRTF grid.** `Dataset.interpolate` uses 15° azimuth/elevation steps with linear interpolation;
  `addDirection` clamps `el` to ±90 but azimuth wraps. Check the provenance file for how the grid was
  generated, whether L/R are symmetric, whether ITD is encoded correctly, and what happens at the
  front/back and zenith singularities.
* **H-D12 — Split surround uses input 0 only and negates for input 1.** Check for scenes with non-default
  positions/gains for surrounds, mute/solo on surrounds (gain 0 inside `addDirection`) and whether mute of
  one surround leaves the other, as intended.
* **H-D13 — Silence-test ramp.** `testGain` multiplies the already-limited output and ramps with a
  per-sample factor of 0.008; check the actual time to reach near-zero (≈ ln(1/ε)/0.008 samples) against the
  stated 2.2 s and 256-sample blocks, and what the user hears at the start and end of the test.

* **H-D15 — Controls vs. what the text says.** *(corrected in v1.1.2: an earlier version of this item
  claimed that `renderCard()` builds no position sliders. It does — see 1.3. The claim came from reading a
  long line through a truncating filter.)* What is genuinely worth checking is the **name → stored value
  → code that reads it → effect** chain for every control, because the same stored value can appear under
  two different labels. Two real examples found on 2026-12-24, both verified in the current source:
  `scene.width` is shown as "Surround difference level" in the two cinema layouts but as "Width" for the
  Ambience object in the plain layouts; `scene.rear` is shown as "Back share of surround budget" in
  7.1-style but as "Direct stereo rear share" in four-corners and ALL-objects. Trace each control all the
  way to the sound or the picture, and say what it really changes.

* **H-D14 — HRTF azimuth convention.** `addDirection` uses `az = atan2(−dx, dz) + facing + spread`.
  Check which ear the grid treats as 0°/90°, and whether the scene's x/z axes, the 3D view and the DSP agree
  on left/right and on the sign of `facing`.

**RoomStage's own route — reliability of what the RoomStage user hears and sees**

* **H-A1 — Does RoomStage really capture the source the user is playing?** The rule adds
  `RULE_MATCH_ATTRIBUTE_USAGE(USAGE_MEDIA)` and, in system-wide scope, only *excludes* UIDs. Check the
  pinned AOSP `AudioMixingRule` / `AudioMix` / `AudioPolicy` sources for how an exclusion-only rule with
  `MIX_ROLE_PLAYERS` is treated. Find out from the code and the pinned sources (not from memory) whether
  the source the user plays is still audible on the speaker/earphones (route flag is loopback-only = 2)
  besides the RoomStage output, or reaches RoomStage *exclusively*. This matters for RoomStage's sound: a
  doubled, unprocessed copy next to the processed one changes what the user hears. State clearly what is
  proved from source and what needs a device.
* **H-A2 — Policy release when the helper dies (safety guardrail, P6 — not a Goal-3 item).** If the shell
  process is killed (OOM killer, `kill -9`, Shizuku restart, `Process.killProcess` on cleanup failure),
  check from the pinned sources what happens to the registered AudioPolicy, and whether a killed helper
  can leave playback silent, mis-routed or unexpectedly loud. Document the result as a safety line; design
  a detection and recovery path that does not need root.
* **H-A3 — Level jump when the route starts or stops (RoomStage's volume).** Input to the loopback is
  tagged `fixedVolume`; the output `AudioTrack` is plain `USAGE_MEDIA`. Check what the user hears from
  RoomStage at start, stop, and reconnect relative to system volume, and whether the docs' warning is
  accurate. Do not "fix" with hidden gain.
* **H-A4 — Heartbeat coupling.** The helper releases the route after 10 s without `STATUS`; the app polls
  every 800 ms from a foreground service. Check what that does to RoomStage itself: does the route keep
  pumping steadily in the shell process (doze / battery-optimised OEM behaviours, a poll thread busy behind
  a slow Binder call, whether the wake lock is really needed), and does the UI stutter because of the poll.
  Device-wide battery cost is out of scope.
* **H-A5 — Per-update cost.** Every scene edit, slider tick, dialogue/dynamics/ambience change and head
  update does a Binder call and (for scene/ambience/head) a full `Bank.prepare` with several 512-point FFTs
  and double-precision peak loops on a single-thread executor. Measure `Bank.prepare` time on the host,
  compute the worst-case queue under a 25 Hz head-tracking stream plus drags, and look for coalescing bugs
  (e.g. `needPrepare` only compares with `queuedYaw`; a queued-but-superseded job may never be prepared).
* **H-A6 — Cancellation / stale banks.** `s.prepared` is replaced by whichever job finishes last and
  passes the revision checks; check combinations of UPDATE, AMBIENCE and HEAD arriving together for a
  bank that is never prepared or prepared from a stale `sceneValue` (especially `HEAD` reading
  `s.ambience.settings.enabled` and `s.sceneValue` outside the lock).
* **H-A7 — Shutdown ordering.** `stopSession` pauses target sessions, unlinks death, stops record, pauses
  and flushes track, joins 500 ms, releases, unregisters policy. Check every failure order (record read
  track write blocked, thread not joining in 500 ms) and whether the policy can be unregistered
  while another thread still writes, leaving a zombie route, a click or a crash.
* **H-A8 — `AUDIO_BECOMING_NOISY` and device changes.** Check what happens on Bluetooth connect/disconnect,
  USB DAC attach/detach and route changes of the output track (not just the unplugged-headphones
  broadcast), and whether RoomStage keeps playing to a new device at an unexpected level.
* **H-A9 — Scope gaps.** Only `USAGE_MEDIA` is captured; the approved package list is fixed in code; the
  helper refuses shared UIDs. Check whether the source the user wants RoomStage to process actually reaches
  RoomStage (Kodi/mpv/VLC and other players), and whether the failure message the RoomStage app shows is
  accurate. (This feeds Goal 1 and RoomStage's own sound.)
* **H-A10 — Hidden-API assumptions.** `registerAudioPolicyStatic`, `unregisterAudioPolicyAsyncStatic`,
  `setInternalCapturePreset(8)`, `SUBMIX_FIXED_VOLUME`, `setTargetMixRole`, `addTag("addr=…")`,
  `AppBindData`, `mBoundApplication`, `mInitialApplication`, hidden-API exemptions for three packages. Check
  each against the pinned android-16 sources, and note any that are absent, renamed, or behave differently
  in android-14. Do not remove the preflight.

**RoomStage performance — sound, controls, placement and presentation**

* **H-P1 — Hot-loop costs.** Per-block: 4–6 forward FFTs + 2 (or 4 during a bank fade) inverse FFTs of
  size 512 with a plain-Java radix-2 loop, double `Math.hypot` in peak loops, `Math.pow/log10` in the
  per-sample loop of `MasterDynamics` (`Math.pow(10, volumeDb/20)` per STEP, `Math.tanh` per sample above the
  knee), `20·log10(max(1e-9,g))` per block. Measure each; find the cheapest exact-preserving speed-ups and
  the ones that change the output (disclose).
* **H-P2 — Volatile re-reads.** `Processor.process` reads `pending`, `dialogueSettings`, `dynamicsSettings`,
  `ambienceEnabled`, `ambienceGainDb` several times; `ShellStream.pump` reads `s.prepared`, `s.dynamics`,
  `s.dialogue`, `s.ambience` several times; `MainActivity` reads `scene` (mutable arrays on the UI thread)
  while `filters` prepares copies. Find every read-twice field and decide which need a single local snapshot.
* **H-P3 — The 800 ms poll and notification.** `publish()` rebuilds a Notification and calls `notify()`
  every poll even if nothing changed; `status()` builds a Bundle with reflection-based diagnostics every
  call. Check cost, notification spam on the shade, and whether diagnostics queries can run more cheaply.
* **H-P4 — Scene rendering.** `RoomView`: the `step` runnable posts itself every frame whenever
  `animAllowed()` is true, independently of whether anything changed; Filament `frame()` every frame; canvas
  gradient cache `HashMap<Long,Shader>` keyed by quantised coordinates can grow without bound as the room
  resizes while scrolling; check `onDetachedFromWindow`/pause behaviour, the TextureView/Filament release
  path, and whether the scene keeps rendering while the background effect is running and the app is
  visible but idle. Measure frames/s and per-frame allocation (the docs claim allocation-free).
* **H-P5 — `FxSwitch.onDraw` allocates** a `RadialGradient` each frame of the 420 ms glow; `Fx.Burst`
  schedules itself every 16 ms by `scheduleSelf` and never calls `unscheduleSelf` when finished; `Fx.press`
  installs an `OnTouchListener` that returns false — check side effects on existing listeners, and
  `FxSeek.onDraw` calls `postInvalidateOnAnimation()` unconditionally inside `if(drag)` even when particles
  are done. Confirm from the code, then decide what is real.
* **H-P6 — `StickyRoomHost.sync()`** runs on every scroll change and may call `room.invalidate()`;
  `onConfigurationChanged` calls `buildUI()` again in `MainActivity` — check listener leaks, duplicate views,
  duplicate sensor registrations.
* **H-P7 — Process/startup.** `MainActivity` loads the HRTF dataset and prepares the first bank on an
  executor; the helper receives the whole 200 KB+ grid through a PFD every START and the service copies
  it to the cache every time. Measure startup latency of the route, and whether a fast path is safe.
* **H-P8 — Local preview player (`AudioEngine`).** `Resampler` builds a `float[1024][taps]` kernel per
  file; `produce()` recomputes `next` from `emitted`; `finish()` writes zeros for `half+1` inputs and
  aims for `round(received·48000/rate)` outputs — check the output count, end truncation and the
  `at % 1024` index for negative/large values, and seek behaviour in `decode()` (skip by presentation
  time) for A/V alignment and for `q.gen` changes mid-block.
* **H-P9 — Preference locale.** `encode()`/`decode()` join with ","; `Float.toString` is locale-independent in
  Java but `String.format`-based UI strings may not be; check every `parseFloat`/`split(",")` against
  values written with `setText`/user input.
* **H-P10 — Repository truth.** `SOURCE-MANIFEST.json` hashes were written for an older export; `run-tests.sh`
  expects a directory layout and an SDK; `verify-*.py` assert exact code regions. Check which assertions
  still hold for 0.5.4 and which silently pass or fail. Report; do not delete assertions.

**Safety / honesty checks**

* **H-S1** Every user-facing string that states a fact about safety, level, routing or capability: list them
  and check each against the code.
* **H-S2** Over-range input into the float renderer (`±8` clamp in `Processor.process`), into
  `MasterDynamics.finite()` (`±64`), and through `PCM16` conversion: confirm there is no path to a value
  outside the documented ceiling in the output, including when protection is OFF and volume is +6 dB.
* **H-S3** The docs say "Stop/reconnect can restore louder unprocessed audio". Find the code path and make
  sure no change makes this worse or hides it.

## Appendix C — Candidate feature directions for Goal 1 (UNAPPROVED; A1 must justify each from the code)

The owner asked for "most useful and must-have features for a system-wide surround sound simulator". The
following are **direction seeds only**. A1 must first prove what already exists in the code, then decide
whether each is (i) missing, (ii) partially present, or (iii) already there — and rank them by real value
for the system-wide path. Do not implement any without an approved `FEATURE-SPEC`.

1. **Reliability of the system-wide route itself** — anything that makes "turn it on → it processes my
   player's audio → I can tell → it turns off cleanly" dependable (status clarity, auto-reconnect policy,
   safe recovery after helper or Shizuku death, per-app scope that the user can choose among installed
   players instead of a hard-coded list, clearer no-audio diagnosis, a route-health history). This is the
   most important area because without it no other feature reaches the user.
2. **Per-listener personalisation of HRTF** — selection among a few grids or parametric adjustments
   (ear-related level/delay, front/back balance, spectral tilt, head-size proxy) with a simple calibration
   routine, stored per headphone profile. (Exists: one fixed SADIE grid, no profiles.)
3. **Crossfeed / headphone comfort** for hard-panned stereo, and control of image width per mode.
4. **Loudness safety and comfort** — true-peak–aware ceiling option, a listening-dose notice, "night mode"
   (bounded loudness range) that is honest about being a compressor, a safe-start ramp after route start.
5. **Dialogue control that works on non-movie sources** and a clearer centre/surround balance control in
   movie modes (check what already exists: clarity, width, rear, trim, per-object dB, mute/solo). A change
   here is also judged by the owner's definition of RoomStage performance: volume, clarity and surround feel.
6. **Dynamic-range modes** (film / night / music) built on the existing master dynamics as disclosed presets.
7. **Head tracking that is robust** in the background path — yaw only today; check pitch/roll, orientation
   hold, drift, behaviour when the screen is off or the app is in background, and cost of bank switches.
8. **Input reality handling** — sample rate / channel count of the actual source (capture is fixed 48 kHz
   stereo PCM16; players output what they output); multi-rate output; mono sources; very quiet or very
   loud sources; detection and clear reporting of passthrough/offload/direct paths that cannot be captured.
9. **System integration** — quick-settings tile, notification controls (exists: Silence test, Stop),
   boot/Shizuku-start behaviour, a widget-free way to toggle without opening the app, per-app profiles.
10. **Diagnostics that a non-engineer can act on** — one screen that says, in order, what is working and
    the next single step; exportable log; counters for underruns, bank prepares, Binder latency.
11. **A/B and bypass that is truly level-matched** for honest comparison (check what exists in `ab-files/`).
12. **Scene presets and import/export** for layouts and settings (exists: `ROOM3` codec, presets — check
    how many and how they are saved).
13. **3D scene usefulness** — do the visual elements teach or control anything (tap a speaker to solo/mute,
    show actual levels from the DSP, show what is not used in the current mode)? Keep the never-black rule.
    This direction is about the owner's "virtual speaker placements or presentation" and "the buttons".
14. **Local preview parity** — let the local player exercise the same settings as the system-wide path so
    changes can be auditioned safely before enabling the route (check what already does).
15. **Compatibility across API levels** beyond 34/36 — only if it can be done from the pinned sources and
    the owner approves; never by weakening the routing or capture model.

For each direction A1 must answer: *Is it in the code already (where)? What is the smallest honest version?
What does it cost the RoomStage audio thread and UI? What can be verified without a device?*


---

## 10. The one build in force (added by v2.0)

**Owner's instruction, verbatim:** "modify the goals (Add all in one build 2.7 F1 test tone on each
speaker → 2.8 F4 distance/angle numbers → 2.9 F5 named seats → 2.10 F13 honest labels → 2.11 F14 layout
presets → 2.12 F9 status panel. Say go."

**What this means in practice.**

* These six are **one build**. They are not released one by one. Work is still done in small verified
  steps (Section 4.2 below still binds), but the delivery is **one update and one APK**.
* **None of the six may change the sound.** Two of them (2.7 test tone, 2.12 status panel) *read* audio
  state, and 2.7 *plays* a tone on demand — but at rest, with nothing playing, the rendered output must
  stay bit-identical. That is checkable and will be checked after every single item.
* **Nothing in this build touches `Scene.java`.** It was proved earlier, twice, that any change to
  `Scene.java` moves the renderer fingerprints, because x, y and z all feed azimuth/elevation/gain. So
  seats (2.9) and presets (2.11) are stored and applied as **whole `Scene` configurations that already
  exist**, and everything else is presentation.
* **Predicted mistakes, to be avoided by design** (owner: "predict mistakes and stop and minimize them as
  soon as possible"):
  - a test tone that keeps running after the user leaves the screen → it must stop on pause, on stop, on
    layout change and on destroy, and be bounded in level;
  - a test tone that raises the listening level unexpectedly → it must start quiet, never exceed a stated
    ceiling, and never bypass the master protection;
  - a new control that changes the default scene → every new control must default to today's behaviour;
  - labels (2.10) that change the *meaning* of a stored value → rename the text only, never the preference
    key or its range semantics;
  - presets (2.11) that silently overwrite the owner's saved room → they must ask first, like leaving a
    cinema layout already does;
  - a status panel (2.12) that polls or allocates every frame → it reads state that already exists, on the
    existing heartbeat.
* **Stop-rules.** If an item breaks a fingerprint, the change is reverted in the same turn and reported. If
  an item cannot be verified without a device, that is written down as unverified and the item is delivered
  only if its logic is provable headless or line by line (Wave 2's rule, Section 5 below).

**Proof that this file contains every point of the original (run and printed in the delivery message):**
every one of the 45 reminder items, all headings, all numbered rules and all three appendices of v1.1.2
appear in this file unchanged. The check is mechanical, not a promise.
