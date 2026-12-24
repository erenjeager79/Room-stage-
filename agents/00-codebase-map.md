# 00 — Codebase map of RoomStage Cinema 0.5.4 (Phase 0)

Status: **first version, 2026-12-24; corrected the same day after the code was actually compiled and run.**
Written by the orchestrator after reading the 17 Java files of `source/` (all 2,419 lines were read, in
narrow slices). Produced under the prompt v1.1.1, then corrected under v1.1.2.

> **READ `agents/11-findings-verified.md` FIRST.** That file replaces section 10 below as the working truth.
> Section 10 is a list of *suspicions* written from reading. Four of them were checked and found FALSE —
> see the REFUTED marks below. Never quote section 10 as fact.

How to read the labels used in this file:

| Label | Meaning |
|---|---|
| **[read]** | I read the quoted lines in this session and the statement is what those lines say. |
| **[executed]** | A program was run in this workspace and the statement is its output. Only two kinds of programs were run (section 8): small Python scripts that re-implement `Scene` and `CaptureScope` by hand and compare with the source text, and the part of the repository's static audits that does not need an APK. |
| **[unverified]** | Not executed, not proved. Includes every line about what the app looks like, sounds like or does on a device. |

**What has NOT happened yet** — say this to the owner as it is: no Java compiler ran, no test of the
repository ran, nothing was compiled, nothing was heard, no Android device was used, no APK was built, and
no line of `source/` was changed. Every defect candidate in section 10 is therefore a **suspect** and not a
bug. The prompt says a suspicion without a proof is labelled "unconfirmed" and is not fixed; that is the
state of everything in section 10.

Scope of this map, by the owner's instruction of 2026-12-24 ("leave the ultra for now", "G3 = performance
of room stage app … Not the other apps"): the app in `source/` only. `ultra/` and the Ultra files in
`.github/workflows/` were not read for this map, and no item about the performance of other apps on the
device is listed as a finding (section 6.3 lists them only as safety side effects).

---

## 1. Inventory

Repo commit the map describes: the import commit `c46333d` (this clone's HEAD, branch `arena/627b5a4a-room-stage`). No file under `source/` has been changed by any agent.
(The prompt commit `dee564c` that held the v1.0 prompt is no longer in this clone: the workspace was
re-created on 2026-12-24 at 13:34 and the branch was re-created from `c46333d`. All working files survived;
the commit object did not. Nothing has ever been pushed to GitHub from this workspace.)

### 1.1 Application source (`source/app/src/main/java/in/roomstage/cinema/`) [read]

| File | Lines | Bytes | SHA-256 (first 16 hex) | Role in one line |
|---|---:|---:|---|---|
| `MainActivity.java` | 328 | 78,648 | `b0b07bfc9684083a` | All UI, preferences, dialogs, diagnostics text, Shizuku permission |
| `RoomView.java` | 635 | 59,971 | `0d94bfb7b0db4f1e` | 3D room: always-on Canvas layer + Filament PBR layer, gestures |
| `ShellStream.java` | 161 | 31,452 | `e3373299e4a38e7a` | Shizuku user service running as shell: policy, record, track, pump |
| `BinauralEnhanced.java` | 279 | 23,691 | `88ab686ef7521cd6` | The renderer that ships (derived from archived `Binaural.java`) |
| `AudioEngine.java` | 95 | 16,344 | `4546d429e4fb4e36` | Local preview player (decode, resample, threads) |
| `Binaural.java` | 151 | 15,414 | `c6b38ddd9e69d89b` | Older renderer; `Dataset` (HRTF grid) lives here and is used by the enhanced one |
| `MasterDynamics.java` | 161 | 13,879 | `3f67a5c27d31b909` | Leveler, auto-preamp, final volume, soft knee, limiter, meters |
| `StreamService.java` | 48 | 12,914 | `b8cd185e612ed8d0` | Foreground service, binding, 800 ms poll, notification |
| `AmbienceSteerer.java` | 139 | 8,629 | `6e675ce018721ecf` | Block-rate ambience / centre detector → one surround gain |
| `Fx.java` | 96 | 8,578 | `c840619eeb72f157` | Press, seek-bar and switch glow effects (`Fx`, `FxSeek`, `FxSwitch`) |
| `StickyRoomHost.java` | 100 | 7,364 | `7948c7899fbb5eae` | Keeps the 3D room panel visible while the card below scrolls |
| `Scene.java` | 21 | 5,079 | `7fdb5292093e8e45` | Scene model, ROOM1/2/3 codec, modes, per-object gain |
| `HeadTracker.java` | 90 | 4,466 | `a6bd2719d0c5108c` | Yaw sensor, smoothing, throttling |
| `DialogueClarity.java` | 52 | 3,938 | `b6beff02df2b711e` | Centre-mid EQ, returned as "EQ minus original" |
| `StreamProtocol.java` | 30 | 3,444 | `c4d8f3778f8bf2c8` | Binder codes and parcel marshalling |
| `CaptureScope.java` | 23 | 2,008 | `f9bd7f1758900e17` | Allowed scopes, UID rules, approved-package list |
| `PlatformSupport.java` | 10 | 722 | `9e8cafd3deb98b62` | API allowlist (background preview only on API 34 and 36) |

The files are written with many statements per line, so "line" numbers here are coarse: one line often
holds a whole method. Quote the text, not just the number, when a later chunk edits.

### 1.2 Rest of `source/` [read]

* Build: `settings.gradle` (`RoomStageCinema`, `:app`), root `build.gradle` (AGP 8.7.3), `gradle.properties`,
  `app/build.gradle` (`applicationId in.roomstage.cinema`, compileSdk 35, minSdk 26, targetSdk 35,
  versionCode 30, versionName `0.5.4`, Java 8, no shrinking, jars from `../third_party/libs`). **There is no
  Gradle wrapper.** `build-with-sdk.sh` (JDK 17, aapt2 / javac / d8 / zipalign / apksigner, writes
  `build/RoomStage-Cinema-0.5.4.apk`); `run-tests.sh` (builds the APK, compiles 20 of the 23 Java test
  programs, runs 14 of them plus the 3 Python audits — section 7).
* Manifest `app/src/main/AndroidManifest.xml` (SHA-256 `ed0e18b82769b727…`): launcher `MainActivity`
  (portrait, exported, handles `orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|uiMode`),
  `ShizukuProvider` (`in.roomstage.cinema.shizuku`, exported, permission `INTERACT_ACROSS_USERS_FULL`),
  `StreamService` (not exported, `foregroundServiceType="mediaPlayback"`, `stopWithTask="false"`);
  permissions Shizuku `API_V23`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`,
  `POST_NOTIFICATIONS`, `WAKE_LOCK`; `<queries>` for YouTube, YouTube Music, Stash (2), Mochy (4), Shizuku.
  No `INTERNET`, no `RECORD_AUDIO`.
* Resources: `res/values/styles.xml` (`AppTheme`, `AppDialogTheme`), `res/drawable/` (`ic_app.png`,
  `ic_brand.png`, `ic_stat.xml`, `dialog_bg.xml`). No layouts: the UI is built in Java.
* Assets: `sadie-d1-grid.bin` (SHA-256 `0a712356afe67627…`, 638,996 B, 24 az × 13 el × 2 ears × 256 taps),
  `room.glb` (SHA-256 `e5249a87aff502ac…`, 171,836 B; nodes floor, grid, rings, walls, cab0–7, listener,
  nose, orb9, selring, beam0–7), `HRTF-PROVENANCE.json` (`1f9f820adf3fff3b…`), `CINEMA-NOTES.txt`
  (still says "0.10"), `NOTICE.txt`, `LICENSE-APACHE-2.0.txt`, `SHIZUKU-LICENSE.txt`.
* `third_party/`: 7 jars (Filament / gltfio 1.51.0, Shizuku 13.1.5, annotation), Filament `jni` for 4 ABIs,
  `api-references/android16/` (9 pinned AOSP files + `references.json` used by `verify-android-api.py`),
  `sources/`.
* `tests/` (23 Java programs, 3 Python audits), `tools/` (`generate_hrtf.py`, `make_room_glb.py`),
  `baseline-0.10/` and `baseline-0.12/` (frozen older sources, tests, reports), `ab-files/` (6 A/B wav pairs,
  `GAINS.txt`).
* Documents: `README.md` (documents 0.4.0, note for 0.5.3), `VERIFICATION.md` (0.13 report, note for 0.5.3),
  `COMPLIANCE-CHECKLIST.md` (0.4.0), `SOURCE-MANIFEST.json` (hashes of the 0.13 export — stale).
* App design documents named in code (`docs/REPORT.md`, `AMBIENCE-STEERING-DESIGN.md`, `HEAD-TRACKING-DESIGN.md`,
  `PHASE2-0.2.0-REPORT.md`) are **not in the repository**.
* `apk/RoomStage-Cinema-0.5.4.apk` (16,037,610 B, SHA-256 `7507dba89aa69c10…`) is the only committed APK. A build done here would be a different file: `build-with-sdk.sh`
  creates a new development key unless `ROOMSTAGE_SIGNING_KEY` and `ROOMSTAGE_SIGNING_CERT` are set, and
  that key is not in the repository. It
  is signed with a development certificate (`CN=RoomStage Cinema Preview`, SHA-256 of the certificate
  `77:83:B5:87:…:B9:B6`) whose private key is not in the repository. `build-with-sdk.sh` mentions a different,
  "original preview" certificate `f7317495a0e9e38d…`.

### 1.3 What the delivered APK contains [executed: `unzip` + androguard in Python]

`apk/RoomStage-Cinema-0.5.4.apk` holds `classes.dex` (572,920 B, DEX version 038, 6,506 strings, 887 types,
4,524 method ids), the 7 assets above, `res/drawable/*`, the Filament native libraries for `arm64-v8a`,
`armeabi-v7a`, `x86`, `x86_64`, and a binary manifest that reads back as: package `in.roomstage.cinema`,
versionCode 30, versionName 0.5.4, minSdk 26, targetSdk 35, one activity, one service, one provider, the
five permissions of the source manifest, signed v1 / v2 / v3. The DEX class list has all 17 top-level
classes and their nested classes (`MainActivity$1…$10`, `RoomView$CanvasScene`, `RoomView$FilamentLayer`,
`FxSeek`, `FxSwitch`, …) plus Shizuku and Filament classes; `R$drawable` and `R$style` exist. **Not checked:
that the DEX was built from exactly these source files** (only class and method names and the few strings
named in `verify-package.py` / `verify-balanced.py` can be compared without a DEX disassembler, and I did
not compare method bodies).

---

## 2. Execution paths

### 2.1 System-wide (background) path — the product path [read; behaviour unverified]

The prompt's sketch in its 1.1 is right in outline. The precise path, with line numbers:

1. **Tap "Background media effect" on the card** → `MainActivity.requestSystemEffect()` (only if
   `PlatformSupport.backgroundEnabled(Build.VERSION.SDK_INT)`, i.e. API 34 or 36, and Shizuku permission) →
   consent pref `globalMediaConsentV3` → `startForegroundService(StreamService)` with target
   (`@system-media` or an approved package) and uid.
2. **`StreamService.onStartCommand`** [read] → `Shizuku.bindUserService` with
   `UserServiceArgs(ShellStream, daemon=false, processNameSuffix "stream_audio", version 15)`;
   foreground notification (channel `roomstage_stream`, id 204, actions "Silence test" and "Stop");
   `PARTIAL_WAKE_LOCK "RoomStage:Streaming"`; `linkToDeath`; registers a preference listener and the
   `ACTION_AUDIO_BECOMING_NOISY` receiver; an 800 ms poll sends `STATUS` and rebuilds the notification.
3. **`onServiceConnected` → `beginCapture(remote)`**: copies `sadie-d1-grid.bin` to `cacheDir/stream-hrtf.bin`
   and sends `START` (code 1) through `StreamProtocol.call` with target, uid, scene (`ROOM3` string),
   owner Binder, `ParcelFileDescriptor` of the HRTF file, and the `DYN2`, `DIA1`, `AMB2` strings.
4. **`ShellStream.onTransact`** (`Binder.clearCallingIdentity`, interface token
   `in.roomstage.cinema.StreamHelper.v3`) → `start()`:
   * `PlatformSupport.backgroundEnabled(SDK_INT)`, `Process.myUid()==2000`, `CaptureScope.create(target,uid,client)`
     (client uid must be ≥ 10000; target is `@system-media` or one of 8 fixed packages with its own uid);
   * `shellContext()` / `initializeShellContext()`: hidden-API reflection on `ActivityThread`
     (`currentActivityThread`, `mBoundApplication`, `mInitialApplication`, `getSystemContext`);
   * `verifyAudioApi()`: reflection preflight against `registerAudioPolicyStatic`,
     `unregisterAudioPolicyAsyncStatic`, `excludeMixRule`, `setTargetMixRole`, `setInternalCapturePreset`;
   * `AudioMixingRule`: `setTargetMixRole(MIX_ROLE_PLAYERS)`, `addMixRule(RULE_MATCH_ATTRIBUTE_USAGE, USAGE_MEDIA=1)`,
     then for system-wide `excludeMixRule(RULE_MATCH_UID, uid)` for each of `clientUid` and `SHELL_UID` (2000),
     else `addMixRule(RULE_MATCH_UID, targetUid)`; `AudioMix` PCM16 / 48 kHz / stereo, `ROUTE_FLAG_LOOP_BACK`
     (read back, must equal 2); `AudioPolicy` with that mix, registered with `registerAudioPolicyStatic`;
   * `AudioRecord` (PCM16, 48 kHz, stereo, `setInternalCapturePreset(8)`, tags `"addr="+registration` and
     `"fixedVolume"`, buffer `max(8192, min*4)`) — refuses any other format / rate / channel count;
   * `AudioTrack` (PCM_FLOAT, 48 kHz, stereo, `USAGE_MEDIA`, `MODE_STREAM`, buffer `max(8192, min*2)`);
   * reads the HRTF file into `Binaural.Dataset`; `BinauralEnhanced.Bank.prepare(data, config, ambience.enabled)`;
   * creates the pump thread.
5. **`ShellStream.pump`** — thread named "RoomStage streaming DSP", `THREAD_PRIORITY_AUDIO`: loop of 256 frames:
   `AudioRecord.read` into `short[512]` → `/32768f` → `BinauralEnhanced.Processor.process(in, out)` → Silence-test
   ramp `testGain += (test?0:1−testGain)*.008f` → `AudioTrack.write(out)`. It also copies the newest prepared
   bank (`dsp.pending`, settings for dynamics / dialogue / ambience) into the processor each block.
6. **The DSP block** (`BinauralEnhanced.Processor.process`, [read]): input clamped to ±8 and NaN → 0 → warmed
   one-pole low-pass (`lp += .01558524·(v − lp)`, ≈120 Hz at 48 kHz) → high band `x − lp` →
   `AmbienceSteerer.process` (one gain `g`) → centre stem `½(hiL + hiR)` → `DialogueClarity.process` (delta,
   movie modes) → overlap-save convolution (B=256, N=512) with the current bank, crossfading 8 blocks to a new
   bank → dry path (256-sample ring read at +128, gains `dryL/dryR`, wet/dry crossfade) → legacy trim if there
   is no master dynamics → sample limiter 0.8912509 with release 0.00026 → `MasterDynamics.process`.
7. **Changes while running**: a preference write (`scene`, `dynamics`, `dialogue`, `ambience`) →
   `StreamService.onSharedPreferenceChanged` (33 ms coalescing on the main looper, Binder on the `io`
   executor) → codes `UPDATE` 2 / `DYNAMICS` 7 / `DIALOGUE` 8 / `AMBIENCE` 9. `UPDATE`, `AMBIENCE`, `HEAD`
   schedule `Bank.prepare` on the helper's single-thread `preparations` executor and store a `VersionedBank`
   only if its revision is still the newest. Head yaw: `HeadTracker` → `StreamService.headUpdate` → code `HEAD` 10.
8. **Stopping**: `STOP` 3 (`stop(!systemWide)`), `SAFE_STOP` 6, owner Binder death (`linkToDeath`), watchdog
   (no `STATUS` for 10 s), `DESTROY` 16777115. `stopSession`: optionally pauses the target app's media
   session(s), unlinks death, stops and releases record, pauses / flushes / releases track, joins the pump
   thread 500 ms, unregisters the policy, or `Process.killProcess(myPid)` if that fails.

### 2.2 Local preview path (`AudioEngine`) — not system-wide [read]

"Open" / "Play built-in demo" → decoder thread ("RoomStage decoder": `MediaExtractor` + `MediaCodec`, or raw
PCM 8/16/24-bit/float, mono/stereo only) → `Resampler` (windowed sinc) → pool of 20 blocks × 256 frames →
consumer thread "RoomStage binaural" (`THREAD_PRIORITY_AUDIO`, own float `AudioTrack`) → the same
`BinauralEnhanced.Processor`. The bank is a `volatile` field set from `MainActivity.rebuildFilter`. `onPause`
of the activity pauses local playback. **The parameter card DOES have position sliders — "Left to right", "Height" and "Back to front" are added unconditionally (section 4.1 of `11-findings-verified.md`; S-09 below is REFUTED).** The
user moves objects only by dragging them in the room view.

### 2.3 Control and UI path (`MainActivity`, `RoomView`) [read]

`onCreate` (portrait lock, prefs `"roomstage"`, default scene `Scene.movie(MOVIE_51)`, `STREAM_MUSIC` volume
keys, audio focus, `AudioEngine`, `buildUI()`, first-listen dialog, noisy-audio receiver, HRTF load and first
bank on the `filters` executor) → `buildUI()`: header (brand, "Effect", ↺ reset, ＋ presets, ⋮ menu) → `RoomView`
(created once and kept) → `roomSpacer` → `card` → `StickyRoomHost.setup(...)` → `renderCard()` → bottom dock
(Open, ▶, timeline). `renderCard()` rebuilds the whole parameter card (removes all views, clears the slider
list) on many actions. `tick` runnable every 350 ms refreshes dock, background switch, status lines and the
system-wide diagnostics text. `onConfigurationChanged` calls `buildUI()` again.

**Tap on "Background media effect" to sound leaving the AudioTrack, with lines**: `MainActivity` card switch
in `renderCard()` → `requestSystemEffect()` → `StreamService.onStartCommand` → `Shizuku.bindUserService` →
`beginCapture` → `StreamProtocol.call(START)` → `ShellStream.onTransact` → `start()` (rule, policy, record,
track, bank) → `pump()` → `BinauralEnhanced.Processor.process` → `MasterDynamics.process` → `testGain` →
`AudioTrack.write`. What is *not* on that path is anything the 3D view draws: `RoomView` reads the same
`Scene` but has no effect on audio (its own header comment says so).

---

## 3. Scene model, modes and what the audio path does with each object [read]

`Scene`: `LISTENER=8, TOP=9, SOURCES=COUNT=10`; modes `0` front stereo, `1–6` whole input to one object,
`7` four corners, `8` all objects, `9` `MOVIE_51`, `10` `MOVIE_71`. `NAMES` = Vocal, Center, Front Left, Front
Right, Ambience, Sub, Rear Left, Rear Right, You, Top Center. Defaults `x={0,0,−1.2,1.2,0,0,−1.2,1.2,0,0}`,
`y={1.4,3.2,1.3,1.3,2.6,.2,1.3,1.3,1.3,3.0}`, `z={2.3,.4,2.1,2.1,−2.4,1.2,−2.1,−2.1,0,.5}`, `db=0`,
`topEnabled=false`, `enabled=true`, `facing=0`, `width=.8`, `trim=−6`, `rear=.15`.

`Scene.movie(mode)` (default 5.1-style / 7.1-style layout), [executed: hand-written model in Python, checked
against the source text and its own output]:

| Index | Name in 5.1-style | Name in 7.1-style | Position (x, y, z) | Active in 5.1 | Active in 7.1 |
|---|---|---|---|---|---|
| 0 | Center mid | Center mid | (0, 1.3, 1.2) | yes | yes |
| 1 | Unused L | Side Left | (−1.2, 1.3, 0) | **no** | yes |
| 2 | Front Left | Front Left | (−0.6, 1.3, 1.039) | yes | yes |
| 3 | Front Right | Front Right | (0.6, 1.3, 1.039) | yes | yes |
| 4 | Unused R | Side Right | (1.2, 1.3, 0) | **no** | yes |
| 5 | Bass bus | Bass bus | (0, 1.3, 1.2) | yes | yes |
| 6 | Surround Left | Back Left | (−1.128, 1.3, −0.411) / (−0.6, 1.3, −1.039) | yes | yes |
| 7 | Surround Right | Back Right | (1.128, 1.3, −0.411) / (0.6, 1.3, −1.039) | yes | yes |
| 8 | You (listener) | You | (0, 1.3, 0) | – | – |
| 9 | Top Center (optional) | Top Center (optional) | (0, 3.0, 0.5) | only when switched on | only when switched on |

So in both movie layouts "Center mid" (0) and "Bass bus" (5) are the same point; in 7.1 "Side Left / Right"
are exactly ±90°. These are facts about the model code, not about what is heard.

Send weights per input channel (L or R) in `prepareMovie`, [read; `MovieTest.independentBank` contains the
same table]:

| Bus | 5.1-style | 7.1-style |
|---|---|---|
| Front Left / Front Right from the same-side input | .70 | .64 |
| Center mid (object 0), both inputs | .12 (Top Center off) / .08 (Top Center on) | same |
| Top Center, when on, both inputs | .04 | .04 |
| Surround taps (antisymmetric across the two inputs, scaled by `width`) | object 6: +.09·width, object 7: −.09·width | side 1: +.12·width·(1−rear), side 4: −…, back 6: +.12·width·rear, back 7: −… |
| Low band: front of same side / Bass bus (object 5) | .85 / .15 | .85 / .15 |
| Centre stem bank (high band mid → object 0 only, Dialogue Clarity delta added) | .16 (Top on) / .24 (Top off) | same |

Defaults in a movie layout: `width=.8`, `rear=5/12≈.4167`, `trim=−6` (not applied while master dynamics
exist), `enabled=true`. `gain(i)`: 0 if muted, 0 if anything active is soloed and `i` is not soloed, else
`10^(db/20)` (db range −24…+6 in the codec; the Level slider is −24…+6 in .5 steps). Distance factor in
`addDirection`: `min(1, 1.2/max(.35, dist))`. Azimuth used for the HRTF grid:
`az = atan2(−dx, dz)° + facing + spread`, `+90°` = listener's left according to `HRTF-PROVENANCE.json`.

---

## 4. Threads, executors, locks and shared state [read]

| Thread / executor | Where | Does | Priority |
|---|---|---|---|
| main (UI) looper of the app | `MainActivity`, `StreamService` | UI, prefs writes, 350 ms `tick`, 33 ms coalesced pref → Binder calls, 33 ms coalesced `rebuildFilter`, RoomView animation frame loop (`postOnAnimation`) | default |
| `filters` executor | `MainActivity` | loads the HRTF grid, `Bank.prepare` for the local preview | default |
| "RoomStage decoder" | `AudioEngine` | decode + resample into the block pool | default |
| "RoomStage binaural" | `AudioEngine` | DSP + `AudioTrack.write` of the local preview | `THREAD_PRIORITY_AUDIO` |
| `io` executor | `StreamService` | Binder calls to the helper | default |
| helper Binder threads | `ShellStream.onTransact` | `synchronized(this)` around start / stop / session state | default |
| `preparations` single thread | `ShellStream` | `Bank.prepare` for UPDATE / AMBIENCE / HEAD | default |
| "RoomStage streaming DSP" | `ShellStream.pump` | record read → DSP → track write | `THREAD_PRIORITY_AUDIO` |
| helper watchdog | `ShellStream` | releases the route if no `STATUS` for 10 s | default |
| Shizuku binder threads, `HeadTracker` sensor callbacks (main looper) | library / `HeadTracker` | IPC, yaw | – |

Locks: `ShellStream` uses `synchronized` on the service object and on the session object; `AudioEngine` uses
`ArrayBlockingQueue`s (20 blocks); no lock is taken inside `BinauralEnhanced.Processor.process`, `MasterDynamics.process`,
`AmbienceSteerer.process` or `DialogueClarity.process` (no `synchronized`, `wait` or `Thread.sleep` in the five
DSP/model classes; [executed: `grep -c` = 0 for each of `Binaural`, `BinauralEnhanced`, `MasterDynamics`,
`AmbienceSteerer`, `DialogueClarity`, `Scene`]).

`volatile` fields [read]: `BinauralEnhanced.Processor` `pending`, `dialogueSettings`, `dynamicsSettings`,
`ambienceEnabled`, `ambienceGainDb`, `steerGain`; `MasterDynamics` telemetry fields; `AudioEngine` `bank`,
settings, `playing`; `ShellStream` session fields (`prepared`, `dynamics`, `dialogue`, `ambience`, `sceneValue`,
head fields, counters, `heartbeat`, …); `StreamService.requested`; `RoomView.scene` / `selected`.
Who writes and who reads each is in the walkthrough notes that Wave 1 must write (`agents/A3/walkthrough/`).
One structural fact: `MainActivity.scene` is a single mutable `Scene` that the activity and the `RoomView` both
hold; it is mutated only on the UI thread, and `changed()` hands `scene.copy()` to the background bank builder.

Allocation sites on the hot paths, as far as reading shows [read]: `pump()` allocates `short[512]`,
`float[512]` twice and one `BinauralEnhanced.Processor` once, before the loop; per block it only reads
`volatile` references and calls `process`. `Processor.process` and `MasterDynamics.process` contain no `new`
apart from the `throw new IllegalArgumentException("…")` guards (the repo's own audits assert exactly this —
section 7). The Canvas `onDraw` says "allocation-free frame" in a comment; that is asserted only by text match
in `verify-package.py`, not measured.

---

## 5. Preferences and codecs [read]

File `"roomstage"` (`MODE_PRIVATE`), all writes with `.apply()` (21 in `MainActivity`, none with `.commit()`):

| Key | Value | Codec / notes |
|---|---|---|
| `scene` | String | `ROOM3`: 9×(x,y,z,db) + facing, width, trim, mode, enabled, rear + 8×(mute,solo) + topEnabled + TOP (x,y,z,db,mute,solo) = 66 fields. `decode` also accepts `ROOM1` (46 fields) and `ROOM2` (59 fields); any parse error → default `new Scene()` |
| `selected` | int | selected object index |
| `dynamics` | String | `DYN2,protection,leveler,strength,outputDb` (also `DYN1`); defaults: protection on, leveler on, strength 1, output 0 dB, clamped −18…+6 |
| `dialogue` | String | `DIA1,enabled,strength`; default off, strength .5 |
| `ambience` | String | `AMB2,enabled,gainDb`; default **on** when no pref exists, +1.0 dB, total clamped −2…+3 |
| `headtrack`, `ambienceNotice`, `headNotice`, `introShown`, `ship1Notice`, `ship2Notice`, `levelerFixNotice`, `balancedTopNotice` | boolean | switches and one-time notices |
| `movieSaved/<mode>` | String | remembered layout per movie mode (`ROOM3`) |
| `preset/<name>` | String | user presets (name ≤ 40 chars) |
| `lastUri` | String | last local file |
| `streamTarget`, `streamLastError` | String | background-effect target and last failure text |
| `globalMediaConsentV3` | boolean | consent for system-wide capture |

Not used by the modern master path: `Scene.trim` (comment in `MainActivity` "Old scene trim is preserved for
legacy compatibility but not applied in the modern master path"; `appliedTrim = dynamics==null ? trim : 1`).

---

## 6. Safety mechanisms — where each one lives [read]

### 6.1 Things that protect the RoomStage user's ears and the route

| Mechanism | Where |
|---|---|
| Input clamp ±8 and NaN → 0 | `BinauralEnhanced.Processor.process` |
| Soft knee from 0.95, sample limiter 0.944 (protection on) / 1.0 (off), hard clamp to the ceiling always | `MasterDynamics.process` |
| Auto-preamp ≤ 1 with 0.90 headroom against the estimated chain gain | `MasterDynamics.process` (`preTarget`) |
| Leveler gain bounded 0.178…2 (−15…+6 dB); final volume −18…+6 dB | `MasterDynamics` |
| Legacy sample limiter 0.8912509 | `BinauralEnhanced.Processor.process` |
| Silence test (output ramped to 0 for 2.2 s on request) | `ShellStream.pump` (`testUntil`), code `TEST` 5, notification action |
| Headphone-disconnect stop (`AUDIO_BECOMING_NOISY` → `SAFE_STOP` / local preview pause) | `StreamService`, `MainActivity` |
| Watchdog: helper releases the route after 10 s without `STATUS` | `ShellStream` |
| Binder death → `stopSession` | `StreamService` / `ShellStream` |
| Uplink refuses unknown scope, unknown package, wrong uids, unexpected PCM format / rate / channels | `CaptureScope.create`, `ShellStream.start` |
| API allowlist 34 / 36 only, shell uid 2000 only, reflection preflight before any route | `PlatformSupport`, `ShellStream.verifyAudioApi` |
| No `INTERNET` / `RECORD_AUDIO` permission, `allowBackup=false`, `usesCleartextTraffic=false` | manifest |
| Help text asks to start at low volume | `MainActivity` texts (see `captureHelp()`, "Final volume & safety") |

Rule 1 of the prompt: none of these may be removed or weakened. This map records where they are.

### 6.2 Display and state mechanisms of RoomStage's own UI

Canvas layer always drawn (Filament fades in on top only after two rendered frames, never hidden by code that
was read); adaptive quality tier; "never black" comment in `RoomView` header.

### 6.3 Side-effect guardrail for other apps and the device (P6 — not Goal 3, reported here as safety only)

`ShellStream.stopSession` may pause media sessions of the target app (or, in system-wide mode, every playing
session except RoomStage and shell) — "pause target on stop"; system-wide mode redirects `USAGE_MEDIA` of
all apps into a loopback mix; `stopSession` kills the shell process if the policy cannot be unregistered;
`StreamService` holds a partial wake lock and polls every 800 ms. These are listed so that a later change can
be checked against P6. They are **not** Goal-3 findings.

---

## 7. Test suite map — what each file actually checks [read; none of it ran here]

`source/run-tests.sh` builds the APK (`build-with-sdk.sh`, needs JDK 17, Android platform 35, build-tools
35.0.0), compiles 20 Java test programs into `build/test-classes`, then runs 14 of them, then the 3 Python
audits, then `BassVocalProbe` once more against `baseline-0.12/MasterDynamics.java` with `-Dbaseline=true`.

| Program | Run by `run-tests.sh` | Assert-style calls (`ok(`/`assert`) [executed: grep] | What it checks (from reading) |
|---|---|---:|---|
| `DspTest` | yes | 17 | general DSP routing / conversion / presets (legacy `Binaural`) |
| `CaptureScopeTest` | yes | – | `CaptureScope.create / selects / excludedUids` rules |
| `PlatformSupportTest` | yes | – | `backgroundEnabled / requirement / reference` shapes |
| `FourCornerTest` | yes | 16 | four-corner layout and DSP, legacy renderer |
| `FullSceneTest` | yes | 19 | whole-input modes, legacy renderer |
| `MovieTest` | yes | 32 | **the 5.1 / 7.1 matrix**: prepared filters vs an independent send table; 6 / 8 active sources; defaults; labels; mute, solo, position, level change the filters; budgets; ceiling; `settled()` timing. Uses the legacy `Binaural.Bank` |
| `DynamicsTest` | yes | 35 | `MasterDynamics` behaviour |
| `ContinuousQualityTest` | yes | 2 | continuity of output across block / bank changes |
| `DialogueTest` | yes | 32 | `DialogueClarity` |
| `DynamicsPerfSmoke` | yes | – | "no net allocation" smoke, legacy renderer |
| `RendererFingerprint` | yes | – | SHA-256 of 132 prepared banks; expected `0209a877a8bb…` |
| `Ship2PerfSmoke` | yes | – | allocation smoke |
| `Ship1OutputFingerprint` | yes | – | output fingerprint, **prints**, no comparison to an expected value |
| `BalancedTopTest` | yes | 35 | volume independence, ROOM2→3 migration, Top Center behaviour, legacy modes ignore top |
| `BassVocalProbe` | yes (+ baseline run) | – | prints bass/vocal modulation figures |
| `BalancedPerfSmoke` | yes | – | allocation smoke, enhanced renderer |
| `AmbienceSteeringTest` | yes | 30 | `AmbienceSteerer` detector and gain |
| `AmbienceCompare` | yes | 4 | compares steering on / off on synthetic signals and writes its own A/B wav pairs (into `ab-files` style output; the destination was not verified here) |
| `AmbiencePerfSmoke` | yes | – | allocation smoke with steering |
| `HeadTrackingTest` | yes (with `android.jar` on the classpath) | 25 | `wrap180`, `needPrepare`, `HEAD` codec, sign convention, "facing + yaw equals rotated positions" ≤1e-5 |
| `LevelerSequenceProbe` | **no** | – | leveler sequence probe (not compiled by `run-tests.sh`) |
| Python `verify-android-api.py` | yes | 35 signature checks + 9 file hashes (the program printed "35" when it was run, see section 8) | pinned AOSP sources (`android-16.0.0_r1`) contain the hidden APIs the helper reflects on; **source audit only** |
| Python `verify-package.py` | yes | ~110 `assert`s | exact text in `MainActivity`, `RoomView`, `Fx`, `StickyRoomHost`, `ShellStream`, `StreamService`, `StreamProtocol`, `CaptureScope`, `AudioEngine`, `Binaural`; manifest; HRTF header and hash; **APK contents** at `build/RoomStage-Cinema-0.5.4.apk`; jar hashes |
| Python `verify-balanced.py` | yes | ~60 `assert`s | exact regions of `MasterDynamics` equal to `baseline-0.12`; **`AudioEngine` and `ShellStream` must equal `baseline-0.12` byte for byte after reversing the listed approved edits**; `BinauralEnhanced` must equal `baseline-0.12/Binaural.java` plus only the listed edits; hashes of `DialogueClarity`, `CaptureScope`, `PlatformSupport`, manifest, HRTF files vs `baseline-0.10`; fingerprint file prefix; APK DEX markers |

Consequences for any later edit [read of the two Python audits; the parts that need no APK were executed,
section 8]:

* **Nearly every file A3 owns is pinned by exact text.** `ShellStream.java` and `AudioEngine.java` may not
  differ from the archived 0.12 files except through the approved edits listed in `verify-balanced.py`.
  `MainActivity.java`, `RoomView.java`, `Fx.java`, `StickyRoomHost.java`, `StreamService.java`,
  `StreamProtocol.java` are checked for dozens of exact substrings, and for some *absences* (`"LIVE"` must not
  appear, `new Switch(this)` must not appear, …). `StreamProtocol.java` must equal the 0.10 file plus the
  listed edits. `DialogueClarity`, `CaptureScope`, `PlatformSupport` and the manifest are pinned by SHA-256
  to the 0.10 baseline.
* **`verify-package.py` line 22 reads `Binaural.java`, not `BinauralEnhanced.java`**: its "no allocation in
  `process`" assertion (`new `, `open(`, `read(` absent) is applied to the archived renderer. The same
  property for the shipping renderer is checked only by the perf-smoke programs, and for
  `MasterDynamics.process` by `verify-balanced.py` line 121.
* Both audits open `source/build/RoomStage-Cinema-0.5.4.apk`, which exists only after a build. The committed
  APK is `apk/RoomStage-Cinema-0.5.4.apk`. No workflow in the repository builds the `source/` app (all
  runs on GitHub are Ultra work; read from the Actions list earlier).
* There is **no test of any UI class** (`MainActivity`, `RoomView`, `Fx`, `StickyRoomHost`): no Robolectric,
  no Espresso in the repository, although `VERIFICATION.md` mentions "Robolectric harness 4 tests OK" and
  "`run-tests.sh` 1088 PASS" for 0.5.3 and refers to `docs/REPORT.md`, which is not here.

---

## 8. What was actually executed in this workspace

Environment probes [executed]:

| Probe | Result |
|---|---|
| `java`, `javac`, Android SDK on PATH | none |
| `curl` to Maven Central, `dl.google.com` | blocked (TLS failure) |
| GitHub release-asset downloads (`objects.githubusercontent.com`) | blocked |
| PyPI, npm registry, `github.com`, `codeload.github.com` | reachable |
| `pip install jdk4py` (17.0.9, 21.0.13.1, 25.0.5.1) | installs a Java 17 / 21 / 25 **runtime**; `jdk.compiler` / `javac` is **not** included, so no Java can be compiled |
| `Sable/android-platforms` via codeload | `android.jar` for API 33 and 34 obtained (stub classpath for future checks) |
| Delivered APK | unpacked with `unzip`, manifest read with the Python package `androguard` |
| Sound of any kind | **not measured. Nothing was heard.** |
| `source/tests/verify-android-api.py` (run after the first version of this map was written) | **PASS**: "pinned Android 16 source SHA-256 for 9 files and 35 source signature/constant/attribution checks. SOURCE AUDIT ONLY" | executed, `python3 source/tests/verify-android-api.py` |

Programs run [executed] — items 1 and 3 were written for Phase 0 and are in `agents/harness/` and
`agents/baseline/`; item 2 was a one-off comparison, kept in item 3's script:

1. `agents/harness/scene_model_check.py` — a Python re-implementation of `Scene.movie / active / gain /
   name` and `CaptureScope` UID rules, used to cross-check this map's tables against the source text (it
   does not model `encode` / `decode`). It ran and printed the tables of section 3 and the UID cases of
   this section with every check "ok". It is a **model, not the Java code**; it does not prove what the Java
   does. (`CaptureScope`'s `selects()` and `excludedUids()` are described from reading only.)
2. The APK-independent part of `verify-balanced.py` (source-vs-baseline comparisons of `AudioEngine`,
   `ShellStream`, `StreamProtocol`, `BinauralEnhanced`, `MasterDynamics` regions, pinned hashes). Result:
   `AudioEngine` and `ShellStream` equal `baseline-0.12` after reversing the listed edits: **true**;
   `StreamProtocol` stripped equals the 0.10 file: **true**; `DialogueClarity`, `CaptureScope`,
   `PlatformSupport`, manifest, HRTF files equal their pinned hashes: **true**.
3. `agents/baseline/source_audits_no_apk.py` — runs the real `verify-package.py` and `verify-balanced.py`
   up to the point where each needs a built file, without modifying them. Result: every assertion of
   `verify-package.py` before `apk=root/'build/RoomStage-Cinema-0.5.4.apk'` **held**; every assertion of
   `verify-balanced.py` before `(root/'build/renderer-fingerprint.txt')` **held**, and that step itself
   stopped with `FileNotFoundError` because `source/build/` does not exist. **Not run:** the APK-content
   assertions of both audits and the fingerprint-file assertion.

Not executed: everything in section 7's "Run by `run-tests.sh`" column.

---

## 9. Comments and documents that disagree with the code [read]

| # | Where | Comment / document says | The code does |
|---|---|---|---|
| C-01 | `RoomView.java` 66 | content description "… sliders edit actual positions." | `MainActivity.renderCard()` builds **no** Left-to-right / Height / Back-to-front sliders, although `read(kind)`, `write(kind,v)` (kinds 0, 1, 2) and the strings asserted by `verify-package.py` (`scene.x[selected]=v`, …) exist. Positions change only by dragging in the room. |
| C-02 | `MainActivity` first-listen dialog | "Version 0.4.0 …" | app version is 0.5.4 (`app/build.gradle`, APK) |
| C-03 | `MainActivity` about text | "This 0.2.0 preview …" | same |
| C-04 | `VERIFICATION.md`, `README.md` | current artifact 0.5.3, versionCode 29; "Filament camera is clamped inside the room" | `app/build.gradle`: 0.5.4, versionCode 30. The PBR camera distance is `Scene.clamp(2.8f/zoom,1.6f,3.4f)` — in 3.3 m floor radii that is inside the floor circle, so whether that sentence is wrong is **not settled** (marked so the next reader does not repeat a guess). |
| C-05 | `source/SOURCE-MANIFEST.json` | hashes for release `0.13-balanced-top-preview`, lists files such as `CINEMA-DESIGN.md` that are absent | the 0.5.4 tree has other files and other hashes |
| C-06 | `source/app/src/main/assets/CINEMA-NOTES.txt` | "0.10" notes | – |
| C-07 | `BinauralEnhanced.java` header | "This file exists only for host comparison; Stage-3 integration would merge these branches into Binaural.java." | `BinauralEnhanced` is the renderer used by `AudioEngine`, `ShellStream` and `MainActivity`. The hash it quotes (`c6b38ddd…`) is the hash of the **current** `Binaural.java` (checked), i.e. the archived renderer file was not changed since. |
| C-08 | `BinauralEnhanced.java` `prepareMovie` comment | "baseline weights except surround/side levels calibrated in 0.2.0 …" then "`SURR51_W=.09f // 0.2.0 sweep (.07-.13) tested: recalibration refuted, baseline retained`" | the two sentences pull in opposite directions; the code uses .09f and .12f, which equal the 0.12 baseline values. |
| C-09 | `RoomView.java` `FilamentLayer.frame` | "// selection ring under the selected item (speaker, listener or Top Center)" | `int sel=selected<8?selected:2;` — for the listener (8) the ring is placed at the x / z of speaker 2 (Front Left) with scale 1.6. |
| C-10 | `RoomView.java` header | "the scene can never be blank" | `shutdown()` sets the `TextureView` alpha to 0; the Canvas layer remains, so this holds only while the Canvas layer draws. |
| C-11 | `RoomView.java` `FilamentLayer.frame` | "// v0.5.3 display chirality: the PBR layer mirrors x exactly like the canvas projection so cabinets, beams, listener and the Top orb sit on the same side as their canvas labels." | only the x coordinate is negated; cabinet height is a constant `.23f` while canvas uses `sc.y[i]`; the PBR projection is 38° vertical field of view with fixed elevation `el=0.35` while the canvas uses its own `project()` with orbit pitch 8°…62°. "Exactly like" is not what the code states; whether positions on screen disagree is for a device check. |
| C-12 | `RoomView.java` "FRONT" / "REAR" labels | – | drawn at world z = +3.62 ("FRONT") and z = −3.62 ("REAR") every frame, whatever the camera yaw. |
| C-13 | `MainActivity.controlDelivery` default | "Settings saved locally" | true for the pref write (`.apply()`), but the same line is used to show "Scene sent / prepared / DSP" while streaming; wording vs. behaviour needs a reading of the whole method. |
| C-14 | `verify-package.py` docstring | "Static checks only; no Android execution or listening validation." / "no DSP-loop allocations" | the allocation assertion reads `Binaural.java`, not the renderer that ships (section 7). |
| C-15 | `run-tests.sh` | – | compiles 20 test programs, runs 14; `LevelerSequenceProbe`, and with it 3 more probes, are never run; `VERIFICATION.md`'s "1088 PASS" cannot be reproduced from the repository alone. |
| C-16 | `build-with-sdk.sh` | "Created build/RoomStage-Cinema-0.5.4.apk (local development signature …)" | the committed `apk/RoomStage-Cinema-0.5.4.apk` carries a certificate (`77:83:B5:…`) that is neither the "original preview" one named in the script nor reproducible without its key. |
| C-17 | `Scene.java` | `NAMES` index 1 is "Center" and index 9 is "Top Center" | in non-movie modes `name(1)` returns "Top Center" and `name(TOP)` returns "Top Center": two different objects with the same name, at different heights (y 3.2 and y 3.0) and depths (z 0.4 and 0.5). |
| C-18 | `RoomView.java` header | "All visual state is driven by REAL Scene data (gain, selection, facing)." | true for the Canvas layer's heading cone (`sc.facing`); the live head yaw used for audio in head-tracking mode is not part of `Scene` (it is added in `MainActivity.rebuildFilter` and in `ShellStream`), so the drawn heading cannot follow it. |

---

## 10. Defect suspects — UNVERIFIED, for Wave 1 to prove or reject

Everything in this section was noticed while reading. **None of it is proved.** Each needs a BUG-CARD with a
proof (failing test or exact reasoning over quoted lines) before anything is changed. `S-nn` numbers are
local to this file. The category names follow the owner's list in the prompt (3.3).

### 10.1 Model and placements (can be tested headless once Java can run)

| Id | Suspect | Where (line) | Category | What would prove it |
|---|---|---|---|---|
| S-01 | In `Scene.movie`, Center mid (0) and Bass bus (5) get the same position (0, 1.3, 1.2): two cabinets on one spot, and a tap can only reach the one the hit test returns first. | `Scene.java` 12; hit test in `RoomView` `onTouchEvent` | placement-51-71, virtual-placement | headless: positions equal [model says yes]; UI: device check |
| S-02 | 5.1-style "Unused L / Unused R" (1, 4) sit at ±90° and are labelled by `shortLabel` "SL" / "SR" — the same codes as 7.1 "Side Left / Right". | `Scene.java` 10; `RoomView.shortLabel` | controls, presentation | headless for labels; device for legibility |
| S-03 | `Scene.gain(i)` counts solo only among `active(j)`; solo on an object that is inactive in the current mode has no effect but stays set in the stored scene. | `Scene.java` 15 | controls | headless |
| S-04 | `activateMovie` / `routing()` / `reset()` keep `trim` and `enabled` but not `mute`, `solo`, `db` when a layout is replaced by `new Scene()`; a preset saved in one mode restores its `mode` even when loaded from another. | `MainActivity` `activateMovie`, `routing()`, `reset()`, `presets()` | controls | headless `Scene` + reading; behaviour on device |
| S-05 | `rear` slider "Back share of surround budget" (7.1) and "Direct stereo rear share" (modes 7 / 8) write the same field with different defaults (.4167 vs .15). `rear=0` makes the 7.1 back pair silent; `width=0` makes all surrounds silent. Labels do not say so. | `BinauralEnhanced.prepareMovie` / `prepareAll`; `MainActivity.renderCard` | surround-feel, controls | headless: filter norms at the extremes |
| S-06 | "Surround difference level" (0–100) scales the surround **send weight** (`width`), not a difference level; at 100 % the sends are 1.25× the default 0.8. | `BinauralEnhanced.prepareMovie`; `MainActivity.read/write` kind 4 | surround-feel, controls | headless send table |
| S-07 | In non-movie modes there are two objects named "Top Center" (index 1 and index 9); in movie modes index 1 becomes "Unused L" / "Side Left". The canvas draws any object with `y >= 2f` as a "Top orb", and the legacy object 1 has y = 3.2, so a non-movie scene shows a second orb. | `Scene.java` 5, 10; `RoomView.CanvasScene.onDraw` | virtual-placement, presentation | headless for names; device for drawing |
| S-08 | `MovieTest` checks the matrix against the legacy `Binaural.Bank`; no test compares `BinauralEnhanced` banks for the ambience-off case with that table except through the fingerprint programs. | `source/tests/MovieTest.java` | placement-51-71 | run both once Java runs |

### 10.2 Buttons and controls

| Id | Suspect | Where | Category | What would prove it |
|---|---|---|---|---|
| S-09 | **REFUTED 2026-12-24 (EXACT SOURCE).** The position sliders DO exist and a drag DOES update them: `MainActivity.java` adds `addSlider(panel,0,"Left to right",-3,3,.1f);addSlider(panel,1,"Height",0,3.5f,.1f);addSlider(panel,2,"Back to front",-3,3,.1f);` unconditionally, and every drag calls `change.moved()` → `syncSliders()`. The original entry was wrong because the source line was read through a truncating filter. | `MainActivity.renderCard`, `RoomView` `Change.moved` | controls, presentation | headless read of `renderCard`; device check |
| S-10 | Partly **REFUTED 2026-12-24**: a drag in the room view DOES update the slider numbers (`change.moved()` → `syncSliders()`). What remains true and is now confirmed: object 9 "Top Center" is absent from `tabOrder={1,0,4,2,8,3,6,5,7}` and its separate pill is added only when `scene.movie()`, so in non-movie layouts object 9 cannot be selected at all. | `MainActivity.renderCard` line 145–147 | controls | EXACT SOURCE, see 1.5 of `11-findings-verified.md` |
| S-11 | ▶ in the dock while the system-wide effect is running: `togglePlay` and `open()` **stop the background service**. The dock is hidden while live, so this is reachable only through other paths (e.g. menu "Open local audio…"). | `MainActivity.togglePlay`, `open()` | controls, effects | exact call graph in the source; device |
| S-12 | `onConfigurationChanged` → `buildUI()` recreates card and dock; open `AlertDialog`s are not re-created (system dismisses them on the configuration change) and the new card is built from the same `scene` object. | `MainActivity.onConfigurationChanged`, manifest `configChanges` | controls | device |
| S-13 | Menu item "Input routing" → choosing a non-movie mode while in a movie layout replaces the whole scene by `new Scene()` (positions, levels, mutes, solo lost, except `trim` and `enabled`). A confirmation is shown for reset but this path has none. | `MainActivity.routing()` | controls | headless `Scene` sequence |
| S-14 | The "Effect" header button and the card switch both call `requestSystemEffect()` / stop; the card switch state is refreshed only by the 350 ms `tick`. A second tap within 350 ms can start the service twice. | `MainActivity` `tick`, `requestSystemEffect` | controls, effects | headless read of guards |
| S-15 | Facing slider shows "left / right" for the listener facing angle in 5° steps (`format(5, facing)`), stored as float; head yaw is added to it for audio but never shown. | `MainActivity.format`, `rebuildFilter` | controls, surround-feel | headless |

### 10.3 Virtual speaker placement and presentation in the 3D room

| Id | Suspect | Where | Category | What would prove it |
|---|---|---|---|---|
| S-16 | Listener selected → PBR selection ring at Front Left's position (C-09). | `RoomView.java` 561–564 | virtual-placement, presentation | headless arithmetic on the ring position; device for what is seen |
| S-17 | "FRONT" / "REAR" labels fixed in world z (C-12) → wrong words when the camera looks from the rear. | `RoomView.java` 201 | presentation | device (needs a projection model) |
| S-18 | PBR cabinets at fixed height 0.23 while the canvas shows objects at `scene.y[i]` (C-11): a speaker raised with the two-finger gesture changes in the canvas layer but not in the PBR cabinets (beams still start at `sc.y[i]`). | `RoomView.java` 558 | presentation, virtual-placement | headless: `setTransform(ents[i],…,.23f,…)` ignores `sc.y`; device |
| S-19 | PBR camera has a fixed elevation and distance clamp 1.6…3.4 m and a 38° vertical field of view; the canvas camera has its own pitch 8°…62°, zoom 0.55…1.8 and its own projection. Orbit pitch and pinch zoom may therefore change the two layers differently. | `RoomView.java` 544–554 vs `fitCamera`, `project` | presentation | device (projection comparison by hand is possible) |
| S-20 | **REFUTED 2026-12-24 (COMPUTED).** The view is not mirrored and the facing arrow agrees with the audio: re-implementing `setupCam()` + `project()` line for line shows the projection is a correct non-mirrored view (camera in front → your left appears on the viewer's right, as it must), and the arrow is drawn on the same side of the listener as a real speaker placed in that direction, for facing 0/+30/−30/+90. Original entry kept for the record — Heading direction: canvas cone uses `(+sin a, +cos a)` for world (x, z); PBR nose uses `lx − sin(facing)·.5`, `lz + cos(facing)·.5` in the mirrored x frame. The DSP uses `az = atan2(−dx, dz) + facing`, and `HRTF-PROVENANCE.json` says positive azimuth is the listener's left. Whether the drawn heading points where the soundstage says (left for positive `facing`) has not been computed. | `RoomView.java` 214–215, 269, 556–557; `BinauralEnhanced.addDirection` | virtual-placement, surround-feel | headless arithmetic on a model of `project()` and `setTransform`, then a device listening check |
| S-21 | Active-ness in the picture vs in the audio: beams are drawn when `sc.active(i) && sc.gain(i)>0`; inactive objects are still drawn, selectable and draggable; level silhouette sums gains of `i<8` only (Top Center not counted); Top Center has no beam and no reflection. | `RoomView.CanvasScene` `onDraw` | presentation, effects | headless read of the draw conditions; device |
| S-22 | Fixed hit radius 26 dp for "nearest object": listener (0, 1.3, 0) and the default Center mid / Bass bus may project close to each other depending on camera; whichever is nearer wins. | `RoomView.onTouchEvent` | controls, virtual-placement | projection arithmetic at default camera, then device |
| S-23 | Canvas draws every frame while `animAllowed()` is true (dust motes, pulses, silhouette); in power-save or reduced-motion it draws on demand. `FxSwitch.onDraw` builds a new `RadialGradient` each frame it animates; `Fx.Burst` is not unscheduled explicitly. Cost on a tablet is not measured. | `RoomView.step`, `animAllowed`; `Fx.java` | realtime, controls | host micro-measure of allocation rate; device for jank |

### 10.4 Sound quality, volume, clarity, surround feel (DSP) — for A2, listed because G3 names them

| Id | Suspect | Where | Category | What would prove it |
|---|---|---|---|---|
| S-24 | `MasterDynamics`: the RMS / reference meter uses an amplitude average against a constant called `TARGET_RMS`; the prompt's own hypothesis H-D4 questions the per-block linear `·n` approximation and `STEP=32` granularity of the time constants. | `MasterDynamics.process` | volume, sound-quality | run `DynamicsTest`, add step responses once Java runs |
| S-25 | Muting every active object, or soloing nothing audible, also removes the dry bypass path (gain 0 → silence), while MasterDynamics still sees silence and re-arms after 0.6 s. Whether the return to sound is click-free is not measured. | `Scene.gain`, `BinauralEnhanced.Processor.process`, `MasterDynamics` | volume, sound-quality | headless block simulation |
| S-26 | Bank crossfade is 8 blocks (≈43 ms); `old[]`, `dryRing[]` and the low-pass state are shared by both banks during the fade. Clicks / comb dips during drags and head turns are not measured in this workspace. | `BinauralEnhanced.Processor.process` | sound-quality, surround-feel | headless signal test |
| S-27 | Ambience steering is on by default in the stored settings (`AMB2` default enabled) and applies up to +3 dB to the surround feed; its first-listen notice is separate from the audio effect itself. At `g>1` the chain-peak bound uses the tabulated grid; whether `peakWithDialogue(amount, g)` ever under-estimates `peakExact` is H-D7. | `AmbienceSteerer`, `BinauralEnhanced.Bank` | surround-feel, volume | headless dense grid comparison |
| S-28 | "Level" slider range −24…+6 dB per speaker while `MasterDynamics` leveler is aiming at −18 dBFS reference: a speaker at +6 can make the leveler pull the whole scene down. Interaction not measured. | `MainActivity.renderCard` kind 3; `MasterDynamics` | volume, clarity | headless |
| S-29 | HRTF grid: bilinear interpolation on a 15° grid, 24 azimuths × 13 elevations, one generic KU100-derived grid, `az` wraps modulo 360. Left/right symmetry and front/back behaviour are H-D11 / H-D14. | `Binaural.Dataset.interpolate` | surround-feel, clarity | headless grid inspection |
| S-30 | Dialogue clarity is only used in the two movie modes (centre stem bank); its 300 Hz −4 dB / 3.2 kHz +4 dB biquads are fixed; `deltaMagnitude` / `blockMaxMix` feed the peak estimate. Effect on clarity cannot be measured here. | `DialogueClarity` | clarity | headless response plots; listening on device |

### 10.5 Special effects and RoomStage's own route

| Id | Suspect | Where | Category | What would prove it |
|---|---|---|---|---|
| S-31 | System-wide path: `pump()` builds the processor with `new BinauralEnhanced.Processor(s.prepared.bank, s.dynamics.settings, s.dialogue.settings, null)` — the fourth argument is `null` in the baseline-sourced line, and ambience is switched afterwards through `dsp.ambienceEnabled` / `ambienceGainDb`. If the bank was prepared **without** the ambience split (`prepare(data, config, false)`) while `ambienceEnabled` later becomes true, `surroundR` is null and steering has no effect; the reverse (split bank, then ambience off) renders the same as the combined bank only if the split algebra is exact. The two flags come from different messages (`AMB2` vs `UPDATE`), so a window exists where they disagree. | `ShellStream.pump` / `onTransact` (`UPDATE`, `AMBIENCE`); `BinauralEnhanced.prepare`, `prepareMovie` | effects, surround-feel | headless: bank equality for split/g=1 vs combined, and state-machine trace of the two flags |
| S-32 | Silence test: `testGain` multiplies the output and moves by 0.008 per sample toward 0 or 1; time to near zero and what is heard at start / end is H-D13. | `ShellStream.pump` | effects, volume | headless ramp arithmetic |
| S-33 | Head tracking: `needPrepare` compares with `queuedYaw`; the drawn heading does not follow head yaw (C-18); the Filament nose follows only manual `facing`. | `HeadTracker`, `MainActivity`, `RoomView` | effects, virtual-placement | headless for `needPrepare`; device |
| S-34 | `updateDiagnostics` / `status()` build a Bundle of ~60 keys every 800 ms and the notification is rebuilt and re-posted each time. Cost and jank are H-P items; not measured here. | `StreamService.publish`, `ShellStream.status` | realtime, controls | host measurement; device |
| S-35 | Scope: only `USAGE_MEDIA` is captured; the approved per-app list is fixed in code; the helper refuses shared uids. Whether the source the user plays actually reaches RoomStage (and what the app says when it does not) is H-A9. | `CaptureScope`, `ShellStream.start`, `MainActivity` texts | effects (RoomStage's sound) | device |
| S-36 | The helper's hidden-API use is pinned to Android 16 sources by `verify-android-api.py` and allowed on API 34 and 36 only. Vendor ROM behaviour, Android 15 and Android 17 are not covered. | `PlatformSupport`, `ShellStream` | effects | device |

---

## 11. Phase 0 exit criteria — met or not

The prompt asks for four things. Honest state:

| Criterion | State |
|---|---|
| Map complete: execution paths, threads, shared state, prefs / codecs, safety mechanisms, test-suite map, comments that disagree with code | **Written** (sections 2–7, 9). Allocation sites per hot path and the full volatile read/write table are summarised, not exhaustive. |
| `agents/baseline/` frozen | **Copy and hashes: yes; measured baseline: no.** `agents/baseline/src/` (24 original files), `SHA256SUMS.txt` and `BASELINE.md` exist and were made from git commit `dee564c`. `BASELINE.md` contains **no fingerprint, no pass count and no timing**, because none can be produced here yet (no Java compiler). |
| Every agent can explain the path from the tap on "Background media effect" to the AudioTrack, with line references | **Yes from reading** (section 2.1). Not verified by execution. |
| "Verified or corrected" execution paths | **Only by reading.** Nothing was run. |

What must happen before Wave 1 can call anything a bug, in this order:

1. Make the repository's Java run in this workspace without `javac` (the assembler route in the prompt's
   2.3, fallback (a)), or obtain a compiler. Until then every card stays "unconfirmed".
2. `agents/baseline/src/` is frozen from `c46333d` and can now be used; record what can be measured.
3. Then run the repository's own host tests unchanged, as they are, and paste the real output. That output
   is the first real evidence about the code.
