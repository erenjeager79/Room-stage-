#!/usr/bin/env python3
"""Phase-0 helper: runs the SOURCE-ONLY part of the repository's static audits `verify-package.py` and
`verify-balanced.py`, i.e. every assertion of each that does not need a built APK or a test output file.
The audit files themselves are NOT modified: only the prefix of each text that stands before the step
which needs `build/RoomStage-Cinema-0.5.4.apk` (or `build/renderer-fingerprint.txt`) is compiled and run,
in memory. If such an input file is absent the audit raises FileNotFoundError at that exact step; the
prefix up to there still ran.

These are text / hash comparisons of source files. No Java was compiled or run.
"""
import io, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]

def run_source_only(audit_file, cut_marker, label):
    """Execute every assertion of `audit_file` that stands BEFORE `cut_marker` (the step that needs a built APK).
    The audit file is not modified: only a prefix of its text is executed, compiled in memory."""
    audit = (ROOT / 'source/tests' / audit_file).read_text()
    cut = audit.index(cut_marker)
    head = audit[:cut] + ("print('PASS (source-only part of " + audit_file + "): every assertion before the APK step held. "
                          "NOT RUN: the assertions that need build/RoomStage-Cinema-0.5.4.apk (and, for "
                          "verify-balanced.py, the renderer-fingerprint.txt prefix).')\n")
    assert 'ZipFile' not in head, 'the cut did not remove the APK step'
    assert 'ZipFile' in audit[cut:], 'the cut marker is not followed by the APK step'
    ns = {'__file__': str(ROOT / 'source/tests' / audit_file)}
    try:
        exec(compile(head, audit_file + '[source-only part]', 'exec'), ns)
        return True
    except AssertionError as e:
        print('FAIL: an assertion in the source-only part of', audit_file, 'did not hold:', repr(e)); return False
    except FileNotFoundError as e:
        print('STOPPED at a step that needs a file produced by a build or a test run:', getattr(e, 'filename', e))
        print('   Every assertion of', audit_file, 'BEFORE that step held.'); return True
    except Exception as e:
        print('ERROR while running the source-only part of', audit_file + ':', type(e).__name__, e); return False

ok1 = run_source_only('verify-package.py', "apk=root/'build/RoomStage-Cinema-0.5.4.apk'", 'package')
ok2 = run_source_only('verify-balanced.py', '# 0.4.0: audit the current consolidated deliverable (was 0.15-headtrack-preview).', 'balanced')
print('These are text / hash comparisons of source files. No Java was compiled or run, no APK was built.')
sys.exit(0 if (ok1 and ok2) else 1)
