#!/usr/bin/env bash
# RoomStage Cinema — local host suite runner (Phase 0 harness, 2026-12-24)
#
# Compiles the app's own Java sources and the repository's own host test programs with a REAL
# javac, runs every one of them, then runs agents/harness/RoomStageProbe.java.
#
# It NEVER writes inside source/. Everything is built under $WORK (default /tmp/roomstage-build).
#
# Requirements (all fetched from PyPI / GitHub / npm, see agents/harness/README.md):
#   JAVA       path to a java launcher (any JRE 8+; jdk4py from PyPI is fine)
#   TOOLS_JAR  OpenJDK 8 tools.jar (contains com.sun.tools.javac.Main) - npm package dataslope-tools-jar
#   ANDROID    an android.jar stub jar (API 34 works) - GitHub Sable/android-platforms
#
# Usage:  JAVA=... TOOLS_JAR=... ANDROID=... bash agents/harness/run-local-suite.sh
set -uo pipefail
cd "$(dirname "$0")/../.."
ROOT="$PWD"; SRC="$ROOT/source"
WORK="${WORK:-/tmp/roomstage-build}"
JAVA="${JAVA:?set JAVA to a java launcher}"
TOOLS_JAR="${TOOLS_JAR:?set TOOLS_JAR to OpenJDK tools.jar}"
ANDROID="${ANDROID:?set ANDROID to an android.jar stub jar}"
JAVAC="$JAVA -cp $TOOLS_JAR com.sun.tools.javac.Main"
GRID="$SRC/app/src/main/assets/sadie-d1-grid.bin"
LIBS="$(ls $SRC/third_party/libs/*.jar | tr '\n' ':')"
rm -rf "$WORK"; mkdir -p "$WORK"/{gen,classes,test-classes,stub-classes,probe-classes,results}

# 1. two small compile-only stubs so javac 8 can see java.lang.invoke.LambdaMetafactory and
#    java.lang.management (android.jar does not carry them). They are NEVER loaded at run time:
#    the running JVM's own java.* classes are used instead.
$JAVAC -source 8 -target 8 -nowarn -bootclasspath "$ANDROID" -d "$WORK/stub-classes" \
  $(find "$ROOT/agents/harness/stubs" -name '*.java') || exit 1

# 2. a hand-written R.java (aapt2 is not available here). Only the 5 fields the sources reference.
mkdir -p "$WORK/gen/in/roomstage/cinema"
cat > "$WORK/gen/in/roomstage/cinema/R.java" <<'RJ'
package in.roomstage.cinema;
public final class R {
  public static final class attr { public static int state_checked=0x010100a1; }
  public static final class drawable { public static int ic_brand=0x7f080001; public static int ic_stat=0x7f080002; }
  public static final class id { public static int background=0x7f090001; public static int progress=0x7f090002; }
}
RJ

# 3. the sound engine and model classes (the ones that need no Filament). NOTE: RoomView,
#    MainActivity, StickyRoomHost, StreamService and ShellStream are NOT compiled here - they need
#    Filament 1.51.0 class files, which are Java 17 bytecode that javac 8 cannot read. Those are
#    compiled and checked by the GitHub Actions workflow instead (real JDK 17 + Android SDK 35).
$JAVAC -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath "$WORK/stub-classes:$ANDROID" \
  -classpath "$LIBS" -d "$WORK/classes" \
  "$WORK/gen/in/roomstage/cinema/R.java" \
  $SRC/app/src/main/java/in/roomstage/cinema/{Scene,Binaural,BinauralEnhanced,MasterDynamics,DialogueClarity,AmbienceSteerer,CaptureScope,PlatformSupport,StreamProtocol,HeadTracker,AudioEngine,Fx,SpeakerTestTone,SceneNumbers,ScenePresets,BypassCompare,CaptureRoute,SilenceVerdict,PlaybackCaptureStream,CaptureService,UserControls,ControlStage,EffectToggle,EffectTileService,SpatialControls,BassSplit,LoudnessTarget,DialogueObjectClarity,AppChoice,LiveStages,LayoutCheck,Crossfeed,SurroundDelay}.java || exit 1

# 4. every host test program in source/tests/
$JAVAC -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath "$WORK/stub-classes:$ANDROID" \
  -classpath "$WORK/classes:$ANDROID:$LIBS" -d "$WORK/test-classes" $SRC/tests/*.java || exit 1

# 5. run them all. IMPORTANT: the working directory is $WORK, not the repository, because at least one
#    test (AmbienceCompare) writes generated .wav files into the current directory.
CP="$WORK/classes:$WORK/test-classes"
cd "$WORK" || exit 1
summary() { printf '%-26s %s\n' "$1" "$2"; }
for t in DspTest CaptureScopeTest PlatformSupportTest FourCornerTest FullSceneTest MovieTest \
         DynamicsTest ContinuousQualityTest DialogueTest BalancedTopTest BassVocalProbe; do
  "$JAVA" -Dfile.encoding=UTF-8 -cp "$CP" $t "$GRID" > "$WORK/results/$t.txt" 2>&1
  summary "$t" "$(tail -1 "$WORK/results/$t.txt")"
done
for t in DynamicsPerfSmoke Ship2PerfSmoke BalancedPerfSmoke AmbiencePerfSmoke; do
  "$JAVA" -Dfile.encoding=UTF-8 -cp "$CP" $t "$GRID" > "$WORK/results/$t.txt" 2>&1
  summary "$t" "$(tail -1 "$WORK/results/$t.txt")"
done
for t in AmbienceSteeringTest AmbienceCompare RendererFingerprint Ship1OutputFingerprint LevelerSequenceProbe SpeakerToneTest SceneNumbersTest BypassCompareTest CaptureRouteTest SilenceVerdictTest ShippedSoundFingerprint UserControlsTest ControlStageTest EffectToggleTest BassSplitTest LoudnessTargetTest SpatialControlsTest DialogueObjectClarityTest AppChoiceTest SamplePathFingerprint DialogueAllLayoutsTest CrossfeedTest SurroundDelayTest LayoutCheckTest; do
  "$JAVA" -Dfile.encoding=UTF-8 -cp "$CP" $t "$GRID" > "$WORK/results/$t.txt" 2>&1
  summary "$t" "$(tail -1 "$WORK/results/$t.txt")"
done
"$JAVA" -Dfile.encoding=UTF-8 -cp "$CP:$ANDROID" HeadTrackingTest "$GRID" > "$WORK/results/HeadTrackingTest.txt" 2>&1
summary HeadTrackingTest "$(tail -1 "$WORK/results/HeadTrackingTest.txt")"

# 5b. THE REPOSITORY'S OWN AUDITS. These were missing from this harness, and that gap let a change
#     pass locally and then FAIL on GitHub (2026-12-24: verify-balanced.py rejected an edit to
#     AudioEngine.java as "non-approved changes" and CI went red while this harness said exit 0).
#     Run here, now that the classes exist, so both routes catch the same thing.
#     Part A - the check that actually broke, which needs ONLY the source files. Run it always.
python3 "$ROOT/agents/harness/check_frozen_sources.py" > "$WORK/results/frozen-sources.txt" 2>&1; FSRC=$?
summary frozen-sources "exit=$FSRC $(tail -1 "$WORK/results/frozen-sources.txt" 2>/dev/null | cut -c1-90)"
if [ "${FSRC:-0}" -ne 0 ]; then
  echo "FROZEN-SOURCE CHECK FAILED - the repository's own audit would reject this on GitHub. Fix before pushing."
  tail -6 "$WORK/results/frozen-sources.txt" 2>/dev/null | cut -c1-200
  exit 1
fi
#     Part B - the two audits in full. They need build artefacts this route cannot produce (a real APK and
#     source/build/renderer-fingerprint.txt), so they run only when those exist; otherwise say so plainly
#     instead of failing, because CI is the route that produces them.
# Both inputs are needed: the fingerprint AND the built APK that verify-balanced opens. Checking only the
# first meant a checkout that carried the fingerprint ran it locally and failed on the missing APK, which is a
# CI-only artefact. The skip condition now matches what the program actually opens; CI still runs it in full.
if [ -f "$SRC/build/renderer-fingerprint.txt" ] && [ -f "$SRC/build/RoomStage-Cinema-0.5.4.apk" ]; then
  ( cd "$SRC" && python3 tests/verify-balanced.py > "$WORK/results/verify-balanced.txt" 2>&1 ); VBRC=$?
  summary verify-balanced "exit=$VBRC $(tail -1 "$WORK/results/verify-balanced.txt" 2>/dev/null | cut -c1-90)"
  if [ "${VBRC:-0}" -ne 0 ]; then tail -6 "$WORK/results/verify-balanced.txt" | cut -c1-200; exit 1; fi
else
  summary verify-balanced "SKIPPED here (needs source/build/renderer-fingerprint.txt) - CI runs it"
fi
if [ -f "$SRC/build/RoomStage-Cinema-0.5.4.apk" ]; then
  ( cd "$SRC" && python3 tests/verify-package.py > "$WORK/results/verify-package.txt" 2>&1 ); VPRC=$?
  summary verify-package "exit=$VPRC $(tail -1 "$WORK/results/verify-package.txt" 2>/dev/null | cut -c1-90)"
  if [ "${VPRC:-0}" -ne 0 ]; then tail -6 "$WORK/results/verify-package.txt" | cut -c1-200; exit 1; fi
else
  summary verify-package "SKIPPED here (needs the built APK) - CI runs it"
fi

# 6. the measurement probe (our own, executes the app's code and prints numbers)
$JAVAC -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath "$WORK/stub-classes:$ANDROID" \
  -classpath "$WORK/classes:$ANDROID" -d "$WORK/probe-classes" "$ROOT/agents/harness/RoomStageProbe.java" || exit 1
"$JAVA" -Dfile.encoding=UTF-8 -cp "$WORK/classes:$WORK/probe-classes" in.roomstage.cinema.RoomStageProbe "$GRID" \
  > "$WORK/results/RoomStageProbe.txt" 2>&1
summary RoomStageProbe "$(grep -c 'FINDING' "$WORK/results/RoomStageProbe.txt") lines marked FINDING"

# 7. regression guards for every fix made in this run (text/structure checks of source/; they
#    re-prove that no fix has been silently undone and that every pinned audit string survives)
if command -v python3 >/dev/null 2>&1; then
# The preservation guard needs to SEE the two fingerprints, because the owner's contract is "both
# fingerprints still bit-identical", not "no byte ever changes". They were computed above into
# $WORK/results; pass them in so the guard can verify the contract itself instead of taking its word.
FINGERPRINTS_FILE="$WORK/results/fingerprints-for-guard.txt"
cat "$WORK/results/RendererFingerprint.txt" "$WORK/results/Ship1OutputFingerprint.txt" > "$FINGERPRINTS_FILE" 2>/dev/null || true
FINGERPRINTS_FILE="$FINGERPRINTS_FILE" python3 "$ROOT/agents/harness/check_fixes.py" > "$WORK/results/check-fixes.txt" 2>&1
  FIXRC=$?
  summary check_fixes "$(tail -1 "$WORK/results/check-fixes.txt") exit=$FIXRC"
  if [ $FIXRC -ne 0 ]; then grep '^FAIL' "$WORK/results/check-fixes.txt"; exit 1; fi

# 8. memory-growth probe: the executable answer to "no memory leaks" (owner instruction 2026-12-24).
#    It runs the app's own engine and scene code in loops and fails on unbounded retained heap.
$JAVAC -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath "$WORK/stub-classes:$ANDROID" \
  -classpath "$WORK/classes:$ANDROID" -d "$WORK/probe-classes" "$ROOT/agents/harness/MemoryGrowthProbe.java" || exit 1
"$JAVA" -Dfile.encoding=UTF-8 -cp "$WORK/probe-classes:$WORK/classes" in.roomstage.cinema.MemoryGrowthProbe "$GRID" \
  > "$WORK/results/MemoryGrowthProbe.txt" 2>&1
MGRC=$?
summary MemoryGrowthProbe "$(grep -E 'MEMORY-GROWTH' "$WORK/results/MemoryGrowthProbe.txt") exit=$MGRC"
if [ $MGRC -ne 0 ]; then cat "$WORK/results/MemoryGrowthProbe.txt"; exit 1; fi
else
  echo "check_fixes.py SKIPPED (no python3)"
fi
echo
echo "Full outputs: $WORK/results/  (and any files the tests generated are in $WORK, never in the repository)"
echo "Nothing here was listened to. No device was used. This is a HOST measurement."
