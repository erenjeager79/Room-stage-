# PLAN — RoomStage without Shizuku ("capture, don't redirect")

**Owner request, verbatim:** *"What's isuue with Shizuka is , the payment apps aren't running, and can you build without
this problem... My routine apps are Instagram and its lite , brave,newtube ,stash a music player"*, then
*"stash FM ,Checked screen recording , I can hear sounds from all . so if its feasible how will you plan"*.

**STATUS: N1-N7 ARE ALL BUILT AND GREEN ON GITHUB (run 51671595858, commit ba4906c). One build, one APK.

**Status of the feasibility question: SETTLED BY DEVICE TEST (EXECUTED BY THE OWNER, reported to me).**
The owner ran the built-in screen recorder with device audio on their own phone and confirmed **audible sound
from every one of their apps: Instagram, Instagram Lite, Brave, NewPipe, Stash FM.** That recorder uses the same
public API this plan uses (`MediaProjection` + `AudioPlaybackCapture`), so capture of those five apps on their
device is demonstrated, not predicted.

**Consequence: Developer Options and Shizuku can be switched off permanently once this ships, which removes the
payment-app problem at its root.**

---

## 0. What I found in the code that reframes the whole request (EXACT SOURCE)

`source/app/src/main/java/in/roomstage/cinema/CaptureScope.java` hard-codes the only apps the current capture
route will accept:

```
PACKAGES={"com.google.android.youtube","com.google.android.apps.youtube.music",
          "com.stash.app","com.stash.app.debug",
          "com.mochyy.mochymusic","com.mochyy.mochymusic.debug",
          "com.mochyy.mochymusic.profileable","com.mochyy.mochymusic.fast"}
```

`CaptureScope.create()` throws `SecurityException("Unknown capture scope")` for anything else, and the file's own
header says *"Never accepts an arbitrary target/package UID."*

**So of the owner's five apps, only Stash is capturable today — and Instagram, Instagram Lite, Brave and NewPipe
are not capturable AT ALL, even with Shizuku running.** The owner's problem is therefore twofold, and this plan
solves both:

1. Shizuku breaks their payment apps → remove the dependency.
2. Their main apps were never in the allowlist → make the app choice a real, user-driven list.

Note the deliberate security posture in `CaptureScope` is not deleted or weakened. The no-Shizuku route is a
**different and better-mediated mechanism**: the user picks the app, and Android's own consent dialog plus the
source app's own opt-in decide. The system, not RoomStage, is the gatekeeper. The Shizuku route keeps its
allowlist unchanged.

---

## 1. Architecture decision

**Today (Shizuku route, two processes):** app ⇄ socket ⇄ shell process. `ShellStream.java` runs under shell UID
2000 and uses hidden `AudioPolicy`/`AudioMix` classes to *redirect* an app's audio. Needs Shizuku → needs
Developer Options + wireless debugging → breaks payment apps.

**New (no-Shizuku route, ONE process):** system consent dialog → `MediaProjection` token →
`AudioRecord` built with `AudioPlaybackCaptureConfiguration` → **the existing DSP chain, unchanged**
(`BinauralEnhanced.Processor` → `MasterDynamics` → `DialogueClarity`) → `AudioTrack`.

Because it feeds the *same* renderer, the sound must be identical — and that is proved, not asserted:
**`RendererFingerprint` and `Ship1OutputFingerprint` must stay bit-identical.**

---

## 2. Work items — small, each measured, each with a test

**N1 — DONE, 56/56. Pure, host-testable core first: `CaptureRoute.java` + `CaptureRouteTest.java`.**
API gating (`available(api)` true only for API ≥ 29; `minSdk` stays 26); the scope model for the new route
(user-chosen packages → UIDs, `addMatchingUid`, usage in {MEDIA, GAME, UNKNOWN}); the rule that
`addMatchingUsage` and `excludeUsage` may never be combined (Android throws `IllegalStateException`); and the
capture state machine `IDLE → CONSENT_PENDING → CONSENT_GRANTED → SERVICE_STARTING → CAPTURING → STOPPED`,
encoding the Android 14+ ordering **consent first, then start the foreground service, then `getMediaProjection`**,
with tests proving the illegal orderings are rejected. No Android classes → runs on the host JVM like
`SceneNumbersTest 51/51`.

**N2 — DONE. In-process capture: `PlaybackCaptureStream.java` (NEW FILE).**
48 kHz stereo `AudioRecord` in 512-sample blocks into the same `dsp.process(...)` call, then `AudioTrack`.
**New file only — `AudioEngine.java` and `ShellStream.java` stay byte-frozen**, so `verify-balanced.py` and the
`FROZEN` guard both stay satisfied without touching either.

**N3 — DONE. Manifest + service wiring.**
Add `RECORD_AUDIO`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`, and a service whose
`foregroundServiceType` includes `mediaProjection`. Prefer a **new** `CaptureService.java` so that
`StreamService.java` also stays byte-identical. Any edit to an existing shared file is declared in
`agents/SANCTIONED-CHANGES.md` with a measured before/after and both fingerprints re-measured.

**N4 — DONE. Consent flow and UI in `MainActivity`.**
Source chooser: **"Without Shizuku (recommended)"** / **"With Shizuku (only for apps that block capture)"**,
defaulting to the first on API ≥ 29. A per-app picker listing installed apps, which is how Instagram, Instagram
Lite, Brave and NewPipe get selected at all. Honest costs shown in the UI, not buried: consent each start,
persistent notification, stops on screen lock.

**N5 — DONE. Honest failure handling.**
API 26–28 → the no-Shizuku route is unavailable and says so plainly, Shizuku route remains. Source app opted out
or DRM → detected silence is reported as **"this app blocks capture; nothing RoomStage can do — use the Shizuku
route for this one"** rather than pretending to work.

**N6 — DONE, 29/29. Silence detector (host-testable).**
Measure RMS of the captured input; sustained digital silence while the source app is playing → raise the
"blocks capture" verdict with a number behind it. Tested on the host with synthetic silence and synthetic signal.

**N7 — DONE, 166 guards. Proof.**
New tests in `source/tests/`, **added to `run-local-suite.sh`'s brace list and run loop** (known trap: a new
app source file is otherwise never compiled). New guard in `check_fixes.py` per item. Both fingerprints must stay
`0209a877a8bb15507842953478677eef58f6a8116f3b65a8e79c509db323c5e7` and
`4dc08567020218be112c4c96ca81eafe2ecf42091896a0484d5b0e22355cc797`. CI green, one APK in `apk/` with the
signing-certificate warning repeated.

---

## 3. Honest costs and limits (disclosed up front, not discovered later)

- **Consent dialog on every start** of a capture session (Android 14+; the token is single-use).
- **A persistent notification** and, on Android 15+, a prominent status-bar chip while capturing.
- **Capture stops when the screen locks** (Android 15+ behaviour) — must be handled and offered for restart.
- **API 29 / Android 10 or newer only.** `minSdk` stays 26; on Android 8–9 the Shizuku route remains the only
  capture option and the UI must say so.
- **DRM content can never be captured** by this route (Widevine/protected streams produce silence).
- **Added latency of the capture → DSP → output round trip is UNMEASURED.** Google states the API "does not affect
  the latency of the app whose audio is being captured", which is about the *source* app, not our added path.
  To be measured and reported, not claimed.
- **Voice calls cannot be captured** — their audio usage is not MEDIA/GAME/UNKNOWN.
- **Owner's devices (supplied 2026-12-24): iQOO Z9 (Android 16), Xiaomi Pad 6 (Android 14), iQOO Neo 10R (Android 15).**
  All three are far above API 29, so this route is available on every device they own. vivo/iQOO and Xiaomi are
  both aggressive background managers: if the capture stops when the screen goes off, allow RoomStage background
  activity and set its battery use to unrestricted. That is an OEM setting, not a RoomStage fault.

## 4. Scope change, recorded at the owner's explicit direction

Standing correction G3 read: RoomStage's own performance, **not other apps on the device**. The owner has now
explicitly asked for capturing their other apps, so **G3 is amended at their instruction**: capturing and rendering
other apps' audio is in scope, in the owner's own device, at their explicit per-session consent. Everything else in
G3 stands.

This also **supersedes plan item 3.11 (F10 "choice of any media app, experimental, off")** — that item is now
delivered properly as the main line of this plan, and the 8-package allowlist limit is addressed by it.

**Build 3 items 3.2–3.10 are paused behind this** at the owner's instruction ("Clear me this 1st"). They resume
afterwards.

## 5. Order of work

N1 → N2 → N3 → N4 → N5 → N6 → N7, each committed as it lands, one APK at the end.
**Nothing here weakens peak protection, the numeric clamp, silence behaviour, the headphone-disconnect stop, or
any existing test, assertion or fingerprint.**
