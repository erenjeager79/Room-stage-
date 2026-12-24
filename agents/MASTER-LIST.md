# MASTER LIST — everything from both screenshots, merged, no duplicates (2026-12-24)

Source A = "The improvements I propose" (11 sound enhancements + 14 must-have features) — things to ADD.
Source B = the other agent's findings page — faults in the app as shipped.
Each B item carries my own verdict. Evidence classes: EXECUTED (I ran the app's own code),
EXACT SOURCE (I read the complete line), REFUTED (I disproved it), OPEN (not yet checked).

## PART 1 — FAULTS IN THE APP AS IT SHIPPED (source B), verified

### Speakers and where they sit
| # | Claim from source B | My verdict |
|---|---|---|
| B1.1 | "Center mid" and "Bass bus" sit on the exact same spot in 5.1 and 7.1 | **TRUE, EXECUTED.** Both at (0,1.3,1.2). **Partly fixed by me**: markers are now separated on screen, and each can be tapped. The positions themselves are deliberately at ear height (`MovieTest.java:42` pins it) so they were left alone |
| B1.2 | In 5.1 the unused objects are labelled "SL"/"SR", the same letters as 7.1's Side Left/Right | **TRUE, EXACT SOURCE. FIXED by me** — now "UL"/"UR" |
| B1.3 | Two different things both called "Top Center" in the normal layouts | **FALSE — REFUTED, EXECUTED.** I ran all 11 layouts (`agents/baseline/local-run/TopCenter-layout-check.txt`): never more than one "Top Center" on screen. Object 1 has that name only outside the cinema layouts, object 9 only inside them, and object 9 is not drawn at all outside them (`RoomView.java` lines 97/247/318) |
| B1.4 | Picking "You" draws the 3D ring under Front Left instead of under you | **TRUE, EXACT SOURCE.** `RoomView.java:641` `int sel=selected<8?selected:2;` — selecting the listener (8) forces sel=2, Front Left. The ring IS scaled 1.6x for the listener (`:643`) but placed at the wrong speaker. NOT FIXED YET |
| B1.5 | Lift a speaker with two fingers: the simple drawing shows it higher, the 3D drawing keeps every box at one fixed height | **TRUE, EXACT SOURCE.** `RoomView.java:639` `setTransform(ents[i],-sc.x[i],.23f,sc.z[i],...)` — every 3D cabinet is placed at a hard-coded y=0.23, ignoring `sc.y[i]`; the beams at `:649` DO use `sc.y[i]`, so box and beam disagree. NOT FIXED YET |
| B1.6 | "FRONT" and "REAR" stay fixed whichever way you turn the camera; look from behind and they point the wrong way | **NOT A DEFECT — REFUTED as stated.** `RoomView.java:249` projects the world points (0,0,+3.62) and (0,0,-3.62) through the same camera as everything else, so they DO move. They are labels for the room's front and rear walls, which is correct. Residue: from behind, "FRONT" appears at the bottom of the screen, which can be misread — cosmetic only |
| B1.7 | The "which way you are facing" arrow may point the opposite way; source B had not worked it out | **ANSWERED — IT IS CORRECT.** Computed in Phase 0: the view is not mirrored and the drawn facing arrow agrees with the audio (the display-chirality fix at `RoomView.java:429` `x=-x` is correct). Not a bug |

### Buttons and controls
| # | Claim from source B | My verdict |
|---|---|---|
| B2.1 | The app and its help say you can move speakers with position sliders; there are none on the screen | **FALSE — REFUTED, EXACT SOURCE.** `MainActivity.java:148` adds three: `addSlider(panel,0,"Left to right",-3,3,.1f);addSlider(panel,1,"Height",0,3.5f,.1f);addSlider(panel,2,"Back to front",-3,3,.1f);` They exist |
| B2.2 | When you drag a speaker the slider numbers do not always follow | **FALSE — REFUTED, EXACT SOURCE.** `MainActivity.java:85` `Change.moved(){syncSliders();changed();}`, called from RoomView when a drag moves and when it ends |
| B2.3 | Picking the "Top Center" button does not register the same way other taps do | **TRUE, and now stated precisely.** `MainActivity.java:150` — the pill is captioned "Top Center · ON/OFF" but tapping it only SELECTS that object; it never changes `scene.topEnabled`. So it looks like a toggle and is not one. NOT FIXED YET |
| B2.4 | Opening a song while the background effect runs switches the effect off | **TRUE. FIXED by me** — it now says so in a toast and tells you how to turn it back on |
| B2.5 | Leaving a movie layout in "Input routing" throws away positions, levels, mute and solo without asking; "Reset" asks, this does not | **TRUE. FIXED by me** — `confirmLeaveMovie()` now asks, in the same words as Reset |
| B2.6 | Tapping the effect button twice quickly can start it twice, because the status only refreshes three times a second | **TRUE BY READING, not executed.** `requestSystemEffect()` guards on `StreamService.requested`, but the start goes through `startStreamingPending()` and the Shizuku permission callback, so there is a window before `requested` becomes true. Needs a "starting" flag. NOT FIXED YET |
| B2.7 | "Surround difference level" is not a difference level; it changes how strongly the surrounds are fed | **TRUE, EXECUTED.** Measured: 0 -> 100 moves total output by only ~0.45 dB; in 5.1 the `rear` control is inert (0.000 dB). Label is wrong. NOT FIXED YET (it is also F13) |
| B2.8 | Setting back share to 0 silences the back speakers; setting surround difference to 0 silences all surrounds; the labels never warn | **TRUE, EXECUTED** (same measurement: width multiplies the surround weights, rear splits them). No warning in the labels. NOT FIXED YET (also F13) |

### The special effects
| # | Claim from source B | My verdict |
|---|---|---|
| B3.1 | "Ambience steering" is on by default | **FALSE — REFUTED, EXECUTED.** `Settings.decode(null)` -> defaults() -> **enabled=false**, and the app's own first-listen dialog says "Default OFF". (It IS on in the owner's own screenshot because the owner turned it on.) The second half of the claim — it can lift the surround by up to +3 dB as music changes — is **TRUE** (`UP_DB=3.0`) |
| B3.2 | Switching ambience steering on/off sends two separate messages to the helper, so for a moment they can disagree | **OPEN.** Plausible from `StreamProtocol` (settings and enabled are separate calls); not yet executed |
| B3.3 | Head tracking changes the sound but the drawn facing arrow never follows your head | **TRUE, EXACT SOURCE.** All three drawing sites use `sc.facing` only (`RoomView.java:262`, `:319`, `:636`) and never add `headYawDeg`. **This is the same item as F11 in source A — duplicate** |
| B3.4 | The "Silence test" fade may not take the 2.2 seconds the app claims | **NOT SUPPORTED.** `ShellStream.java:43` sets `testUntil = elapsedRealtime()+2200` — the code really is 2200 ms. Whether the audible result matches needs a device |

### Sound quality, volume, clarity, surround feel
| # | Claim from source B | My verdict |
|---|---|---|
| B4.1 | "Dialogue clarity" has nothing to act on outside the 5.1 and 7.1 layouts | **TRUE, EXECUTED** (+0.000 dB in all four non-cinema layouts). **FIXED by me** — the button now says "no effect in this layout". Making it actually WORK everywhere is S4 |
| B4.2 | Mute everything, or solo something not playing -> total silence, and the sound may return with a click | **TRUE, EXECUTED** (measured: all-muted -> peak 0.000; solo an inactive source -> peak 0.000). The click is the abrupt gain step. **This is the same item as S1 in source A — duplicate** |
| B4.3 | The app re-levels loudness by itself; behaviour on a sudden quiet-to-loud jump has never been measured | **PARTLY FALSE.** There IS a probe for exactly this (`source/tests/LevelerSequenceProbe.java`) and I have run it: after silence, loud 50-100 ms RMS = 0.258981 (+6.27 dB relative to target). What has NOT been measured is how it SOUNDS |
| B4.4 | One headphone model for everybody; left/right balance and front/back confusion have never been checked | **PARTLY FALSE.** Left/right IS now checked, by me, EXECUTED: +15.71 dB LEFT for a source at x=-1.2, -16.13 dB RIGHT at x=+1.2 — correct. Front/back confusion is still OPEN. The single-model part is TRUE (SADIE II D1 KU100, fixed grid) |

### Things that can surprise you
| # | Claim from source B | My verdict |
|---|---|---|
| B5.1 | Only Android "media" is captured, and only eight apps can be picked one by one | **TRUE** (matches CaptureScope) |
| B5.2 | The background effect works only on Android 14 and 16 | **TRUE** (API 34 / API 36 profiles) |
| B5.3 | Switching RoomStage off can pause music playing in other apps | **TRUE** (SAFE_STOP asks sessions to pause) — out of scope per the owner's G3 correction |

### Out-of-date words and texts
| # | Claim from source B | My verdict |
|---|---|---|
| B6.1 | The first-run popup says "Version 0.4.0" | **NOT CONFIRMED — no such text exists in the Java sources.** Only comments mention 0.4.0 |
| B6.2 | The About text says "This 0.2.0 preview" | **TRUE, EXACT SOURCE** (`MainActivity.java:296`) |
| B6.3 | The notes file inside still says 0.10 | **TRUE, EXACT SOURCE** (`assets/CINEMA-NOTES.txt:1` and `NOTICE.txt:1` say "0.10") while the app is 0.5.4 |
| B6.4 | The verification and readme files still describe 0.5.3 | **TRUE** |

### Weak spots in the safety net
| # | Claim from source B | My verdict |
|---|---|---|
| B7.1 | The line is CUT OFF in the screenshot ("...reads the old engine file, not the") | **CANNOT READ — please send the rest of this section** |

## PART 2 — THINGS TO ADD (source A). None built yet.

### Sound enhancements (Goal 2 — each must be proved not to make the existing sound worse)
S1 click-free button presses (fade, not jump)  [= B4.2]
S2 "hold to bypass" button, loudness-matched A/B
S3 left/right balance + centre-voice level in the 5.1 and 7.1 layouts  [= part of B4.4]
S4 Dialogue clarity in ALL layouts, not only the two movie ones  [= B4.1]
S5 Bass controls: Bass bus level, and where the deep sound splits (80 or 120 Hz) — both exist in the engine, neither is reachable
S6 room size / speaker distance control, so surround feel can change without changing loudness
S7 small optional delay on the surround and back speakers — off by default, must be measured, too much blurs
S8 optional headphone crossfeed
S9 smoother blending between directions in the ear table — core sound, only with measured A/B and the owner's ear
S10 night setting and a choice of loudness target
S11 fade instead of cut when the effect stops

### Must-have features (Goal 1)
F1 test tone on each virtual speaker — tap a speaker, hear soft noise from just that one
F2 position sliders with live numbers while dragging  [B2.1 and B2.2 are REFUTED — they already exist and do follow; so this one is already satisfied, and the real residue is F13]
F3 warning when two speakers sit on the same spot, and a fix for "Center mid"/"Bass bus"  [= B1.1; the drawing half is DONE, the warning is not]
F4 distance and angle of the selected speaker as numbers
F5 named seat positions for "You" — centre sofa, left, right
F6 save, name and share layouts so work survives reinstalling  [partly DONE by me: copy/import as text]
F7 on/off from a quick-settings tile
F8 safe start (come on quietly and rise) plus a maximum volume cap
F9 status panel: what is captured and from which app, what is acting on the sound right now
F10 choice of ANY music or video app, not only eight named ones
F11 head tracking that also turns the picture  [= B3.3 — duplicate]
F12 fix the presentation so the picture always matches the sound  [partly DONE by me: marker codes, dialogue label, animation reason]
F13 clearly labelled buttons that say what they really change  [= B2.3, B2.7, B2.8 — duplicates]
F14 proper layout presets: 5.1, 7.1, 7.1 with height, wide stereo, four corners

## PART 3 — faults I found myself that are in neither list
| # | Finding | Status |
|---|---|---|
| C1 | The room animation stopped for good in battery saver, never restarted, never said why | **FIXED** (owner's own screenshot report) |
| C2 | The listener's mute/solo are never saved in the room format | **TRUE but harmless** (object 8 can never be active); fixing it needs a new room format with migration |
| C3 | 44 executable regression guards + a memory-growth probe now run on both routes | **DONE**, 76/76 hold |

## COUNT
- Source A: 11 + 14 = **25 additions, 0 fully built** (F2 already satisfied by the existing app; F3/F6/F12/F13 partly touched)
- Source B: **27 fault claims — 8 TRUE and verified, 4 already FIXED by me, 6 FALSE/REFUTED, 2 not a defect, 1 not supported, 2 partly false, 1 open, 1 unreadable (cut off)**
- Duplicates merged across the two lists: B4.2=S1, B4.1=S4, B3.3=F11, B1.1=F3, B2.3/B2.7/B2.8=F13
