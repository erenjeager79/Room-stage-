#!/usr/bin/env python3
"""Phase-0 helper: a PYTHON MODEL of Scene and CaptureScope (not the Java code).

It re-implements, by hand, the rules written in Scene.java and CaptureScope.java and prints the tables
that appear in agents/00-codebase-map.md, plus a few consistency checks. Passing here says that this
model agrees with itself and with a few strings in the source; it does NOT prove what the Java does
(the Java has not been compiled or run in this workspace). See the map, section 8.
"""
import math, re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2] / 'source'
SRC = ROOT / 'app/src/main/java/in/roomstage/cinema'
src = (SRC / 'Scene.java').read_text()
scope_src = (SRC / 'CaptureScope.java').read_text()

LISTENER, TOP, SOURCES, COUNT = 8, 9, 10, 10
FOUR_CORNERS, ALL_OBJECTS, MOVIE_51, MOVIE_71 = 7, 8, 9, 10
NAMES = ["Vocal", "Center", "Front Left", "Front Right", "Ambience", "Sub", "Rear Left", "Rear Right", "You", "Top Center"]

class Scene:
    def __init__(self):
        self.x = [0, 0, -1.2, 1.2, 0, 0, -1.2, 1.2, 0, 0]
        self.y = [1.4, 3.2, 1.3, 1.3, 2.6, .2, 1.3, 1.3, 1.3, 3.0]
        self.z = [2.3, .4, 2.1, 2.1, -2.4, 1.2, -2.1, -2.1, 0, .5]
        self.db = [0.0] * 10
        self.mute = [False] * 10
        self.solo = [False] * 10
        self.topEnabled, self.enabled = False, True
        self.facing, self.width, self.trim, self.rear = 0.0, .8, -6.0, .15
        self.mode = ALL_OBJECTS
    def movie(self): return self.mode in (MOVIE_51, MOVIE_71)
    def name(self, i):
        if i == TOP: return "Top Center"
        if not self.movie(): return "Top Center" if i == 1 else NAMES[i]
        return {0: "Center mid", 1: "Side Left" if self.mode == MOVIE_71 else "Unused L",
                4: "Side Right" if self.mode == MOVIE_71 else "Unused R", 5: "Bass bus",
                6: "Surround Left" if self.mode == MOVIE_51 else "Back Left",
                7: "Surround Right" if self.mode == MOVIE_51 else "Back Right"}.get(i, NAMES[i])
    def _dir(self, i, az):
        self.x[i] = -1.2 * math.sin(math.radians(az)); self.z[i] = 1.2 * math.cos(math.radians(az))
    @staticmethod
    def movie_layout(mode):
        assert mode in (MOVIE_51, MOVIE_71)
        s = Scene(); s.mode = mode; s.width = .8; s.rear = 5 / 12; s.trim = -6
        for n in range(COUNT): s.x[n] = 0; s.y[n] = 1.3; s.z[n] = 0
        s._dir(0, 0); s._dir(2, 30); s._dir(3, -30); s._dir(5, 0); s._dir(1, 90); s._dir(4, -90)
        s._dir(6, 110 if mode == MOVIE_51 else 150); s._dir(7, -110 if mode == MOVIE_51 else -150)
        s.y[TOP] = 3.0; s.z[TOP] = .5
        return s
    def active(self, i):
        if i == TOP: return self.movie() and self.topEnabled
        if 0 <= i < 8:
            if self.movie(): return self.mode == MOVIE_71 or i not in (1, 4)
            if self.mode == ALL_OBJECTS: return True
            if self.mode == 0: return i in (2, 3)
            if self.mode == FOUR_CORNERS: return i in (2, 3, 6, 7)
            return i == self.mode - 1
        return False
    def gain(self, i):
        anysolo = any(self.solo[j] for j in range(SOURCES) if self.active(j))
        return 0.0 if (self.mute[i] or (anysolo and not self.solo[i])) else 10 ** (self.db[i] / 20)

def check(cond, text):
    print(('ok   ' if cond else 'FAIL ') + text)
    if not cond: sys.exit(1)

print('--- the model was written against these exact strings in the Java source:')
for lit in ['s.direction(0,0);s.direction(2,30);s.direction(3,-30);s.direction(5,0);s.direction(1,90);s.direction(4,-90);s.direction(6,mode==MOVIE_51?110:150);s.direction(7,mode==MOVIE_51?-110:-150);',
            's.y[TOP]=3.0f;s.z[TOP]=.5f;', 's.width=.8f;s.rear=5f/12;s.trim=-6;',
            'x[i]=(float)(-1.2*Math.sin(Math.toRadians(az)));z[i]=(float)(1.2*Math.cos(Math.toRadians(az)));',
            'mode==MOVIE_71||i!=1&&i!=4', 'NAMES={"Vocal","Center","Front Left","Front Right","Ambience","Sub","Rear Left","Rear Right","You","Top Center"};',
            'y={1.4f,3.2f,1.3f,1.3f,2.6f,.2f,1.3f,1.3f,1.3f,3.0f}', 'z={2.3f,.4f,2.1f,2.1f,-2.4f,1.2f,-2.1f,-2.1f,0,.5f}']:
    check(lit in src, 'Scene.java contains: ' + lit[:78])

print('\n--- default movie layouts (model output)')
for mode, tag in ((MOVIE_51, '5.1-style'), (MOVIE_71, '7.1-style')):
    s = Scene.movie_layout(mode)
    print(tag, 'width', s.width, 'rear', round(s.rear, 4), 'trim', s.trim, 'enabled', s.enabled, 'topEnabled', s.topEnabled)
    for i in range(10):
        print('  %d %-16s (%.3f, %.2f, %.3f) active=%s' % (i, s.name(i), s.x[i], s.y[i], s.z[i], s.active(i)))

s51, s71 = Scene.movie_layout(MOVIE_51), Scene.movie_layout(MOVIE_71)
check(sum(s51.active(i) for i in range(8)) == 6 and sum(s71.active(i) for i in range(8)) == 8, 'active objects below TOP: 6 in 5.1-style, 8 in 7.1-style')
check((s51.x[0], s51.y[0], s51.z[0]) == (s51.x[5], s51.y[5], s51.z[5]), 'Center mid (0) and Bass bus (5) are the same point in the default movie layout')
check(abs(s71.x[1] + 1.2) < 1e-6 and abs(s71.z[1]) < 1e-6 and abs(s71.x[4] - 1.2) < 1e-6, '7.1 Side Left / Side Right sit at x = -1.2 / +1.2, z = 0 (exactly +-90 degrees)')
check(abs(abs(s71.x[6]) - abs(s71.x[2])) < 1e-6 and abs(s71.z[6] + s71.z[2]) < 1e-6, '7.1 back pair is the mirror image of the front pair across the listener')

print('\n--- two objects called "Top Center" in a non-movie scene (model output)')
d = Scene()
check(d.name(1) == 'Top Center' and d.name(9) == 'Top Center', 'default scene: name(1) and name(9) are both "Top Center"')
check((d.y[1], d.z[1]) != (d.y[9], d.z[9]), 'they are at different positions: index 1 (y %.1f, z %.1f) vs index 9 (y %.1f, z %.1f)' % (d.y[1], d.z[1], d.y[9], d.z[9]))

print('\n--- gain / mute / solo (model output)')
s = Scene.movie_layout(MOVIE_51); s.db[2] = -6
check(abs(s.gain(2) - 10 ** (-6 / 20)) < 1e-12, 'db -6 gives gain %.4f' % s.gain(2))
s.solo[1] = True
check(all(s.gain(i) > 0 for i in (0, 2, 3, 5, 6, 7)), 'solo on an INACTIVE object (1 in 5.1-style) silences nothing: gains stay 1 for active objects')
s.solo[1] = False; s.solo[6] = True
check(s.gain(6) == 1.0 and s.gain(2) == 0.0, 'solo on an active object (6) silences the other active objects')

print('\n--- CaptureScope UID rules (model output)')
PACKAGES = ["com.google.android.youtube", "com.google.android.apps.youtube.music", "com.stash.app", "com.stash.app.debug",
            "com.mochyy.mochymusic", "com.mochyy.mochymusic.debug", "com.mochyy.mochymusic.profileable", "com.mochyy.mochymusic.fast"]
for p in PACKAGES: check('"%s"' % p in scope_src, 'CaptureScope.java lists ' + p)
SYSTEM_MEDIA, SHELL_UID = "@system-media", 2000
def create(target, uid, client):
    if client < 10000: return 'SecurityException: Expected ordinary application owner UID'
    if target != SYSTEM_MEDIA and target not in PACKAGES: return 'SecurityException: Unknown capture scope'
    if target == SYSTEM_MEDIA:
        if uid != -1: return 'SecurityException: System-media scope must not supply a target UID'
    elif uid < 10000 or uid == client or uid == SHELL_UID: return 'SecurityException: Target must be a different approved app UID'
    return 'ok'
cases = [(SYSTEM_MEDIA, -1, 10234), (SYSTEM_MEDIA, 10001, 10234), (SYSTEM_MEDIA, -1, 2000), ("org.videolan.vlc", 10001, 10234),
         ("com.stash.app", 10001, 10234), ("com.stash.app", 10234, 10234), ("com.stash.app", 2000, 10234), ("com.stash.app", -1, 10234),
         (None, -1, 10234)]
for t, u, c in cases: print('  create(%r, %d, %d) -> %s' % (t, u, c, create(t, u, c)))
check(create("org.videolan.vlc", 10001, 10234).startswith('SecurityException'), 'a player that is not on the fixed list (e.g. VLC) is refused as a single-app target')
check(create(SYSTEM_MEDIA, -1, 10234) == 'ok', 'system-wide scope with uid -1 and an ordinary app client is accepted by the rule')

print('\nALL MODEL CHECKS DONE. This is a Python model, not the Java code; the Java was not compiled or run.')
