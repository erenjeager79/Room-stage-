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

# ---- the untouched parts of the app must stay untouched ---------------------------------------
FROZEN = {  # sha256 prefixes measured from the pristine checkout, before any fix in this run
 'Scene.java':'7fdb5292093e8e45','AmbienceSteerer.java':'6e675ce018721ecf','AudioEngine.java':'4546d429e4fb4e36',
 'Binaural.java':'c6b38ddd9e69d89b','BinauralEnhanced.java':'88ab686ef7521cd6','CaptureScope.java':'f9bd7f1758900e17',
 'DialogueClarity.java':'b6beff02df2b711e','Fx.java':'c840619eeb72f157','HeadTracker.java':'a6bd2719d0c5108c',
 'MasterDynamics.java':'3f67a5c27d31b909','PlatformSupport.java':'9e8cafd3deb98b62','ShellStream.java':'e3373299e4a38e7a',
 'StickyRoomHost.java':'7948c7899fbb5eae','StreamProtocol.java':'c4d8f3778f8bf2c8','StreamService.java':'b8cd185e612ed8d0'}
for f, h in sorted(FROZEN.items()):
    got = hashlib.sha256(read(f).encode()).hexdigest()[:16]
    check('unchanged: ' + f, got == h, 'sha256 ' + got + (' == baseline' if got == h else ' != baseline ' + h))

bad = [n for n, ok, d in results if not ok]
print()
print('check_fixes.py: %d/%d guards hold' % (len(results) - len(bad), len(results)))
sys.exit(1 if bad else 0)
