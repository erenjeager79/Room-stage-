# LESSONS — mistakes observed, and the precaution now in force

Format: `L-<n>  date  agent  what happened  →  precaution`

- L-0  2026-12-24  (author of the prompt)  Observed while writing the master prompt itself:
  1. A first read of the code produced the suspicion "low-pass evaluated with w = 2πk/N may be the wrong
     frequency variable". On re-reading, the time-domain filter uses the correct per-sample coefficient and
     `w = 2πk/N` is only used in the frequency-domain bookkeeping. Recorded as hypothesis H-D2 with the
     correct framing instead of as a "bug". → precaution: re-read the exact line before writing a claim.
  2. The first draft stated "the existing suite cannot run here" without checking. → precaution: probe the
     environment first; write "possibly / unknown" until probed.

- L-1  2026-12-24  orchestrator  The launcher file `ROOMSTAGE-AAA-PROMPT.md` (v1.0) told the reader to copy
  "everything inside the one big code block below". The prompt itself contains code blocks, so the outer
  block ended after 50 lines and the prompt looked truncated. → precaution: never wrap a document that
  contains code fences in a fence; keep a fence-free `.txt` copy and check with a script that the copies
  are byte-identical.

- L-2  2026-12-24  orchestrator  The owner's Goal 3 was misread as including "the performance of other apps
  on the device". The owner corrected it: G3 is the performance of the RoomStage app itself (sound quality,
  volume, clarity, surround feel, 5.1 / 7.1 speaker placements, buttons, virtual speaker placements and
  presentation, special effects). → precaution: use the owner's words for what "performance" means; other
  apps appear only as a safety side-effect check (P6), never as a Goal-3 result.

- L-3  2026-12-24  orchestrator  Session notes said "no JDK in the sandbox". Probing showed something more
  exact: a Java runtime can be installed from PyPI (`jdk4py`), but it ships without `javac` and without
  the `jdk.compiler` module, and Maven / Google download hosts and GitHub release-asset downloads are
  blocked. → precaution: state what was probed, not a remembered summary; write "Java runtime: yes /
  Java compiler: no".

- L-4  2026-12-24  orchestrator  A first draft of the codebase map repeated from a session note that the
  README's "Filament camera is clamped inside the room" is stale. On re-reading the line
  (`R=Scene.clamp(2.8f/zoom,1.6f,3.4f)`) that could not be confirmed. → precaution: an item that cannot be
  confirmed on a re-read is written as "not settled" or removed, not carried forward.

- L-5  2026-12-24  orchestrator  An amendment script for the prompt aborted on an anchor that had been typed
  from memory; the file was left untouched because every replacement is asserted before it is written.
  → precaution: anchor text is copied from the file (shown with line numbers first), never retyped; every
  edit script asserts occurrence counts and the result is re-read afterwards.
L-6  2026-12-24  orchestrator  Four claims reached the owner as fact and were false: "the position sliders are missing", "the slider numbers do not follow a drag", "ambience steering is on by default", "the room view may be mirrored". All four came from reading long source lines through a filter that cut them at a fixed width, and from a summary written in an earlier session  →  never quote a source line you have not seen in full; print the whole line (`fold -w 200`), never `cut -c1-N`; and before telling the owner a defect exists, re-read that exact line in the CURRENT file and say how you know (EXECUTED / EXACT SOURCE / COMPUTED). Rule 6.1a now enforces it.
L-7  2026-12-24  orchestrator  My own measurement probe produced two false "findings": it claimed the app renders a centred speaker to the wrong ear, and it failed to isolate a single speaker for two objects  →  a probe is code too and can be wrong. Give every measurement a control (measure the HRTF table itself before blaming the renderer), make the isolation mechanism explicit and assert it (one source active, the rest muted by solo), and state the tolerance you are judging against before you look at the number.
L-8  2026-12-24  orchestrator  Nothing in the repository could be compiled here, so the plan was to write a Java assembler. A real `javac` was found instead in an unexpected place: an npm package shipping OpenJDK 8 `tools.jar`, with `android.jar` as the boot classpath  →  before building a substitute tool, spend ten minutes looking for the real one in every reachable registry (PyPI, npm, GitHub code search filtered for real git blobs rather than LFS pointers). Prove the real tool faithful by reproducing a number the project itself pins.
L-10 2026-12-24  orchestrator  The first GitHub run failed in 0 s: an unquoted colon inside a YAML step name, and I had no YAML parser installed to check it  →  validate every workflow file with a real YAML parser before pushing (`pip install pyyaml`, then `yaml.safe_load` and assert every step has a name and a run/uses). Also: put `if: always()` on any step whose output you need when something else fails, and end every step with `exit 0` plus an explicit `::error::` annotation, so a failure still produces evidence instead of silence.
L-11 2026-12-24  orchestrator  The cross-compiler comparison reported "PROBE_IDENTICAL=no" and it looked like the two compilers disagreed  →  they agreed on every number; only non-ASCII characters (my console printed them as `?`) and JVM identity hash codes differed. Diff measurements after normalising encoding and dropping object identity hashes, and make harness output pure ASCII from the start.
L-9  2026-12-24  orchestrator  A local commit (`dee564c`) was lost when the sandbox was re-created between turns; the working files survived, the commit object did not  →  files survive, unpushed commits do not. Commit early and push once the owner allows it; never treat a local commit as durable.
