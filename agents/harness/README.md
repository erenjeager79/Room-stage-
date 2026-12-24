# agents/harness — run the real RoomStage code on a real JVM (no device, no listening)

Written 2026-12-24 in Phase 0. **Nothing here writes inside `source/`.** Every result is a HOST
measurement: no sound was played to anyone and no Android device was used.

## Why this exists

The workspace has a JRE but no `javac` and no Android SDK. A working route was found that gives a **real**
`javac` and lets the app's own sources and all 21 host test programs compile and run unchanged. The proof
that the route is faithful is a single number: `RendererFingerprint` prints exactly

    0209a877a8bb15507842953478677eef58f6a8116f3b65a8e79c509db323c5e7

which is the value the repository itself pins. If that number ever differs, **stop** — the build is not
faithful and nothing else it says can be trusted.

## What you need (three downloads, none of them the repository's own pinned toolchain)

| Need | Where it came from on 2026-12-24 |
|---|---|
| `JAVA` — a java launcher | PyPI `pip install jdk4py` (a JRE 17 or 25; older ones can be pinned, e.g. `jdk4py==17.0.9.2`) |
| `TOOLS_JAR` — OpenJDK 8 `tools.jar`, which contains `com.sun.tools.javac.Main` | npm package `dataslope-tools-jar` (18.3 MB, OpenJDK 8, GPL v2 + Classpath Exception) |
| `ANDROID` — an `android.jar` stub jar | GitHub `Sable/android-platforms`, `android-34/android.jar` (26 MB) |

`stubs/` holds two tiny **compile-only** sources (`java.lang.invoke.LambdaMetafactory`,
`java.lang.management.*`). `android.jar` does not carry those, so `javac` cannot see them. They are never
loaded at run time — the running JVM's own `java.*` classes are used instead. That is why the runner can
say "the real source code, compiled by a real javac, executed by a real JVM".

These are **third-party inputs, not the repository's pinned Android 35 SDK + JDK 17**. Any report that
uses them must say so.

## Run it

```bash
JAVA=/path/to/java TOOLS_JAR=/path/to/tools.jar ANDROID=/path/to/android.jar \
  bash agents/harness/run-local-suite.sh
```

Takes about 70 seconds. It builds under `$WORK` (default `/tmp/roomstage-build`), never inside the
repository, because at least one test (`AmbienceCompare`) writes generated `.wav` files into the current
directory.

## What it does

1. compiles the two compile-only stubs;
2. writes a hand-made `R.java` with the five fields the sources use (no `aapt2` here);
3. compiles the sound engine and model classes — `Scene`, `Binaural`, `BinauralEnhanced`,
   `MasterDynamics`, `DialogueClarity`, `AmbienceSteerer`, `CaptureScope`, `PlatformSupport`,
   `StreamProtocol`, `HeadTracker`, `AudioEngine`, `Fx`;
4. compiles **all 21** programs in `source/tests/` (the repository's own `run-tests.sh` compiles 20 —
   `LevelerSequenceProbe.java` is never built there);
5. runs every one of them and saves each output to `$WORK/results/`;
6. compiles and runs `RoomStageProbe.java`, our own measurement harness.

## What it cannot compile here, and why

`RoomView`, `MainActivity`, `StickyRoomHost`, `StreamService` and `ShellStream` need **Filament 1.51.0**,
whose class files are Java 17 bytecode that `javac` 8 cannot read. Those files need a real JDK 17 — see
`.github/workflows/roomstage-source-verify.yml`, which uses the repository's own `run-tests.sh` and
`build-with-sdk.sh` on a GitHub runner — or exact source reading.

## RoomStageProbe — what it measures

| Part | What it does |
|---|---|
| A | every layout the app defines: object names, positions, active flags, per-object gain; duplicate names and duplicate positions |
| B | `Scene.encode()` / `Scene.decode()` round trip for every mode, plus the clamps and the fallbacks |
| C | the azimuth, elevation and distance the renderer will use for each speaker in 5.1-style and 7.1-style, and the symmetry of each pair |
| D | **measured** rendered direction: an impulse through the real processor with one virtual speaker active, then the left/right energy of the real output samples |
| E | the effects measured on real output: dialogue clarity per layout, ambience steering defaults, and what `width` / `rear` really do to the level |
| F | the starting values exactly as shipped |

Results of the 2026-12-24 run are frozen in `../baseline/local-run/`, and every statement taken from them
is labelled in `../11-findings-verified.md`.
