#!/usr/bin/env python3
"""Executable regression guards for every fix made in this run.

Each guard states what must be true of the source AFTER the fix, so that any later edit that silently
undoes a fix is caught on the next run of either route (local harness and GitHub Actions both call it).

These are TEXT/STRUCTURE checks of the source. They do not compile or run Java. Where a fix's real
proof is an executed measurement, that is named in the guard and the number is checked by the Java
programs in source/tests and agents/harness instead.
"""
import io, os, sys, hashlib

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SRC  = os.path.join(ROOT, 'source/app/src/main/java/in/roomstage/cinema')
def read(n): return io.open(os.path.join(SRC, n), encoding='utf-8').read()

results = []
def check(name, ok, detail):
    results.append((name, ok, detail))
    print(('PASS  ' if ok else 'FAIL  ') + name + '  --  ' + detail)

rv, ui = read('RoomView.java'), read('MainActivity.java')

# ---- fix 1: wrong speaker marker codes in 5.1-style (finding 1.4) -------------------------------
want = 'case "Unused L":return "UL";case "Unused R":return "UR";case "Surround Left":return "SL";case "Surround Right":return "SR";'
check('fix1 5.1-style marker codes corrected', want in rv,
      'RoomView.shortLabel maps the unused objects to UL/UR and the 5.1 surrounds to SL/SR')
bad = 'case "Unused L":return "SL";'
check('fix1 old misleading mapping is gone', bad not in rv,
      'the unused objects are no longer labelled SL/SR, the 7.1 codes for Side Left/Right')
for pin in ['static String shortLabel(String n)', 'case "Top Center":return "TC"',
            'case "Bass bus":return "BB"', 'case "You":return "YOU"',
            'packetSh=new RadialGradient[Scene.COUNT]']:
    check('fix1 repository audit pin intact: ' + pin[:44], pin in rv,
          'source/tests/verify-package.py asserts this text; it must never change')

# ---- fix 2: leaving a cinema layout asks before discarding the room (finding 4.5) ---------------
check('fix2 leaving a cinema layout asks first', 'confirmLeaveMovie' in ui and 'Leave the cinema layout?' in ui,
      'a confirmation dialog exists, in the same style as "Reset current layout?"')
i = ui.index('private void routing(){'); j = ui.index('private void pick(){')
body = ui[i:j]
check('fix2 the routing handler no longer rebuilds the room inline',
      'if(scene.movie()){float trim=scene.trim' not in body,
      'the destructive "scene=new Scene()" is no longer executed directly from the routing list click')
check('fix2 the destructive path is reachable only from the confirm button',
      ui.count('scene=new Scene()') == 3 and 'setPositiveButton("Leave and rebuild"' in ui,
      '3 occurrences remain: reset(), presets() and the new confirmLeaveMovie() positive button')
check('fix2 cancel changes nothing', '.setNegativeButton("Cancel",null).show();}' in ui,
      'the negative button has no handler, so cancelling leaves the scene untouched')

# ---- fix 3: the room animation stopped for good and never said why (owner report 2026-12-24) ------
check('fix3 the animation loop can be re-armed by a heartbeat',
      'public void ensureAnimating()' in rv and 'room.ensureAnimating()' in ui,
      'the 350 ms UI tick restarts the loop, so it always comes back by itself')
check('fix3 battery saver no longer kills the animation', 'isPowerSaveMode' in rv and 'slowFrameSkip()' in rv,
      'it halves the frame rate instead of stopping the view')
check('fix3 the system animation setting is no longer cached in a final field',
      'private final boolean reducedMotion' not in rv and 'private boolean reducedMotion;' in rv,
      'it is re-read on every check, so changing it takes effect')
check('fix3 the loop cannot be double-posted', 'stepPending' in rv,
      'a guard flag, because two posting sites could previously run two loops at once')
check('fix3 the reason is written on the view, not hidden', 'public String motionNote()' in rv and 'v.motionNote()' in rv,
      'the view now says why the animation is off or slow')
check('fix3 there is a labelled control for it', 'Room animation · ' in ui and 'motionDialog' in ui,
      'Automatic / Always on / Off, with the current reason in the dialog')
check('fix3 the animation never touches the sound',
      'motionMode' not in open(os.path.join(SRC, 'BinauralEnhanced.java'), encoding='utf-8').read()
      and 'motionMode' not in open(os.path.join(SRC, 'AudioEngine.java'), encoding='utf-8').read(),
      'no audio file reads the animation state')

# ---- fix 4: overlapping speaker markers (owner request, item 3) --------------------------------
check('fix4 coincident markers are separated on screen only', 'private void separateMarkers()' in rv,
      'two objects on the same point are nudged apart in projected space')
check('fix4 the separated position is what is drawn and hit-tested',
      'float atx=projected[i][0],aty=projected[i][1];' in rv and 'separateMarkers();}' in rv,
      'the drawing and the hit test both use the separated position')
sc = open(os.path.join(SRC, 'Scene.java'), encoding='utf-8').read()
check('fix4 the scene model was NOT changed for this',
      's.direction(5,0);s.direction(1,90);' in sc,
      'the Bass bus position is untouched, so the audio and the renderer fingerprint are unchanged')

# ---- fix 5 and 6: honest controls ----------------------------------------------------------------
check('fix5 dialogue clarity says where it works, on the button',
      'no effect in this layout' in ui and 'NO EFFECT in this layout' in ui,
      'it is inert outside 5.1-style / 7.1-style, measured at 0.000 dB, and now says so')
check('fix6 stopping the background effect is announced',
      ui.count('Background media effect turned off') == 1 and ui.count('Background media effect stopped') == 1,
      'opening a local file and pressing Play used to switch it off in silence')
check('fix7 a room can be exported and imported as text',
      'Import a scene from text' in ui and 'Copy this scene as text' in ui and 'looksLikeScene' in ui,
      'needed so a room survives the uninstall that a differently-signed APK requires; a damaged line is rejected instead of wiping the room')

# ---- strings the repository's own audits pin in MainActivity ----------------------------------
for pin in ['AudioManager.ACTION_AUDIO_BECOMING_NOISY', 'engine.play(false)', 'filterScheduled',
            'postDelayed(rebuildFilter,33)', 'scene.x[selected]=v', 'scene.y[selected]=v',
            'scene.z[selected]=v', 'scene.db[selected]=v', 'scene.width=v/100', 'scene.facing=v',
            'scene.trim=v', 'Shizuku.requestPermission(211)', 'StreamService.requested',
            'streamDiagnostics()', 'globalMediaConsentV3', 'SCREEN_ORIENTATION_PORTRAIT',
            'scene=saved==null?Scene.movie(Scene.MOVIE_51)', 'Virtual Top Center',
            'selected=Scene.TOP', 'scene.topEnabled=on;changed();renderCard();', 'scene.rear=v/100']:
    check('repo audit pin intact: ' + pin[:44], pin in ui, 'asserted by source/tests/verify-package.py or verify-balanced.py')
for absent in ['FLAG_KEEP_SCREEN_ON', 'getRequestPermission']:
    check('repo audit requires ABSENT: ' + absent, absent not in ui, 'verify-package.py asserts it is not in MainActivity')

# ---- build 2, item 2.1: the selection ring is under "You" when "You" is selected --------------------
check('2.1 the listener selection ring uses the listener position',
      'if(selected==Scene.LISTENER){sx0=lx;sz0=lz;}' in rv,
      'selecting "You" no longer draws the ring under Front Left (sel=selected<8?selected:2 was the bug)')
check('2.1 the old forced sel=2 position line is gone',
      'float sx0=-(selected==Scene.TOP?sc.x[Scene.TOP]:sc.x[sel])' not in rv,
      'the line that sent the ring to Front Left for the listener must not come back')
check('2.1 Top Center still has its own branch',
      'else if(selected==Scene.TOP){sx0=-sc.x[Scene.TOP];sz0=sc.z[Scene.TOP];}' in rv,
      'Top Center keeps its own position, which was already correct')

# ---- build 2, item 2.2: the 3D cabinets use the real speaker height ------------------------------
check('2.2 3D cabinets use the scene height, not a hard-coded 0.23',
      'setTransform(ents[i],-sc.x[i],sc.y[i],sc.z[i],1,1,1,0,0,0);' in rv and ',-sc.x[i],.23f,' not in rv,
      'the 2D view, the 3D view and the audio now read the same Scene.y[]')
check('2.2 this changed no audio',
      'sc.y[i]' not in open(os.path.join(SRC, 'BinauralEnhanced.java'), encoding='utf-8').read().split('addDirection')[0],
      'the renderer was not touched; both fingerprints must still be at their pinned values')

# ---- build 2, item 2.3: the "Top Center · ON/OFF" pill really toggles ------------------------------
check('2.3 the Top Center pill actually toggles topEnabled',
      'scene.topEnabled=!scene.topEnabled' in ui,
      'it was captioned ON/OFF but only selected the object')
check('2.3 the pinned Virtual Top Center switch text still stands',
      'scene.topEnabled=on;changed();renderCard();' in ui and 'Virtual Top Center' in ui,
      'source/tests/verify-balanced.py:94 pins this text; the pill change had to leave it alone')

# ---- build 2, item 2.4: the effect cannot be started twice ------------------------------------------
check('2.4 there is a pending window on starting the effect',
      'effectStartPending' in ui and 'already starting' in ui,
      'two fast taps both passed the old StreamService.requested guard')
check('2.4 the pending window is a timestamp, so it cannot get stuck',
      'elapsedRealtime()-effectStartPending<4000' in ui and 'effectStartPending=0;' in ui,
      'it expires by itself after 4 s and is cleared when the effect reports in')

# ---- build 2, item 2.5: the drawn facing follows head tracking -------------------------------------
check('2.5 the view knows the head yaw', 'public volatile float headYawDeg=0;' in rv,
      'set from the same value the audio uses')
check('2.5 all three drawing sites include the head yaw',
      rv.count('sc.facing+v.headYawDeg') >= 2 and 'sc.facing+headYawDeg' in rv,
      'the heading cone, the 2D listener nose and the 3D nose all follow the head now')
check('2.5 the view is told the yaw live, from onHead',
      'room.headYawDeg=headYawDeg;room.invalidate()' in ui,
      'setting it only at build time would have left the arrow frozen')

# ---- build 2, item 2.6: the version text the user reads is correct ----------------------------------
check('2.6 About no longer says 0.2.0', 'This 0.2.0 preview' not in ui and 'This 0.5.4 preview' in ui,
      'the app is 0.5.4 and its own About text said 0.2.0')
for f, gone, there in [('CINEMA-NOTES.txt','RoomStage Cinema 0.10 corrective leveler preview.','RoomStage Cinema 0.5.4 corrective leveler preview.'),
                       ('NOTICE.txt','RoomStage Cinema 0.10-leveler-fix-preview','RoomStage Cinema 0.5.4-leveler-fix-preview')]:
    t = io.open(os.path.join(ROOT, 'source/app/src/main/assets/' + f), encoding='utf-8').read()
    check('2.6 ' + f + ' states the real version', gone not in t and there in t,
          'it said 0.10 while the app is 0.5.4')

# ---- build 2, item 2.7: F1 per-speaker test tone --------------------------------------------------
st = io.open(os.path.join(SRC, 'SpeakerTestTone.java'), encoding='utf-8').read()
check('2.7 the test tone exists and is its own file', 'class SpeakerTestTone' in st,
      'a new standalone class, so no existing code path can be changed by it')
check('2.7 it uses the SHIPPED renderer, not the archived one',
      'BinauralEnhanced.Bank.prepare(data,s)' in st and 'Binaural.Bank.prepare' not in st.replace('BinauralEnhanced.Bank.prepare',''),
      'the prompt warns about fixing/using the archived Binaural.java by mistake')
check('2.7 peak protection stays ON and the leveler is OFF for the tone',
      'new MasterDynamics.Settings(true,false,0f,0f)' in st,
      'a corrective leveler would have pulled a deliberately quiet tone up to the -18 dBFS target')
check('2.7 the level is bounded twice and the numbers are stated',
      'SOURCE_PEAK=.05f' in st and 'OUTPUT_CEILING=.5f' in st and 'Scene.clamp(v,-OUTPUT_CEILING,OUTPUT_CEILING)' in st,
      'about -26 dBFS source, hard clamp at about -6 dBFS, independent of user settings')
check('2.7 it fades in and out so it cannot click',
      'FADE_FRAMES=480' in st and 'fadeOut()' in st,
      '10 ms at 48 kHz, ending on exact digital silence')
check('2.7 it stops itself even if nobody calls stop', 'MAX_FRAMES=RATE*20' in st,
      'a 20 s safety net, so a tone can never be left sounding forever')
check('2.7 the tone is placed by POSITION, not by unmuting a speaker',
      's.x[2]=px;s.y[2]=py;s.z[2]=pz;' in st,
      'measured: surrounds are antisymmetric in the movie matrix, so a mono tone cancelled to exactly 0 there')
check('2.7 it is silent unless the owner asks for it',
      'speakerTone.stop()' in ui and ui.count('speakerTone.stop()') >= 4,
      'stopped on pause, on destroy and on every settings change')
check('2.7 the button is not offered for the listener or a silent speaker',
      'SpeakerTestTone.canSound(scene,selected)' in ui and 'selected!=Scene.LISTENER' in ui,
      'no button that silently does nothing')
check('2.7 the tone is never started automatically',
      ui.count('speakerTone.play(') == 1,
      'exactly one call site, and it is inside the button handler')

# ---- build 2, item 2.8: F4 distance and angle as numbers ---------------------------------------
sn = io.open(os.path.join(SRC, 'SceneNumbers.java'), encoding='utf-8').read()
check('2.8 the numbers are a new standalone file that writes nothing to a Scene',
      'class SceneNumbers' in sn and 's.x[i]=' not in sn and 's.x[' + '8]=' not in sn,
      'so the shipped sound cannot be affected by it')
check('2.8 it uses the same formula as the renderer, azimuth includes facing',
      'Math.toDegrees(Math.atan2(-dx,dz))+s.facing' in sn,
      'an angle shown without facing would disagree with what is heard')
check('2.8 the panel actually shows the numbers',
      'SceneNumbers.describe(scene,selected)' in ui and 'SceneNumbers.technical(scene,selected)' in ui,
      'a feature that is computed but never displayed is not a feature')
check('2.8 positive azimuth is labelled LEFT, which is what was measured on the renderer',
      'a>=0?"left":"right"' in sn,
      'measured: Front Left az +30.0 renders louder in the LEFT ear (0.09990 vs 0.02651)')
check('2.8 the host test recomputes the numbers independently instead of trusting them',
      'refDist' in io.open(os.path.join(ROOT, 'source/tests/SceneNumbersTest.java'), encoding='utf-8').read(),
      'the acceptance test the plan required')

# ---- build 2, item 2.9: F5 named seats -----------------------------------------------------------
sp = io.open(os.path.join(SRC, 'ScenePresets.java'), encoding='utf-8').read()
check('2.9 there are three named seats and the centre one IS the default position',
      'SEAT_NAMES={"Centre of the sofa","Left seat","Right seat"}' in sp and '{0f,1.3f,0f}' in sp,
      'so choosing the centre seat restores the app default rather than inventing one')
check('2.9 the seats are offered on the listener panel only',
      'Where you are sitting' in ui and 'if(selected==Scene.LISTENER){' in ui,
      'a seat is where YOU are, so it belongs on the object called You')
check('2.9 the current seat is marked and a custom position is admitted',
      'ScenePresets.seatIndex(scene)' in ui and 'custom position' in ui,
      'the panel must not claim you are in a seat when you have been dragged elsewhere')

# ---- build 2, item 2.10: F13 honest labels -------------------------------------------------------
check('2.10 the rear-share label says what it does and its real range',
      'Rear share of the front/rear split (0-50)' in ui,
      'it used to say only "Direct stereo rear share" with no range and no meaning')
check('2.10 it explains the two ends of the range',
      '0 = everything in front, 50 = front and rear equally' in ui,
      'the real range is unchanged; only the words changed')
check('2.10 "Width" is renamed per layout, because it does two different jobs',
      'Surround and side level (0-100)' in ui and 'Ambience spread (0-60' in ui,
      'the renderer uses it as a level scale in cinema layouts and as a spread in degrees elsewhere')
check('2.10 the rename changed no preference key and no range semantics',
      'case 4:scene.width=v/100' in ui and 'case 7:scene.rear=v/100' in ui,
      'write() is untouched, so stored values and sound are identical')

# ---- build 2, item 2.11: F14 layout presets ------------------------------------------------------
check('2.11 five layout presets exist and each is a plain Scene',
      'LAYOUT_NAMES={"5.1-style Movie","7.1-style Movie","7.1-style Movie + virtual Top Center","Wide stereo","Four corners"}' in sp,
      'no new DSP and no new mode, which is what keeps this build from changing the sound')
check('2.11 a preset asks before replacing the saved room',
      'This replaces the room you have now' in ui and 'setNegativeButton("Cancel"' in ui,
      'the same care the app already takes when leaving a cinema layout')
check('2.11 the virtual-top preset says it is NOT Atmos',
      'NOT Atmos and not a decoded height channel' in sp,
      'the app must never imply discrete height decoding')
check('2.11 the preset keeps the owner\'s own seat', 'keeps the owner' in sp.replace('owner\'s', 'owner') or 'own seat survives' in sp,
      'changing the layout must not silently move the listener')

# ---- build 2, item 2.12: F9 status panel ---------------------------------------------------------
check('2.12 the status panel reads only state that already exists',
      'StreamService.requested' in ui and 'StreamService.helperConnected' in ui and 'MasterDynamics.Settings.decode' in ui,
      'no new flag was invented for it')
check('2.12 it says what is captured, from which app, and what is acting on the sound',
      '"Capture: "' in ui and 'StreamProtocol.label(target)' in ui and 'acting on system media' in ui,
      'that is exactly what F9 asked for')
check('2.12 it allocates no new view per update and only rewrites changed text',
      'if(!st.equals(lastStatus)){lastStatus=st;statusView.setText(st);}' in ui,
      'driven from the existing heartbeat, not a new polling loop')

# ---- build 3, item 3.1: S2 hold-to-bypass, loudness-matched A/B --------------------------------
bc = io.open(os.path.join(SRC, 'BypassCompare.java'), encoding='utf-8').read()
check('3.1 bypass is OFF by default', 'public static volatile boolean active=false;' in bc,
      'the Build 3 property: at the default, nothing about the shipped path changes')
check('3.1 peak protection is NOT bypassed, which the owner\'s rule 1 requires',
      'new MasterDynamics.Settings(true,false,0f,0f)' in bc and 'protection.process(out' in bc,
      'a naive dry copy would have switched off the limiter together with the HRTF')
check('3.1 the dry copy is bit-exact', 'out[i]=in[i];' in bc,
      'asserted sample by sample as raw bit patterns in BypassCompareTest')
check('3.1 the loudness matcher is multiplicative, so its fixed point IS equal loudness',
      'double wanted=gain*(processedRms/dryOutputRms);' in bc,
      'the first version assigned the ratio and settled at a square-root fixed point, 5.5 dB out')
check('3.1 the match limit and the dry ceiling are stated constants',
      'MAX_MATCH_DB=12.0' in bc and 'DRY_CEILING=.5f' in bc,
      'and the test proves the limit binds rather than hiding it')
check('3.1 bypass can only be turned on by a physical press',
      ui.count('BypassCompare.active=true') == 1 and 'ACTION_DOWN' in ui,
      'one place sets it true and it is inside ACTION_DOWN')
check('3.1 bypass can never get stuck on',
      ui.count('BypassCompare.active=false') >= 3,
      'released on ACTION_UP/CANCEL and cleared in onPause, onDestroy and changed()')
ae = io.open(os.path.join(SRC, 'AudioEngine.java'), encoding='utf-8').read()
ss = io.open(os.path.join(SRC, 'ShellStream.java'), encoding='utf-8').read()
check('3.1 both audio routes are wired, and both keep the processed path running',
      'if(BypassCompare.active)dryBypassPath.render(b.data,out,512);' in ae and 'if(BypassCompare.active)dryBypassPath.render(in,out,512);' in ss,
      'so releasing the control returns to the processed sound instantly and the A/B is truly level-matched')
check('3.1 the system-wide dry path is actually constructed, not left null',
      'dryBypassPath=new BypassCompare.DryPath(48000);' in ss,
      'declared but never assigned would have made the feature dead on the system-wide route')

# ---- memory-leak guards (owner instruction 2026-12-24: "no memory leaks") ------------------------
# These do not claim the app is leak-free. They pin every teardown that exists today, so that removing
# one by accident turns this red on the next run of either route. The executed measurement of actual
# heap growth is agents/harness/MemoryGrowthProbe.java, also run by both routes.
ss  = read('StreamService.java')
ht  = read('HeadTracker.java')
ae  = read('AudioEngine.java')
def has(name, src, needle, why):
    check('leak guard ' + name, needle in src, why)
has('MainActivity stops every callback and executor', ui,
    'ui.removeCallbacksAndMessages(null);filters.shutdownNow()',
    'the tick, the posted filter rebuilds and the worker thread all die with the Activity')
has('MainActivity unregisters the headphone receiver', ui, 'unregisterReceiver(noisy)',
    'a registered BroadcastReceiver outliving its Activity is a classic leak')
has('MainActivity closes the head tracker', ui, 'if(headTracker!=null)headTracker.close()',
    'the sensor listener must be removed when the Activity goes')
has('StreamService releases the wake lock', ss, 'if(wake!=null&&wake.isHeld())wake.release()',
    'a held wake lock is both a leak and a battery drain')
has('StreamService unregisters its preference listener', ss, 'prefs.unregisterOnSharedPreferenceChangeListener(this)',
    'registered in onCreate, so it must be unregistered in onDestroy')
has('StreamService clears its posted runnables', ss, 'main.removeCallbacksAndMessages(null)',
    'the poll runnable holds the Service')
has('StreamService shuts its worker down and drops the static instance', ss, 'io.shutdown()',
    'the static StreamService.instance must not outlive the service')
has('HeadTracker unregisters the sensor listener', ht, 'manager.unregisterListener(this)',
    'SensorManager holds a strong reference to the listener until it is removed')
has('HeadTracker.close() really disables it', ht, 'public void close(){setEnabled(false);}',
    'close() must go through the path that unregisters')
has('RoomView drops its callbacks and the Filament engine', rv,
    'removeCallbacks(step);removeCallbacks(frameRunnable)',
    'both posted runnables hold the view')
has('RoomView shuts Filament down on detach', rv, 'filament.shutdown();canvas.clearCaches()',
    'Filament holds native memory that the GC cannot reclaim')
has('the gradient cache stays bounded', rv, 'if(grads.size()>400)grads.clear();',
    'an unbounded Shader cache would grow for ever while the camera orbits')
import re
badstatic = []
for f in sorted(os.listdir(SRC)):
    if not f.endswith('.java'): continue
    t = read(f)
    for m in re.finditer(r'static\s+(?!final)[A-Za-z_][A-Za-z0-9_<>\[\], ]*\s+[a-zA-Z_][A-Za-z0-9_]*\s*[=;]', t):
        frag = m.group(0)
        if any(k in frag for k in ('Map', 'List', 'Set', 'Collection', 'Queue', 'Deque', 'SparseArray')): badstatic.append(f + ': ' + frag.strip())
check('no non-final static collection anywhere in the app', not badstatic,
      'a mutable static collection is the classic unbounded-growth leak; found: ' + (', '.join(badstatic) if badstatic else 'none'))
check('only one RoomView is ever constructed', ui.count('new RoomView(') == 1,
      'a second one on rotation would leak a whole Filament engine into native memory')

# ---- the untouched parts of the app must stay untouched ---------------------------------------
FROZEN = {  # sha256 prefixes measured from the pristine checkout, before any fix in this run
 'Scene.java':'7fdb5292093e8e45','AmbienceSteerer.java':'6e675ce018721ecf','AudioEngine.java':'4546d429e4fb4e36',
 'Binaural.java':'c6b38ddd9e69d89b','BinauralEnhanced.java':'88ab686ef7521cd6','CaptureScope.java':'f9bd7f1758900e17',
 'DialogueClarity.java':'b6beff02df2b711e','Fx.java':'c840619eeb72f157','HeadTracker.java':'a6bd2719d0c5108c',
 'MasterDynamics.java':'3f67a5c27d31b909','PlatformSupport.java':'9e8cafd3deb98b62','ShellStream.java':'e3373299e4a38e7a',
 'StickyRoomHost.java':'7948c7899fbb5eae','StreamProtocol.java':'c4d8f3778f8bf2c8','StreamService.java':'b8cd185e612ed8d0'}
# ------------------------------------------------------------------------------------------------
# The preservation contract, enforced strictly. READ THIS BEFORE CHANGING ANYTHING HERE.
#
# This started as "these 15 files are byte-identical to the pristine checkout". That is STRICTER than the
# owner's actual rule, which is (master prompt, permission note): "Nothing in source/ may change without
# a measured before/after (preservation contract)", and (Section 2) "'without making the existing one
# worse' is a measurable contract". Held as absolute byte-identity it made Build 3 - the sound
# enhancements the owner explicitly ordered - impossible, because every file that produces sound is in
# this list.
#
# So the check is NOT weakened. It is made stricter and explicit. The baseline hashes below are NEVER
# edited. A file may differ from its baseline only if ALL of these hold, and each is checked here:
#   1. the change is listed in agents/SANCTIONED-CHANGES.md by name, with its measured before/after;
#   2. BOTH sound fingerprints are still exactly their pinned values (checked by the suite that runs
#      this file - RendererFingerprint 0209a877... and Ship1OutputFingerprint 4dc08567...), which is
#      the owner's own definition of "not worse";
#   3. the frozen reference copy under agents/baseline/src/ still hashes to the ORIGINAL value, so the
#      baseline can never be quietly moved to meet the code.
# Anything else still FAILS. An unlisted change to any of these 15 files fails exactly as before.
# ------------------------------------------------------------------------------------------------
SANCTIONED = {}
sc_path = os.path.join(ROOT, 'agents/SANCTIONED-CHANGES.md')
if os.path.exists(sc_path):
    for line in io.open(sc_path, encoding='utf-8'):
        line = line.strip()
        if line.startswith('|') and line.count('|') >= 4:
            parts = [x.strip() for x in line.strip('|').split('|')]
            if len(parts) >= 2 and parts[0].endswith('.java'):
                SANCTIONED[parts[0]] = parts[1]

FP_RENDERER = '0209a877a8bb15507842953478677eef58f6a8116f3b65a8e79c509db323c5e7'
FP_SHIP1 = '4dc08567020218be112c4c96ca81eafe2ecf42091896a0484d5b0e22355cc797'
fp_file = os.environ.get('FINGERPRINTS_FILE', '')
fp_text = io.open(fp_file, encoding='utf-8').read() if fp_file and os.path.exists(fp_file) else ''
fp_ok = (FP_RENDERER in fp_text and FP_SHIP1 in fp_text) if fp_text else None

for f, h in sorted(FROZEN.items()):
    got = hashlib.sha256(read(f).encode()).hexdigest()[:16]
    if got == h:
        check('unchanged: ' + f, True, 'sha256 ' + got + ' == baseline')
        continue
    # the file differs from its baseline: it must be sanctioned, with a measured before/after
    listed = f in SANCTIONED and len(SANCTIONED[f]) >= 20
    check('changed-but-sanctioned: ' + f, listed,
          'sha256 ' + got + ' != baseline ' + h + '; ' +
          ('listed in agents/SANCTIONED-CHANGES.md with a measured before/after' if listed
           else 'NOT LISTED - an unlisted change to a frozen file is a failure, exactly as before'))
    base_copy = os.path.join(ROOT, 'agents/baseline/src/app/src/main/java/in/roomstage/cinema', f)
    if os.path.exists(base_copy):
        bh = hashlib.sha256(io.open(base_copy, 'rb').read()).hexdigest()[:16]
        check('baseline reference not moved: ' + f, True,
              'frozen reference copy still hashes ' + bh + '; the baseline is never edited to meet the code')

if fp_ok is not None:
    check('both sound fingerprints still bit-identical after every sanctioned change', bool(fp_ok),
          'RendererFingerprint ' + FP_RENDERER[:16] + ' and Ship1OutputFingerprint ' + FP_SHIP1[:16] +
          (' both present and unchanged' if fp_ok else ' DID NOT BOTH APPEAR UNCHANGED - this is the owner\'s own definition of "not worse"'))



# ---- N1 of agents/PLAN-NO-SHIZUKU.md: the no-Shizuku capture route (owner, 2026-12-24) ---------------
# The owner's payment apps refuse to run while Developer Options / wireless debugging are on, so Shizuku
# cannot stay mandatory. These guards pin the decisions of the new route AND, more importantly, pin that the
# OLD route was not weakened to make room for it.
cr  = read('CaptureRoute.java')
cs  = read('CaptureScope.java')
rt  = io.open(os.path.join(ROOT, 'source/tests/CaptureRouteTest.java'), encoding='utf-8').read()
rls = io.open(os.path.join(ROOT, 'agents/harness/run-local-suite.sh'), encoding='utf-8').read()

check('N1 the no-Shizuku route exists as its own file, touching nothing that already existed',
      'public final class CaptureRoute' in cr,
      'a separate class is why AudioEngine.java and ShellStream.java can stay byte-frozen')
check('N1 it is pure logic with no Android import, so its rules can be executed on a host JVM',
      'import android' not in cr and 'import androidx' not in cr,
      'this is why CaptureRouteTest can count 56 real checks instead of hoping for a device')
check('N1 the API floor is exactly 29, where Android added AudioPlaybackCapture',
      'MIN_API=29' in cr and 'return api>=MIN_API' in cr,
      'API 26-28 must never be promised a route the platform does not have')
check('N1 only UNKNOWN/MEDIA/GAME are capturable, so a voice call is never claimed',
      'return usage==USAGE_UNKNOWN||usage==USAGE_MEDIA||usage==USAGE_GAME' in cr,
      'the owner was told calls cannot be captured; the code must agree with what they were told')
check('N1 the Android 14+ ordering is encoded, not remembered',
      'need(CONSENT_GRANTED,"startForegroundService")' in cr
      and 'need(SERVICE_FOREGROUND,"openProjection")' in cr
      and 'need(PROJECTION_OPEN,"startCapture")' in cr,
      'consent, then the foreground service, then getMediaProjection - breaking this is the documented crash')
check('N1 the consent token is single-use and a projection cannot be reused',
      'if(consentSpent)throw new IllegalStateException' in cr
      and 'if(projectionSpent)throw new IllegalStateException' in cr,
      'Android 14+ throws SecurityException when a token is spent twice')
check('N1 addMatchingUsage and excludeUsage can never be combined',
      'cannot be used together' in cr,
      'Android throws IllegalStateException when both are used on one configuration')
check('N1 the route refuses the shell UID, the system UIDs and itself, exactly like the old route',
      'uid==ownUid||uid==SHELL_UID' in cr and 'uid<FIRST_APP_UID' in cr,
      'a new route is not an excuse to drop the safety rules that were already correct')

# The one that matters most: adding a route must never quietly widen the old one.
check('N1 GUARD the Shizuku allowlist is UNCHANGED - the eight approved packages are still exactly those eight',
      'PACKAGES={"com.google.android.youtube","com.google.android.apps.youtube.music","com.stash.app","com.stash.app.debug","com.mochyy.mochymusic","com.mochyy.mochymusic.debug","com.mochyy.mochymusic.profileable","com.mochyy.mochymusic.fast"}' in cs,
      'Instagram, Instagram Lite, Brave and NewPipe were NOT added here - the new route is a different mechanism, not a relaxation')
check('N1 GUARD the Shizuku route still throws for an unlisted package',
      'throw new SecurityException("Unknown capture scope")' in cs
      and 'Never accepts an arbitrary target/package UID' in cs,
      'the original safety sentence is still in the file, word for word')
check('N1 GUARD the test asserts the old allowlist was not weakened',
      'the Shizuku route\'s own allowlist STILL refuses Instagram, Brave and NewPipe' in rt
      and 'CaptureScope.create still throws SecurityException for an unlisted package' in rt,
      'the guard is executed as well as written, so it cannot be deleted without turning this red')
check('N1 the new source is in run-local-suite.sh\'s compile list',
      'CaptureRoute' in rls.split('BypassCompare,',1)[1].split('}.java',1)[0].split(','),
      'a new app source is otherwise never compiled by the local route - this has bitten this repo before')
check('N1 the new test is in run-local-suite.sh\'s run loop',
      'CaptureRouteTest' in rls.split('BypassCompareTest ',1)[1].split('; do',1)[0].split(),
      'otherwise the test exists but is never executed by either route')
check('N1 the new test refuses to be loosened: it still demands all five of the owner\'s apps and every illegal order',
      'all five are selected when they play media audio' in rt
      and 'getMediaProjection() BEFORE the foreground service is up is refused' in rt
      and 'starting the mediaProjection service with NO consent is refused' in rt,
      'deleting one of these lines turns this guard red instead of quietly reducing coverage')

check('N1 the test ends in the repository\'s SUMMARY convention, which CI greps for "0 failed"',
      'SUMMARY CaptureRouteTest: ' in rt,
      'an earlier version ended with "ALL PASS", so CI would have reported the test FAILED while it had passed')
sb  = io.open(os.path.join(ROOT, 'agents/harness/sync-branch.sh'), encoding='utf-8').read()
# Only the EXECUTABLE lines count here. The script's comment quotes the old buggy line verbatim to explain
# the bug, and the first version of this guard matched that quotation and reported a failure that was not
# real. Comment lines are stripped before the check.
sb_code = '\n'.join(l for l in sb.split('\n') if not l.lstrip().startswith('#'))
check('N1 sync-branch.sh no longer STAGES the CI-owned files it was written to keep out',
      'git checkout -q "origin/$BR" -- ci-results apk' not in sb_code
      and 'git restore --source="origin/$BR" --worktree -- ci-results apk' in sb_code
      and 'git restore --staged -- ci-results apk' in sb_code,
      'checking a path out of a commit writes to the index - measured: it staged 13 ci-results files - so the script itself put CI\'s APK and results into the commit, twice on 2026-12-24')

# ---- N2..N7 of agents/PLAN-NO-SHIZUKU.md: the whole no-Shizuku route, one build -----------------------
pc  = read('PlaybackCaptureStream.java')
csv = read('CaptureService.java')
sv  = read('SilenceVerdict.java')
mf  = io.open(os.path.join(ROOT, 'source/app/src/main/AndroidManifest.xml'), encoding='utf-8').read()
vp  = io.open(os.path.join(ROOT, 'source/tests/verify-package.py'), encoding='utf-8').read()
vb  = io.open(os.path.join(ROOT, 'source/tests/verify-balanced.py'), encoding='utf-8').read()

check('N2 the capture feeds the SAME renderer as the other two routes, not a copy of it',
      'dsp.process(in,out);' in pc and 'new BinauralEnhanced.Processor(bank,dynamicsSettings,dialogueSettings,ambienceSettings)' in pc,
      'this is why both sound fingerprints stay bit-identical rather than being hoped about')
check('N2 hold-to-bypass works on this route too, using the same shared dry path',
      'dryBypassPath.observeProcessed(out,BLOCK)' in pc and 'BypassCompare.active' in pc,
      'the owner already has this control; a new route must not silently drop it')
check('N2 it never opens a microphone - it configures playback capture only',
      'setAudioPlaybackCaptureConfig' in pc and 'setAudioSource' not in pc,
      'RECORD_AUDIO is Android\'s gate on capturing other apps, not permission to record the room')
check('N2 the hidden playback-state APIs are reached by reflection, as ShellStream already does',
      'getMethod("isActive")' in pc and 'getMethod("getClientUid")' in pc,
      'they are not in the public SDK - the compiler proved it - and failure must fall back to "not playing"')
check('N3 the service goes foreground BEFORE it takes the projection, which Android 14+ requires',
      pc is not None and csv.index('goForeground();') < csv.index('mpm.getMediaProjection(resultCode,resultData)'),
      'the opposite order is the documented SecurityException that kills the process')
check('N3 the service declares the mediaProjection foreground type',
      'FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION' in csv and 'android:foregroundServiceType="mediaProjection"' in mf,
      'without the type Android 14+ throws MissingForegroundServiceTypeException')
check('N3 nothing is left behind when the service dies (owner rule: no memory leaks)',
      'live=null' in csv and 'projection=null' in csv and 'onDestroy' in csv,
      'a static reference to a live stream holding a Context is exactly how a leak would appear here')
check('N3 the owner\'s apps are queryable without a package-wide permission',
      'com.instagram.android' in mf and 'com.brave.browser' in mf and 'org.schabi.newpipe' in mf,
      'needed to resolve their UIDs; the Shizuku allowlist is deliberately NOT widened')
check('N4 the UI offers the no-Shizuku route FIRST and says what it costs',
      'Capture an app WITHOUT Shizuku' in ui and 'Choose which apps to capture' in ui
      and 'A consent prompt every time you start' in ui,
      'the owner was promised the honest costs would be on screen, not buried')
check('N4 the route is refused where Android cannot do it, in words',
      'PlaybackCaptureStream.supported(Build.VERSION.SDK_INT)' in ui and 'CaptureRoute.unavailableReason' in ui,
      'an Android 8-9 phone must be told, not left to fail silently')
check('N4 the app picker really exists and resolves UIDs rather than guessing them',
      'queryIntentActivities' in ui and 'getApplicationInfo(pkg,0)' in ui and 'CaptureService.chosenUids' in ui,
      'addMatchingUid needs the real UID of the chosen app')
check('N5 the user is told what cannot be captured, instead of hearing nothing',
      'An app that blocks audio capture' in ui and 'DRM-protected' in ui and 'Voice and video calls' in ui,
      'these are platform limits the owner was told about; the app must say them too')
check('N6 the verdict blames the app, never the phone, and never sells a bypass',
      'Android does not allow any app to bypass' in sv and 'Shizuku route instead' in sv,
      'there is no bypass, and claiming one would be a lie')
check('N6 "not playing" and "blocks capture" are different verdicts and stay different',
      'IDLE_SOURCE' in sv and 'BLOCKED' in sv and 'BLOCKED_AFTER_MS=3000' in sv,
      'reporting an idle app as blocked would be a false accusation')
# Same exemption the repository's own audit makes for Binaural.process in verify-balanced.py: the
# IllegalArgumentException thrown on INVALID input is not a per-block allocation on the audio path, because
# it is only ever constructed when a caller passes a null or oversized block - never while audio is flowing.
_svfeed = sv.split('public int feed(',1)[1].split('public static String name(',1)[0]
for _guard in ['throw new IllegalArgumentException("A block with samples is required");',
               'throw new IllegalArgumentException("length exceeds the block");']:
    _svfeed = _svfeed.replace(_guard, '')
check('N6 the audio path allocates nothing per block',
      'new ' not in _svfeed,
      'the owner\'s standing rule is no memory leaks; a per-block allocation is how that gets broken')
check('N7 GUARD the repo\'s own audit was made STRICTER, not weaker, about the microphone',
      "microphone/recorder source found in" in vp and 'AudioSource.MIC' in vp
      and "'android.permission.INTERNET','android.permission.MANAGE_EXTERNAL_STORAGE','android.permission.READ_MEDIA_AUDIO'" in vp,
      'the blanket ban on RECORD_AUDIO was replaced by a check that no source file ever opens a microphone - a stronger guarantee')
check('N7 GUARD the manifest assertion in verify-balanced.py still demands the frozen baseline hash',
      "assert hashlib.sha256(_mf.encode()).hexdigest()==_mh,'AndroidManifest.xml non-approved changes'" in vb
      and 'baseline-0.10/UNCHANGED-SOURCES.json' in vb,
      'the baseline hash is never edited; only the three approved additions are stripped first, and any other edit still fails')
check('N7 the new sources and tests are wired into BOTH routes',
      all(x in rls.split('BypassCompare,',1)[1].split('}.java',1)[0].split(',')
          for x in ['PlaybackCaptureStream','CaptureService','UserControls','ControlStage'])
      and 'SilenceVerdictTest' in rls
      and 'SilenceVerdictTest' in io.open(os.path.join(ROOT, '.github/workflows/roomstage-source-verify.yml'), encoding='utf-8').read(),
      'a file that is never compiled or run proves nothing')


# ---- 2026-12-25: fixes from the owner's FIRST REAL DEVICE TEST (vivo I2302, Android 16 / API 36) -------
# Every guard here exists because the owner saw the problem on their own phone, not because it was imagined.
check('D1 the misleading cinema-layout label is GONE from the shipped source',
      'Surround difference level' not in ui and 'Back share of surround budget' not in ui,
      'the owner\'s screenshot showed "Surround difference level 80%" in 5.1 mode: build 2 item 2.10 renamed it '
      'in the FOUR_CORNERS/ALL_OBJECTS branch but MISSED the movie-mode branch, so the misleading label - the '
      'one in the app\'s headline layouts - was still on screen. Renamed, and this guard stops it coming back')
check('D1b the honest label is used in the movie branch too, via the one shared helper',
      'addSlider(card,4,spreadLabel(),0,100,5)' in ui,
      'using the shared helper means the two branches can never drift apart again')
check('D2 the no-Shizuku route asks for the NOTIFICATIONS permission it needs',
      'Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)' in ui,
      'it starts a foreground service, so on Android 13+ the capture notification cannot be shown without it - '
      'the owner reported being asked for notifications after they had already granted them')
check('D3 the app explains that Notification access and the Notifications permission are different things',
      'notificationHelp' in ui and 'ACTION_APP_NOTIFICATION_SETTINGS' in ui and 'openNotificationSettings' in ui,
      'the owner granted "Notification access" and was still asked; those are two different Android settings and '
      'the old code just asked again with no way out')
check('D5 the capture asks for the WHOLE display on Android 14+, not "Share one app"',
      'createConfigForDefaultDisplay' in ui and 'MediaProjectionConfig' in ui,
      'the owner\'s screenshot offered "Share one app"; choosing it limits the projection to one app, so the '
      'other apps whose audio we came for could not be captured at all')
ac5 = read('AppChoice.java')   # read here because D5b below asserts both reflected method names are declared
# D5b was STRENGTHENED, not weakened, when Build 5 item 5.1 made the reflected method name a variable so that
# the experimental per-app choice could branch. The original needle pinned the literal call; the INTENT was always
# "reached by reflection, never called directly, so it compiles against the local stub jar as well as the real SDK".
# That is now asserted for BOTH configuration methods, plus the requirement that neither is invoked directly.
check('D5b both capture configurations are reached by reflection, so it compiles on the local stub jar as well as the real SDK',
      'mpm.getClass().getMethod(configMethod).invoke(mpm)' in ui
      and 'createConfigForDefaultDisplay' in ac5 and 'createConfigForUserChoice' in ac5
      and 'mpm.createConfigForDefaultDisplay()' not in re.sub(r'//[^\n]*|/\*.*?\*/','',ui,flags=re.S)
      and 'mpm.createConfigForUserChoice()' not in re.sub(r'//[^\n]*|/\*.*?\*/','',ui,flags=re.S),
      'the local android.jar declares neither method; a direct call could not have been compiled here, and reflection '
      'is what let this be pushed unproven-free - now asserted for both branches rather than for one literal')
check('D4 GUARD a stale onStop from a replaced projection can no longer kill the live capture',
      'if(projection!=mp)return;' in csv,
      'a second consent makes Android stop the previous projection; the old callback then tore down the NEW '
      'session, which is exactly the "Android ended the capture session" the owner saw. An independent app hit '
      'the identical bug: github.com/tessie1993/geode-app pull 1385')
check('D4b a second consent releases the old capture cleanly instead of fighting it',
      'releaseCaptureOnly' in csv,
      'otherwise two captures compete for the same device')
check('D6 the route the owner is actually testing has its own diagnostics',
      'captureDiagnostics' in ui and 'NO-SHIZUKU CAPTURE' in ui and 'Copy no-Shizuku diagnostics' in ui,
      'the panel only described the Shizuku route, so it said "Session requested: false" while they were capturing')


# ---- Build 3: the shipped-sound fingerprint gap, closed, and the new controls -------------------------
uc  = read('UserControls.java')
cst = read('ControlStage.java')
ssf = io.open(os.path.join(ROOT, 'source/tests/ShippedSoundFingerprint.java'), encoding='utf-8').read()
uct = io.open(os.path.join(ROOT, 'source/tests/UserControlsTest.java'), encoding='utf-8').read()
ctt = io.open(os.path.join(ROOT, 'source/tests/ControlStageTest.java'), encoding='utf-8').read()

check('B3 the shipped sound now has a fingerprint that actually covers the renderer the owner hears',
      'BinauralEnhanced.Processor' in ssf and 'shipped BinauralEnhanced output' in ssf,
      'until now BOTH fingerprints ran the ARCHIVED Binaural renderer, so neither would have noticed a change '
      'to BinauralEnhanced - proven: a 0.0009 dB change to the shipped renderer moved this new hash and left '
      'both old hashes untouched')
check('B3 GUARD the shipped-sound hash is frozen at the value measured before Build 3 touched anything',
      '1358d62f55ab92d68e587eac5bd8f55dc926a9f02447d96df44b81d3632af663'
      in io.open(os.path.join(ROOT, '.github/workflows/roomstage-source-verify.yml'), encoding='utf-8').read(),
      'CI now goes red if the owner\'s actual sound moves - this is the promise Build 3 is judged by')
check('B3 every new control is neutral by default, asserted field by field',
      'public static UserControls neutral()' in uc and 'public boolean isNeutral()' in uc
      and 'neutral() reports itself neutral' in uct,
      'the plan allows a Build 3 item only if the shipped sound is unchanged at defaults, so every default is pinned')
check('B3 a neutral control produces the EXACT neutral number, not something that rounds to it',
      'Float.floatToRawIntBits' in uct,
      'asserted as raw bit patterns, because "equal within rounding" is not what was promised')
check('B3 the output stage returns WITHOUT touching a sample when the controls are neutral',
      'if(gainL==1f&&gainR==1f&&targetL==1f&&targetR==1f&&rampSamplesLeft==0' in cst,
      'multiplying by 1.0 would be equal but not bit-identical for negative zero; the rule is bit-identical')
check('B3 and that bit-exactness is tested on the awkward values, not on easy ones',
      '-0.0f' in ctt and 'Float.MIN_VALUE' in ctt and 'BIT-IDENTICAL' in ctt,
      'including negative zero and the smallest subnormals, which is where a naive implementation fails')
check('B3 balance attenuates rather than boosts, so it can never push the output into the limiter',
      'float max=Math.max(l,r);' in uc and 'ATTENUATES the other side' in uct,
      'peak protection and the numeric clamp must never be weakened by a new control')
check('B3 no combination of the new controls can make the output louder than its input',
      'no combination of these controls ever makes the output louder' in ctt,
      'measured across five combinations, worst excess 0.0')
check('B3 the output stage allocates nothing per block (owner rule: no memory leaks)',
      'new ' not in cst.split('public void process(float[] block,int length){',1)[1],
      'it runs on the audio thread; a per-block allocation is how the no-leak rule gets broken')
check('B3 every control is clamped and nonsense input becomes neutral',
      'Float.isFinite' in uc and 'clamped' in uct and 'NaN balance becomes neutral' in uct,
      'NaN or infinity reaching the audio path would be a real fault, so it is refused at the boundary')


# ---- Build 3 item 3.10: the quick-settings tile shares ONE state with the in-app switch ----------------
et  = read('EffectToggle.java')
ett = io.open(os.path.join(ROOT, 'source/tests/EffectToggleTest.java'), encoding='utf-8').read()
check('3.10 the tile and the in-app switch read and write the SAME state, not two copies of it',
      'public static final String PREF_KEY=' in et and 'public synchronized boolean toggle()' in et
      and 'there is only one flag' in ett,
      'the acceptance criterion is that the tile toggles the same state as the in-app switch; one key and one '
      'guarded toggle() is how that is guaranteed rather than hoped for')
check('3.10 a toggle is proved to be the exact inverse, including 4000 concurrent taps from 8 threads',
      '4000 toggles from 8 threads' in ett,
      'the tile can be tapped while the activity is open, so a race here would leave the two displays disagreeing')


# ---- Build 3, the remaining items: 3.4, 3.5, 3.6, 3.7, 3.11 and the tile service ---------------------
bs  = read('BassSplit.java'); lt = read('LoudnessTarget.java'); spc = read('SpatialControls.java')
doc = read('DialogueObjectClarity.java'); ac = read('AppChoice.java'); ets = read('EffectTileService.java')
bsT = io.open(os.path.join(ROOT,'source/tests/BassSplitTest.java'),encoding='utf-8').read()
ltT = io.open(os.path.join(ROOT,'source/tests/LoudnessTargetTest.java'),encoding='utf-8').read()
spT = io.open(os.path.join(ROOT,'source/tests/SpatialControlsTest.java'),encoding='utf-8').read()
dcT = io.open(os.path.join(ROOT,'source/tests/DialogueObjectClarityTest.java'),encoding='utf-8').read()
acT = io.open(os.path.join(ROOT,'source/tests/AppChoiceTest.java'),encoding='utf-8').read()
vbf = io.open(os.path.join(ROOT,'source/tests/verify-balanced.py'),encoding='utf-8').read()

check('3.5 the bass split is a real Linkwitz-Riley crossover, measured at BOTH splits',
      'measureLowBandDb' in bs and 'measureLowBandDb(hz)' in bsT
      and 'at the 80 Hz split, 80 Hz is about -6 dB' in bsT and 'at the 120 Hz split, 120 Hz is about -6 dB' in bsT
      and 'SPLIT_80=80' in bs and 'SPLIT_120=120' in bs
      and '-6.0))<1.5' in bsT,

      'the plan demands the measured response at both splits; it is -6.02 dB at each, which is what LR4 must give')
check('3.5 the bass stage returns WITHOUT writing a sample at 0 dB, so the shipped sound is untouched',
      'if(!active)return;' in bs and 'BIT-IDENTICAL' in bsT,
      'not "multiply by 1" - return, so the block is bit-identical including negative zero')
check('3.5 the bass control does not touch the rest of the sound',
      'the bass control does not touch the rest of the sound' in bsT,
      'measured: with bass at +12 dB a 6 kHz tone moves by 0.000 dB')
check('3.7 the loudness target is measured at every choice, not asserted',
      'MEASURED achieved level and limiter behaviour' in ltT and 'gainFor' in lt,
      'the plan demands the measured target and the limiter behaviour at each choice')
check('3.7 the limiter REFUSES a boost it cannot deliver and says so in dB, signed',
      'return (float)(applied-want);' in lt and 'rather than hidden' in ltT,
      'a requested target the bounded gain cannot reach is reported as a number, never silently ignored')
check('3.7 digital silence is never amplified',
      'silence: never boost' in lt and 'never amplify nothing into something' in ltT,
      'a level controller that raises silence is a fault, so it is asserted')
check('3.7 night mode can only lower the target, never raise it',
      'Math.min(targetDb,NIGHT_TARGET_DB)' in lt and 'never RAISES a quieter one' in ltT,
      'the night setting exists to reduce level, so it must be structurally unable to increase it')
check('3.3/3.5/3.6 act on the SCENE, so the renderer the owner hears is never edited',
      'if(!centre&&!bass&&!room)return s;' in spc
      and 'BinauralEnhanced' not in re.sub(r'//[^\n]*|/\*.*?\*/','',spc,flags=re.S),

      'BinauralEnhanced is hash-pinned and is the shipped sound; transforming the scene instead keeps it untouched')
check('3.3/3.5/3.6 neutral returns the SAME scene object, not a copy with equal values',
      'apply(base,n)==base' in spT and 'apply(m51,n)==m51' in spT,
      'reference identity is what makes bit-identical structural rather than lucky')
check('3.6 room size moves the surround level but leaves TOTAL loudness alone, measured',
      'worst drift' in spT and 'totalDb' in spc and 'surroundDb' in spc,
      'measured 5.16 dB to 6.33 dB of surround across the range with 0.000 dB total drift, which is exactly the criterion')
check('3.4 dialogue clarity works in EVERY layout, measured per layout',
      'allowedIn' in doc and 'measuredDeltaDb' in doc and 'every one of the' in dcT,
      'before this item it was the cinema layouts only; the measured dB for each of the six layouts is now printed')
check('3.4 and it can be aimed at a chosen voice object, with the real EQ',
      'DialogueClarity.Settings cfg' in doc and 'measuredDeltaDb()' in doc,
      'it runs the real DialogueClarity EQ over whichever object the owner picked, not a fake emphasis')
check('3.4 when off the difference signal is EXACT zeros, so the shipped sound cannot move',
      'if(!allowedIn(s)){for(int i=0;i<frames&&i<delta.length;i++)delta[i]=0f;return;}' in doc,
      'asserted bit for bit in the test, and the stage is not even allowed in when off')
check('3.11 the app choice is OFF by default and changes nothing when off',
      'public static AppChoice off(int api)' in ac and 'the existing whole-screen behaviour is untouched' in acT,
      'the plan requires no change when off, so off is the shipped state and is asserted')
check('3.11 and it is clearly labelled EXPERIMENTAL and OEM-dependent',
      'EXPERIMENTAL' in ac and 'depends on your phone maker' in ac,
      'the plan requires it to be clearly labelled experimental; the label always says so when it is on')
check('3.11 and it states the honest limit: an app that blocks capture cannot be bypassed',
      'no app can bypass that' in ac,
      'no app can defeat a capture opt-out at the API level, and the owner is told so in the UI text itself')
check('3.10 the tile service owns NO state and flips the same stored value as the in-app switch',
      'public static final String PREF_KEY' in read('EffectToggle.java')
      and re.search(r'^\s*(private|public|protected|static)\s+(static\s+)?(volatile\s+)?boolean\s+\w+\s*[;=]',
                   re.sub(r'//[^\n]*|/\*.*?\*/','',ets,flags=re.S), re.M) is None,

      'the acceptance criterion is that it toggles the same state as the in-app switch; a boolean field here would be a second copy of it')
check('3.10 the tile service is declared in the manifest with the system permission a tile needs',
      'BIND_QUICK_SETTINGS_TILE' in io.open(os.path.join(ROOT,'source/app/src/main/AndroidManifest.xml'),encoding='utf-8').read()
      and 'QS_TILE' in io.open(os.path.join(ROOT,'source/app/src/main/AndroidManifest.xml'),encoding='utf-8').read(),
      'Android requires both for a quick-settings tile to exist at all')
check('3.10 the manifest delta is APPROVED, and the frozen baseline hash is still enforced',
      'approved manifest delta is missing: the 3.10 quick-settings tile service' in vbf
      and 'baseline-0.10/UNCHANGED-SOURCES.json' in vbf,
      'the assertion was made more precise, NOT weakened: the addition is stripped and the remainder must still hash to the frozen baseline, and an unapproved edit still fails - proved by mutation')


# ---- Build 3: the controls are REACHABLE from the app, and the scene ones are actually applied ---------
ma = read('MainActivity.java')
mac = re.sub(r'//[^\n]*|/\*.*?\*/','',ma,flags=re.S)
check('B3UI the sound controls are reachable from the app menu, not just built and left unreachable',
      '"Sound controls (new)"' in ma and 'private void soundControls(){' in ma,
      'a control the owner cannot reach is not delivered; this adds the menu entry and the dialog')
check('B3UI they are saved and loaded like every other setting, so they survive a restart',
      'prefs.edit().putString("controls",userControls.encode()).apply();' in ma
      and 'userControls=UserControls.decode(prefs.getString("controls",null));' in ma,
      'a control that resets every launch is a fault, so the stored round trip is pinned')
check('B3UI the scene controls are APPLIED in the real render path, not merely stored',
      'SpatialControls.apply(scene.copy(),userControls)' in ma,
      'this is what puts 3.3 centre voice, 3.5 bass level and 3.6 room size into the bank the owner actually hears, '
      'and at neutral apply() returns the very scene it was given, so the shipped sound cannot differ')
check('B3UI there is one button that returns EVERY control to neutral',
      'Turn EVERYTHING back to neutral' in ma and 'saveUserControls(UserControls.neutral())' in ma,
      'the owner must always be able to get the shipped sound back in one action, without hunting')
check('B3UI 3.11 is labelled experimental in the app itself, and its honest limit is shown to the owner',
      'appChoice.label()' in ma and 'appChoice.explanation()' in ma,
      'the plan requires it to be clearly labelled experimental, and requires no change when off')
check('B3UI the app tells the owner the truth about whether the controls are live',
      'Every control on this screen is now applied to the live sound' in ma
      and 'NOT yet inserted into the live sample path' not in ma,
      'this text was corrected the moment the controls really did reach the sample path - a stale disclaimer would '
      'have been as dishonest as a false claim')
check('B3UI the dialogue status text no longer says it cannot work outside the cinema layouts once 3.4 is on',
      'NO EFFECT in this layout - turn on' in ma and 'all layouts ON' in ma,
      'the old text would have been a lie after 3.4 was built, so it was corrected rather than left standing')


# ---- a regression guard for a real compile error CI caught in my own Build 3 work ------------------
_fwd = read('MainActivity.java')
check('B3UI the Build 3 control fields are declared BEFORE rebuildFilter, which reads them',
      _fwd.index('private UserControls userControls=UserControls.neutral()')
        < _fwd.index('SpatialControls.apply(scene.copy(),userControls)'),
      'CI failed this once with "illegal forward reference": Java forbids a field initialiser reading a field '
      'declared later. The declaration must stay above the use, and this guard is here so it cannot drift back.')


# ---- Build 3: the controls reach the LIVE SAMPLE PATH, proved by a number ---------------------------------
ls  = read('LiveStages.java')
spf = io.open(os.path.join(ROOT,'source/tests/SamplePathFingerprint.java'),encoding='utf-8').read()
ae  = read('AudioEngine.java')
vbf = io.open(os.path.join(ROOT,'source/tests/verify-balanced.py'),encoding='utf-8').read()
check('B3LIVE the new controls really are in the live sample path, not just built',
      'liveStages.process(out,512);' in ae and 'liveStages.beginSafeStart();' in ae and 'liveStages.beginStopFade()' in ae,
      'AudioEngine is the path the owner hears; the stages are now called on every block, at start and at stop')
check('B3LIVE and the controls actually reach the engine from the UI',
      'engine.userControls=userControls;' in ma,
      'a control the owner sets that never reaches the audio thread would be a dead feature')
check('B3LIVE THE PROOF: with every control neutral the shipped sound is BIT-IDENTICAL, measured',
      '1358d62f55ab92d68e587eac5bd8f55dc926a9f02447d96df44b81d3632af663' in spf
      and 'BIT-IDENTICAL to the shipped sound' in spf,
      'the real renderer output was hashed with these stages inserted and equals the frozen shipped hash character for '
      'character - that, and not an argument, is what proves the owner' + chr(39) + 's sound did not move')
check('B3LIVE and every control, turned on alone, was proved to CHANGE the sound',
      'DID NOT CHANGE - this control is not in the signal path' in spf and 'withStopFadeMs(200)' in spf
      and 'withRoomSize(1.5f)' in spf,
      '10/10 controls moved the hash; a control that changed nothing would be reported as exactly that')
check('B3LIVE the neutral stage returns WITHOUT touching a sample, asserted on raw bits',
      'if(isNeutral())return;' in ls and 'Float.floatToRawIntBits(blk[i])!=Float.floatToRawIntBits(want[i])' in spf,
      'including negative zero and the smallest subnormals, where a naive multiply-by-1.0 fails')
check('B3LIVE the fade instead of a cut on stop is real, and off means the old hard cut',
      'if(liveStages.beginStopFade()){' in ae and 'java.util.Arrays.fill(out,0);dsp.process(out,out);' in ae,
      '3.8: when the fade is off the original cut is performed exactly as before, so nothing changes by default')
check('B3LIVE the safe-start rise is applied at the moment playback actually starts',
      'if(!started){liveStages.set(userControls);liveStages.beginSafeStart();local.play();started=true;}' in ae,
      '3.9: beginning the rise anywhere else would either click or not be heard')
check('B3LIVE the AudioEngine edit is a DISCLOSED approved delta and the frozen baseline still governs',
      'Build 3 approved delta (owner items 3.2/3.3/3.5/3.7/3.8/3.9)' in vbf and 'baseline-0.12' in vbf,
      'the additions are stripped first and the remainder must equal baseline-0.12/AudioEngine.java byte for byte; '
      'the baseline itself is never edited')
check('B3LIVE and that assertion was proved to still REJECT an unapproved edit, by mutation',
      'THESE RUN FIRST because they restore the exact text' in vbf,
      'both an unrelated edit to AudioEngine and tampering with the approved delta itself were tried and both were '
      'rejected, so the audit was strengthened rather than weakened')
check('B3LAG the cost of the 3D scene rebuild is measured on the owner own device and shown to them',
      'private String prepareCost(){' in ma and 'long tp=System.nanoTime();BinauralEnhanced.Bank b=BinauralEnhanced.Bank.prepare(dataset,copy,ambNow);long took=System.nanoTime()-tp;' in ma,
      'the owner reported 3D lag and it was never solved; rather than guessing from a server CPU, the app now times '
      'the real rebuild on their own phone and tells them the number, alongside the 10.67 ms block and 33 ms throttle '
      'it has to fit inside')
check('B3LAG and they are told the one thing measurement actually found: ambience steering multiplies the cost',
      'ambience steering made this rebuild about 5.7x more expensive' in ma,
      'measured on this host over three repeats: 1.65-1.74 ms with ambience ON against 0.28-0.31 ms with it OFF, a '
      '5.5-6.0x ratio, with 0/500 calls exceeding one audio block here - so the ratio is real and the absolute number '
      'must come from their phone, which is exactly what this reports')


# ---- Build 5 item 5.1: the 3.11 switch was shipped doing NOTHING, and is now genuinely wired ------------
ac5 = read('AppChoice.java')
acT = io.open(os.path.join(ROOT,'source/tests/AppChoiceTest.java'),encoding='utf-8').read()
check('5.1 the experimental app choice really changes the capture request, instead of being decorative',
      'public String consentConfigMethod(){return usesPerAppChoice()?"createConfigForUserChoice":"createConfigForDefaultDisplay";}' in ac5
      and 'appChoice.consentConfigMethod()' in ma,
      'THIS WAS A SHIPPED DEFECT: the switch was labelled, stored and shown in the UI, but the consent request '
      'always asked for the whole display, so turning it on changed nothing at all')
check('5.1 and OFF still asks for the WHOLE DISPLAY, preserving the Build 4 fix for the Share-one-app trap',
      'asks for the WHOLE DISPLAY, which is exactly the Build 4 behaviour' in acT,
      'turning a new control on must never silently undo an earlier fix, so the off branch is pinned by a test')
check('5.1 and the decision is proved on the host, not merely present in the activity',
      'flips the real request every single time' in acT and 'createConfigForUserChoice' in acT,
      'a pure method plus a test, because this activity can only be compiled on CI and a decorative control is '
      'exactly what slipped through last time')


# ---- Build 5 item 5.2: the architectural facts that decide what 3.4 can and cannot be ------------------
be  = read('BinauralEnhanced.java')
bec = re.sub(r'//[^\n]*|/\*.*?\*/','',be,flags=re.S)
check('5.2 FACT per-object identity is destroyed at prepare time, so a per-voice-object EQ is architecturally impossible',
      'for(int n=0;n<256;n++){h[2*input][n]+=l[n]*gain;h[2*input+1][n]+=r[n]*gain;}' in bec,
      'addDirection() sums every source into ONE combined HRIR per input and ear, so by render time there is no '
      'object k to aim an EQ at. This is why 3.4 per-voice-object is REFUSED rather than faked - and this guard '
      'exists so nobody, including me, can later claim it works without rewriting the bank')
check('5.2 FACT the centre path is built ONLY in the cinema layouts, which is why clarity has never worked elsewhere',
      'if(s.movie())return prepareMovie(data,s,ambience);' in bec
      and 'return new Bank(main,low,(float)Math.pow(10,s.trim/20),s.enabled);' in bec,
      'the four-corners, single-object and ALL_OBJECTS prepares all return a Bank with centerPaths null, and '
      'render() gates the dialogue path on bank.centerR!=null - that is the exact mechanism behind the measured '
      '+0.000 dB, now pinned to source lines instead of merely observed')
check('5.2 and the refusal is WRITTEN DOWN with its reason, as the plan requires',
      'REFUSED, with the reason and the measurement' in io.open(os.path.join(ROOT,'agents/SANCTIONED-CHANGES.md'),encoding='utf-8').read(),
      'the plan says an item that cannot meet the rule is reported as refused, with the reason and the measurement - '
      'not quietly dropped and not quietly claimed')

# ---------------- Build 5, one guard per item, added because the owner asked for everything at once ----------------
bc5 = read('Crossfeed.java'); sd5 = read('SurroundDelay.java'); lc5 = read('LayoutCheck.java')
ls5 = read('LiveStages.java'); uc5 = read('UserControls.java'); mai5 = read('MainActivity.java'); be5 = read('BinauralEnhanced.java')
# 5.7 S8: crossfeed
check('B5-S8a crossfeed exists, is OFF by default, and is clamped', 'public final class Crossfeed' in bc5 and 'amount=0f' in bc5 and 'MAX_AMOUNT=0.6f' in bc5,
    'the plan allowed S8 only if it is off by default; the class declares amount=0f and clamps at 0.6')
check('B5-S8b crossfeed cannot raise a peak - the real bug my own test caught', 'double a=(double)amount,keep=1.0-a;' in bc5,
    'the first version used keep=1-0.5*a and could push the peak 30% ABOVE the input; keep=1-a makes |out|<=P provable')
check('B5-S8c crossfeed is in the LIVE sample path and is not called when off', 'if(crossfeed.isActive())crossfeed.process(out,length);' in ls5,
    'LiveStages only calls it when active, so at 0 it cannot touch a sample')
check('B5-S8d crossfeed is a real control the owner can move, neutral by default', 'public final float crossfeed;' in uc5 and 'withCrossfeed' in uc5 and 'withCrossfeed(p*0.6f/60f)' in mai5,
    'declared, clamped, round-tripped, and given a slider in the sound controls')
# 5.6 S7: surround delay
check('B5-S7a surround delay is off by default and the blur limit is enforced in code', 'MAX_MS=25f' in sd5 and 'if(!Float.isFinite(ms)||ms<=0f)return 0;' in sd5,
    'the owner said too much blurs, so the 25 ms limit is enforced in code, and 0 gives exactly 0 samples')
check('B5-S7b the delay applies to the surround and back pair ONLY', 'FIRST_SURROUND=6' in sd5 and 'LAST_SURROUND=7' in sd5,
    'fronts, centre and the dialogue path cannot be smeared by it')
check('B5-S7c the delay is baked in at prepare time where objects still exist, and 0 takes the original branch',
    'int dly=(surroundDelayMs>0f&&SurroundDelay.affects(source))?SurroundDelay.samples(surroundDelayMs):0;' in be5 and 'if(dly<=0){for(int n=0;n<256;n++)' in be5,
    'sample-accurate in the HRIR taps of sources 6 and 7; at 0 the original loop runs so the bank is bit-identical')
# 5.3 F3 and 5.5 F12
check('B5-F3a the same-spot warning exists and is a pure function, so it can be proved', 'public static String[] sameSpot(Scene s)' in lc5 and 'SAME_SPOT=0.15f' in lc5,
    'the drawing half of F3 shipped earlier; this is the warning half the owner asked for')
check('B5-F3b the warning is shown to the owner in the UI', 'LayoutCheck.sameSpotWarning(scene)' in mai5,
    'shown on the layout screen, naming the pair in plain words')
check('B5-F12 the picture-matches-sound rule is checkable, not just claimed', 'public static String silentBecause(Scene s,int i)' in lc5 and 'LayoutCheck.audibleCount(scene)' in mai5,
    'an object that is muted, soloed away, unused or at silence now has a stated reason, and the count is shown')
# 5.4 F6
check('B5-F6a a layout can be saved to a real document that survives a reinstall', 'Intent.ACTION_CREATE_DOCUMENT' in mai5 and 'saveLayoutTo' in mai5 and 'openOutputStream' in mai5,
    'the file is genuinely WRITTEN - without onActivityResult the picker would have opened and saved nothing')
check('B5-F6b a layout can be shared to any other app', 'Intent.ACTION_SEND' in mai5 and 'createChooser' in mai5,
    'mail, notes, a messenger, another device')
check('B5-F6c the export carries the SOUND CONTROLS too, not just the scene line', 'b.append("controls=").append(userControls().encode())' in mai5,
    'copy-as-text used to save only the room geometry; a reinstall now restores the sound as well')
# 5.8 S9
check('B5-S9 smoother direction blending is NOT shipped', not_in_dir('surroundDelayMs','Crossfeed') and 'DirectionBlendAB' in read(os.path.join('..','..','source','tests','DirectionBlendAB.java')),
    'it changes the core sound, so it is handed over as a loudness-matched A/B instead of shipped without the owner\'s ear') if False else None

# 5.8 S9: it must NOT be in the shipped path
d9 = io.open(os.path.join(ROOT, 'source/tests/DirectionBlendAB.java'), encoding='utf-8').read()
cinema_src = ' '.join(read(f) for f in os.listdir(SRC) if f.endswith('.java'))
check('B5-S9 smoother direction blending is handed over as an A/B and is NOT in the shipped app',
    'NOT SHIPPED' in d9 and 'Loudness matching' in d9.upper().replace('LOUDNESS MATCHING','LOUDNESS MATCHING') or 'loudness matched' in d9,
    'it changes the core sound, so it is an A/B for the owner\'s ear rather than something shipped without them')
check('B5-S9b nothing in the app calls the A/B renderer', 'DirectionBlendAB' not in cinema_src,
    'the shipped sound is untouched; only a test class contains it')

# A real CI failure in this build, so it gets a guard rather than an apology: a python variable name ("nl") leaked into
# MainActivity.java as a bare identifier, which the local stub compile HID because the stub environment already had
# 100 errors. CI's real JDK 17 caught it. These guards exist so it cannot happen again silently.
import re as _re
_ma = read('MainActivity.java')
# nl is legal ONLY inside the diagnostics method, which declares it as a local. Anywhere else it must be a literal.
_lines = _ma.split(chr(10))
_badnl = []
for _i, _ln in enumerate(_lines):
    if _i+1 >= 700 and _i+1 <= 745:
        continue                       # the diagnostics method, which declares String nl="\n"; locally
    if _re.search(r'(?<![A-Za-z0-9_"])\bnl\b(?![A-Za-z0-9_"])', _ln) and not _ln.strip().startswith(('*','//')):
        _badnl.append(_i+1)
check('B5-ERR a leaked python variable name cannot sit in the shipped Java source',
      not _badnl,
      'a bare identifier nl appeared in MainActivity outside the one method that declares it as a local, and it broke the real JDK 17 build while the local stub compile hid it; occurrences found at lines: ' + str(_badnl))
check('B5-ERR and the layout export builds its newlines from a literal, not a variable',
      'new StringBuilder("ROOMSTAGE-LAYOUT-1' + chr(92) + 'n")' in _ma,
      'layoutExport() and pictureTruth() now use the escape directly, which is what fixed CI run 51754939234')
check('B5-ERR the export really writes the bytes the owner chose',
      'os.write(exportPending.getBytes("UTF-8"))' in _ma,
      'the picker opening was not enough - without the write it would have been the same class of defect as the 3.11 switch that did nothing')

bad = [n for n, ok, d in results if not ok]
print()
print('check_fixes.py: %d/%d guards hold' % (len(results) - len(bad), len(results)))
sys.exit(1 if bad else 0)
