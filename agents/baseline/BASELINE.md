# BASELINE — RoomStage Cinema 0.5.4, frozen copy (Phase 0, 2026-12-24)

This file records what was frozen and what could and could not be measured. Read it together with
`agents/00-codebase-map.md`, section 8.

## 1. What is frozen

* Source of the freeze: the import commit `c46333d` (this clone's HEAD, branch `arena/627b5a4a-room-stage`). Nothing under `source/` has been changed by any agent
  (`git status --short source` is empty). Note: an earlier local commit `dee564c` (v1.0 of the prompt) is no
  longer in this clone — the workspace was re-created on 2026-12-24 at 13:34 and the branch was re-created
  from `c46333d`. The copied files below are unaffected: they are byte-identical to `source/` at `c46333d`
  (re-checked file by file).
* `agents/baseline/src/` — byte-for-byte copies of the 17 Java files of `source/app/src/main/java/in/roomstage/cinema/`,
  the manifest, `app/build.gradle`, `build-with-sdk.sh`, `run-tests.sh`, `sadie-d1-grid.bin`, `room.glb`,
  `HRTF-PROVENANCE.json` (24 files, about 1.2 MB). **Never edit these.**
* `agents/baseline/SHA256SUMS.txt` — SHA-256 of every copied file, path as in `source/`.
* Tree hash: the SHA-256 of the sorted list of the 24 lines of `SHA256SUMS.txt` — `e8a99f92933795c20f560bcb504023f4b311679ef594dfb5ecdfc5330ca7ee63`. At the end of the session it was recomputed from the files in `agents/baseline/src/` and from the text of `SHA256SUMS.txt`: the two lists are identical, line for line (24 of 24), and give this same hash.

Not copied here, and why: the rest of `source/` (tests, `third_party` jars and native libraries,
`baseline-0.10`, `baseline-0.12`, `ab-files`) — it is unchanged in git at `c46333d` and can always be
restored from there; `apk/RoomStage-Cinema-0.5.4.apk` — 16 MB binary, unchanged in git.

## 2. What was measured

| Item | Result | Kind |
|---|---|---|
| SHA-256 of each of the 17 Java files | in `SHA256SUMS.txt` | executed (`sha256sum`) |
| Source-only part of `source/tests/verify-package.py` (every assertion before the step that opens `build/RoomStage-Cinema-0.5.4.apk`) | **PASS** | executed (`python3 agents/baseline/source_audits_no_apk.py`) |
| Source-only part of `source/tests/verify-balanced.py` (every assertion before `build/renderer-fingerprint.txt`) | **PASS up to that step**; the step itself cannot run because `source/build/renderer-fingerprint.txt` does not exist | executed, same script |
| `source/tests/verify-android-api.py` (pinned AOSP file hashes + signature checks; it printed **35**) | **PASS**: 9 pinned files match their SHA-256 and 35 source signature / constant / attribution checks hold. It compares pinned AOSP text only — no Android was executed | executed (`python3 source/tests/verify-android-api.py`) |
| `run-tests.sh`, all Java host tests | **not run: no Java compiler (`javac`) and no Android SDK platform 35 / build-tools in this workspace** | not executed |
| Renderer fingerprint `0209a877a8bb…`, pass counts, per-run timings | **none measured.** The value quoted above comes from the repository's own `verify-balanced.py` and archived reports, not from a run here. | not executed |
| Sound of any kind | **not measured. Nothing was heard.** | not executed |
| APK build | **not possible here** (no `aapt2`, `d8`, `apksigner`); `source/build/` does not exist | not executed |

## 3. Environment facts (probed 2026-12-24)

* `java` 17 / 21 / 25 runtime installable from PyPI (`pip install jdk4py`); **no `javac`, no `jdk.compiler`**.
* PyPI and npm reachable; `github.com`, `codeload.github.com`, `api.github.com` reachable.
* Blocked: Maven Central, `dl.google.com`, GitHub release-asset downloads (`objects.githubusercontent.com`).
* `android.jar` for API 33 and 34 obtained from the GitHub repository `Sable/android-platforms` (usable as a
  stub classpath). Filament / Shizuku jars are in `source/third_party/libs`.
* `python3` 3.11, `node` 22 available.

## 4. What this baseline is good for, and what it is not

It is a trustworthy **"before" for text and hashes** (P0 of the prompt, as far as it can go without a
compiler): any later edit can be diffed against `agents/baseline/src/` file by file.

It is **not** a measured baseline for the preservation contract P1–P3 of the prompt. Until the Java code
can be executed here (see `agents/00-codebase-map.md`, section 11, step 1), no change can be shown to
keep the shipped sound, because there is no "before" output to compare with. Any report must say so.
