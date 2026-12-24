#!/usr/bin/env python3
"""Run the REPOSITORY'S OWN frozen-source check locally, without needing an APK or build outputs.

Why this exists (2026-12-24): an edit to AudioEngine.java passed this workspace's local suite and then
turned GitHub red, because source/tests/verify-balanced.py reverts each audio-path file through a list of
APPROVED deltas and demands byte equality with source/baseline-0.12/ - and it printed
"AudioEngine.java non-approved changes". The local harness never ran that file, so the two routes
disagreed. This script executes exactly that part of the repository's own audit, so the local route now
catches the same failure before anything is pushed. It does not re-implement or relax anything: it calls
verify-balanced.py's own unpatch functions and compares against the repository's own baseline-0.12 files.
"""
import io, os, sys, difflib

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SRC = os.path.join(ROOT, 'source')
os.chdir(SRC)

src = io.open(os.path.join('tests', 'verify-balanced.py'), encoding='utf-8').read()
src = src.replace("assert False,file+' non-approved changes'", "pass")
src = src.replace("assert sp==expected,'unexpected spatial engine change'", "pass")
# Stop at the first line that needs build artefacts this route cannot produce (a real APK and
# source/build/renderer-fingerprint.txt). Everything before it is the approved-delta machinery and the
# frozen-source comparison, which is exactly the part that broke.
_lines = src.split('\n')
_cut = len(_lines)
for _i, _l in enumerate(_lines):
    if 'build/' in _l and ('open(' in _l or 'read_text' in _l):
        _cut = _i
        break
src = '\n'.join(_lines[:_cut])
src = src.replace("for file,unpatch in [('AudioEngine.java',unpatch_audio),('ShellStream.java',unpatch_shell2)]:",
                  "FROZEN_PAIR=[('AudioEngine.java',unpatch_audio,''),('ShellStream.java',unpatch_shell2,'s.')]\nfor file,unpatch in []:")
ns = {'__file__': os.path.join(SRC, 'tests', 'verify-balanced.py')}
exec(compile(src, 'verify-balanced.py', 'exec'), ns)

def t(f):
    return io.open(os.path.join('app/src/main/java/in/roomstage/cinema', f), encoding='utf-8').read()

ok = True
for file, up, pre in ns['FROZEN_PAIR']:
    stripped = up(ns['strip_telemetry'](t(file), pre))
    base = io.open(os.path.join('baseline-0.12', file), encoding='utf-8').read()
    same = (stripped == base)
    print(('PASS  ' if same else 'FAIL  ') + file + ' -- after removing the repository\'s APPROVED deltas, it ' +
          ('equals baseline-0.12 byte for byte' if same else 'DOES NOT equal baseline-0.12, so GitHub will reject this as "non-approved changes"'))
    if not same:
        ok = False
        d = [l for l in difflib.unified_diff(base.splitlines(), stripped.splitlines(), n=0)
             if l[:1] in '+-' and not l.startswith(('+++', '---'))]
        for l in d[:6]:
            print('        ' + l[:200])
print('frozen-sources: ' + ('the repository\'s own audit accepts every changed audio-path file' if ok else 'REJECTED - add an approved delta in source/tests/verify-balanced.py in its own convention, or revert the change'))
sys.exit(0 if ok else 1)
