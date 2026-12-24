# RoomStage Cinema — sound features and proposed improvements (DRAFT v0.1)

Date: 2026-12-24. Written by the orchestrator from **reading the source code only**.
**Status: proposal. Nothing here is verified by running or listening, and nothing here is implemented.**

Owner's words that this list answers (2026-12-24):
* Goal 1 — the most useful / must-have features for a system-wide surround sound simulator.
* Goal 2 — audio enhancements **without making the existing one worse**.
* Goal 3 — real hidden bugs in the performance of the RoomStage app itself: sound quality, volume,
  clarity, surround feel, 5.1 / 7.1 speaker placements, the buttons, the virtual speaker placements and
  presentation, the special effects. Not other apps on the device.

---

## Part A — the sound features that are ALREADY in the app, and where they are

On the main screen: the room picture at the top, the settings card below it, and the layout / preset
menu. (Taken from the code; the exact wording on screen may differ slightly — old labels are one of the
open findings.)

| What you see on screen | What it does to the sound | Where it lives in the code |
|---|---|---|
| **Background media effect** (on/off switch) | Turns the whole system-wide surround effect on or off for other apps' media sound | `MainActivity.requestSystemEffect()` → `StreamService` → `ShellStream.java` |
| **The room picture with speaker boxes** | This is where virtual speakers are placed. Drag a speaker = left/right/back/front. Two fingers = height. Tap to select. | `RoomView.java`, `Scene.java`, `room.glb` |
| **5.1-style Movie / 7.1-style** buttons | Lays out the virtual speakers as a 5.1 or 7.1 cinema layout and re-balances the sound between them | `Scene.movie()` + `BinauralEnhanced.prepareMovie()` |
| **Top Center** switch (in movie layouts) | Adds an overhead speaker feel and shifts some of the centre voice up to it | `Scene.topEnabled`, `BinauralEnhanced` |
| **Ambience steering** (pill) | **On by default.** Widens or narrows the surround part by itself, between −2 dB and +3 dB, following how wide the music currently is | `AmbienceSteerer.java` |
| **Surround difference level** (0–100) | How strongly the surround speakers are fed. Starting value 80 % | `Scene.width` → `BinauralEnhanced` |
| **Back share of surround budget** (0–50, in 7.1) | How much of the surround feed goes to the two back speakers instead of the two side ones | `Scene.rear` → `BinauralEnhanced` |
| **Dynamics** button | Loudness levelling: holds the sound near a fixed level, softens peaks, prevents harsh loudness jumps | `MasterDynamics.java` |
| **Dialogue** button | Dialogue clarity: makes voices clearer. **Works only in the 5.1 and 7.1 layouts** — it acts on the centre voice | `DialogueClarity.java` |
| **Level / Mute / Solo / Clear** per object | Per-speaker volume (−24…+6 dB), mute, solo | `Scene.gain()`, `MainActivity.renderCard()` |
| **Facing** slider (when "You" is selected) | Turns the virtual listener, so the room rotates around you | `Scene.facing` → `BinauralEnhanced.addDirection()` |
| **Head tracking + Recenter** | Uses the tablet's motion sensor so the front stays in front of you when you turn your head (sideways turning only) | `HeadTracker.java` |
| **Input routing** menu (layouts and presets) | Choose all objects / four corners / one object / 5.1-style / 7.1-style, save and load named presets | `MainActivity` routing menu, `Scene.encode()/decode()` |
| **Silence test** (in the background effect) | Plays the effect silently for about 2 seconds so you can hear whether the route is actually working | `ShellStream.pump()` |
| (no button) **The surround engine itself** | Turns ordinary left/right sound into sound arriving from the virtual speakers, using a measured ear-response table for real direction and height | `BinauralEnhanced.java` + `sadie-d1-grid.bin` |
| (no button) **Bass split** | Sends the deep part of the sound (below about 120 Hz) mostly to the front and the Bass bus, as in a real cinema | `BinauralEnhanced.prepareMovie()` |
| (no button) **Limiter / safety ceiling** | Stops the output from ever going into clipping, which would sound like crackling | `BinauralEnhanced`, `MasterDynamics` |
| (no button) **3D presentation** | Speaker boxes, beams from each speaker to you, the facing arrow, the overhead orb, the selection ring | `RoomView.java`, `room.glb` |

---

## Part B — PROPOSED IMPROVEMENTS (nothing here is built)

Rule that applies to every single item (owner's Goal 2): it must be **off by default or clearly
better**, and it must be **measured before and after**, so that the existing sound is never made worse.
Each item below will become a proper proposal card with the agent's prediction before any code changes.

### B1 — Sound enhancements (Goal 2), in the order I would do them

| # | What you would get | Why it is worth it | Risk to the existing sound |
|---|---|---|---|
| S1 | **Every change of a control becomes click-free** — mute, solo, level, layout, on/off all fade over about 50–100 ms instead of jumping | Removes small clicks and bumps you can hear when you press buttons | None — it only smooths what already happens |
| S2 | **Loudness-matched A/B** — a "hold to bypass" button, and on/off compared at the same loudness | The only fair way for you to judge "is this better or worse". Without it every judgement is fooled by "louder = better" | None — it is a listening tool |
| S3 | **Left/right balance and a centre-voice level control** in the 5.1 and 7.1 layouts | Fixing a centre that is too loud or too quiet is the most common complaint in cinema layouts | None while untouched (neutral by default) |
| S4 | **Dialogue clarity in ALL layouts**, not only 5.1 / 7.1, and adjustable per voice object | Today the button does nothing outside the two movie layouts | None while off (it is off by default today) |
| S5 | **Bass control**: Bass bus level, and a choice of where the deep part splits (80 / 120 Hz) | The Bass bus and the deep split already exist in the sound engine but you cannot adjust them | None while left at today's values |
| S6 | **Room size / speaker distance control** | Today the strength of the surround feel is fixed by one distance formula. A "room size" control lets you make the room bigger or closer without changing the loudness | Low — new control, starting value = today's behaviour |
| S7 | **A little delay on the surround and back speakers** (a few thousandths of a second, optional) | Widens the sense of space and separates front from back — the classic cinema trick | Low, but this one **must be measured and kept subtle**: too much blurs the sound. Off by default. |
| S8 | **Headphone crossfeed** (optional, small) | Takes the sound "out of your head" and makes long listening less tiring | Low, off by default |
| S9 | **Smoother direction changes** — cleaner blending between neighbouring directions in the ear-response table | Less colour change as a sound moves around you = clearer, more stable placement | Medium — this changes the core sound, so it is only done with a measured A/B and your ear |
| S10 | **Selectable loudness target and a "night" setting** | Keeps films from jumping from very quiet to very loud at night | None while at today's default |
| S11 | **Fade instead of cut** when the effect stops or another app takes over | No click, no sudden drop | None |

### B2 — Must-have features for a system-wide surround simulator (Goal 1)

| # | What you would get | Why it is a must-have |
|---|---|---|
| F1 | **Test tone on each virtual speaker** (press a speaker → soft noise comes from that speaker only) | The standard way to check a 5.1 / 7.1 layout by ear. Directly answers "are my speaker placements right?" |
| F2 | **Fix the speaker markers and the duplicate "Top Center"** — in 5.1-style the two unused objects are drawn as "SL"/"SR" while the real surrounds are drawn as "BL"/"BR"; and there are two different objects called "Top Center", one of which cannot be selected at all outside the cinema layouts | **Verified 2026-12-24** (see `11-findings-verified.md` 1.4 and 1.5). The position sliders are NOT missing — that earlier claim was wrong and is withdrawn. |
| F3 | **Warning when two speakers sit on the same spot** (and a fix for "Center mid" + "Bass bus") | Two speakers on one point is a real layout error, not a taste |
| F4 | **Speaker distance and angle shown as numbers** for the selected speaker | Lets you place speakers precisely and repeat a layout exactly |
| F5 | **Named seat positions** for "You" (centre sofa / left / right / custom) | In a real room nobody always sits in the middle |
| F6 | **Save, name, share and import presets** for the whole room, per headphone model you own | The layouts you like are your work; they should survive reinstalling and be shareable |
| F7 | **Quick on/off without opening the app** (quick-settings tile and/or notification action) | A system-wide effect you must open an app to switch off is a hazard |
| F8 | **Safe start**: come on at reduced level and rise, plus a maximum-level cap | Protects ears and headphones — a must for anything that sits in front of all sound |
| F9 | **A status panel**: what is being captured, from which app, whether steering / dynamics / clarity are acting right now, dropped sound blocks | Answers "why does it sound like this" without guessing |
| F10 | **Per-app choice for any music/video app**, not only eight named ones, with a clear list of what is and is not affected | "System-wide" should not secretly mean "these eight apps" |
| F11 | **Head tracking that also turns the picture**, plus an optional up/down movement | Today the sound follows your head but the drawn listener does not |
| F12 | **Repair the presentation** so the picture always matches the sound: selection ring under the object you selected, speaker height shown in 3D as in the simple view, FRONT / REAR labels that follow the camera, facing arrow that matches where the sound really comes from | Your "virtual speaker placements and presentation". Partly a defect fix (Goal 3), partly an improvement |
| F13 | **One clearly labelled control per effect**, with its real name and its real range, and a visible "what this does to the sound" line | Your "the buttons": today some labels do not describe what the control really changes |
| F14 | **Layout presets worth having**: 5.1, 7.1, 7.1 with height, wide stereo, four corners — each one fully balanced and tested | Your "5.1 / 7.1 speaker placements" |

### B3 — What I deliberately do NOT propose

* Anything about the performance of other apps on the device (owner's correction, 2026-12-24).
* Two claims made in the first version of this file were **wrong and are withdrawn** (2026-12-24, after the
  code was actually run): "Ambience steering is on by default" — it is **OFF** on a fresh install, and the
  app's own first-listen text says so; and "the position sliders are missing" — they exist. Everything in
  Part A and Part B is being re-checked against `agents/11-findings-verified.md` before it is proposed.
* Any change that makes the existing sound different without your approval.
* Anything from the Ultra files — out of scope for now.

---

## Part C — honest limits

* Everything above comes from reading code. No item has been run, measured or listened to.
* The order and the numbers are my proposal; **you decide what is built**.
* Nothing will be built until (1) the app's own code can be run and measured, and (2) you have picked
  the items. The prompt's rule stands: small pieces, each with a before-and-after measurement, and a
  clear "better / no change / worse, reverted" verdict.
* No listening judgement can be made from this workspace. The last word on sound quality, clarity and
  surround feel is always yours, on your own headphones.
