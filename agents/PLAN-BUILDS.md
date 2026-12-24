# THE PLAN — remaining goals delivered in TWO builds after the current one (2026-12-24)

Build 1 (current, SHIPPED): 7 defect fixes, both routes green, APK
`apk/RoomStage-Cinema-0.5.5-preview1-unsigned-key.apk`.

The two builds below deliver what is left of the owner's three goals. Every item is tested on its own,
on BOTH routes, before the next one is started.

## THE RULE THAT GOVERNS EVERY ITEM IN BOTH BUILDS
1. It compiles on the GitHub runner with a real JDK 17 and produces a real APK.
2. `source/run-tests.sh` still exits 0 — the repository's own suite, unchanged.
3. **RendererFingerprint is still `0209a877a8bb15507842953478677eef58f6a8116f3b65a8e79c509db323c5e7`
   and Ship1OutputFingerprint is still `4dc08567020218be112c4c96ca81eafe2ecf42091896a0484d5b0e22355cc797`.**
   In Build 2 this must hold ALWAYS. In Build 3 it must hold with every new control at its default
   (off / neutral) setting — that, and only that, is what "proved not to make the existing sound
   worse" means in this plan. Any item that cannot meet it is not shipped.
4. Every existing regression guard still holds, plus a new guard written for that item.
5. The whole local suite (21 programs) is re-run and passes.
6. Each item is reported with a before/after NUMBER, or explicitly as "presentation only — proved by
   the unchanged fingerprints plus the exact source line".
7. Each build ends with an APK committed to `apk/` and a written report against the owner's goals.

## BUILD 2 — "everything that is broken, fixed; and everything that only changes the picture"
**Property: Build 2 does not change the shipped sound at all.** Both fingerprints must be bit-identical
at the end of Build 2, with no exceptions.

### Part A — the 6 remaining verified faults (Goal 3)
| # | Fault | The fix | Acceptance test |
|---|---|---|---|
| 2.1 | Selecting "You" draws the 3D selection ring under Front Left (`RoomView.java:641` `sel=selected<8?selected:2`) | draw the ring under the listener, at its own position | new guard: the ring position for selected==LISTENER is the listener's, not object 2 |
| 2.2 | Every 3D speaker box is hard-coded to y=0.23 (`RoomView.java:639`) while the 2D view uses the real height | use `sc.y[i]` | new guard: no literal `.23f` in the cabinet transform; both views read the same `Scene.y[]` |
| 2.3 | The "Top Center · ON/OFF" pill only selects, it never toggles (`MainActivity.java:150`) | make it really toggle `topEnabled`, or caption it "select" — toggle, since it already shows ON/OFF | new guard: the pill's handler writes `scene.topEnabled`; fingerprint unchanged |
| 2.4 | Two fast taps on Effect can start it twice | a `starting` flag cleared when the service reports in | new guard: a second start while starting is refused |
| 2.5 | The drawn facing arrow ignores head tracking (`RoomView.java:262/319/636`) | add `headYawDeg` to the drawn facing | new guard: all three drawing sites include the head yaw |
| 2.6 | Out-of-date version strings: About "This 0.2.0 preview", `CINEMA-NOTES.txt` "0.10", `NOTICE.txt` "0.10" | correct them, and add a guard so they cannot drift again | new guard: the version strings the user sees all say the real version |

### Part B — Goal 1 features that need no change to the shipped sound
| # | Feature | Notes | Acceptance test |
|---|---|---|---|
| 2.7 | **F1 test tone on each virtual speaker** | tap a speaker, hear soft noise from that one alone. Silent unless explicitly playing | fingerprints unchanged at rest; a new host test proves only the chosen source is fed |
| 2.8 | **F4 distance and angle of the selected speaker as numbers** | read from `Scene`, shown under the sliders | numbers match a host computation from the same `Scene` |
| 2.9 | **F5 named seat positions for "You"** — centre sofa, left, right | three stored listener positions | each preset round-trips through `Scene.encode()`/`decode()` |
| 2.10 | **F13 clearly labelled controls with real ranges** | rename "Surround difference level"/"Width" and "Back share of surround budget"/"Direct stereo rear share" to say what they do; warn when 0 means silence | new guard on the label text; the measured numbers already in the findings doc become the on-screen ranges |
| 2.11 | **F14 layout presets** — 5.1, 7.1, 7.1 with height, wide stereo, four corners | each is a plain `Scene` configuration, no new DSP | each preset round-trips; the default room is unchanged |
| 2.12 | **F9 status panel** — what is captured and from which app, what is acting on the sound right now | reads state that already exists | panel fields are all populated from real state, none invented |

## BUILD 3 — "the sound enhancements" (Goal 2), each off by default, each measured
**Property: with every new control at its default, both fingerprints are still bit-identical.** The
enhancements only change anything when the owner turns them on.

| # | Enhancement | Default | Acceptance test |
|---|---|---|---|
| 3.1 | **S2 hold-to-bypass, loudness-matched A/B** — built FIRST, because it is the tool the owner needs to judge every other item in this build | off | bypass path is bit-exact; loudness of the two paths measured equal within 0.1 dB |
| 3.2 | **S1 click-free control changes** — mute, solo, level and layout changes fade instead of jumping | on, but must be proved bit-identical when nothing is changing | new host test: no sample-to-sample step above threshold when a control changes; steady state bit-identical |
| 3.3 | **S3 left/right balance + centre-voice level in 5.1 and 7.1** | neutral (0 dB, centre 0 dB) | fingerprint unchanged at neutral; measured effect at the extremes |
| 3.4 | **S4 Dialogue clarity in all layouts, plus per voice object** | off | fingerprint unchanged when off; measured dB per layout when on |
| 3.5 | **S5 Bass bus level + selectable split 80 / 120 Hz** | neutral, current split | fingerprint unchanged at neutral; measured response at both splits |
| 3.6 | **S6 room size / speaker distance control** | neutral | fingerprint unchanged at neutral; surround level measured at both ends, total loudness measured unchanged |
| 3.7 | **S10 night setting + choice of loudness target** | current target (-18 dBFS) | fingerprint unchanged at the current target; measured target and limiter behaviour at each choice |
| 3.8 | **S11 fade instead of cut when the effect stops** | on | measured fade length; no step in the output |
| 3.9 | **F8 safe start (rise quietly) + maximum volume cap** | cap off | measured rise curve; the cap really limits the peak |
| 3.10 | **F7 on/off from a quick-settings tile** | n/a | toggles the same state as the in-app switch |
| 3.11 | **F10 choice of any media app** (experimental, OEM-dependent) | off | clearly labelled experimental; no change when off |

**Deliberately NOT in Build 3, and why:**
- **S9 smoother direction blending in the ear table** — it touches the core sound. The owner's own
  rule: only with a measured comparison and their ear. It will be PREPARED as a measured A/B and put in
  front of the owner, not shipped.
- **S7 surround/back delay** and **S8 headphone crossfeed** — built only if their measurements come out
  clean and off-by-default; otherwise they stay measured proposals.
- Anything about other apps' performance (owner's G3 correction) and anything Ultra.

## ORDER OF WORK
Build 2 items 2.1 -> 2.12 one at a time, then Build 3 items 3.1 -> 3.11 one at a time.
After every single item: both routes green, fingerprints checked, guards updated, one line reported.
If any item cannot meet the rule, it is reported as refused, with the reason and the measurement.
