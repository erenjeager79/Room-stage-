#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
: "${SDK:?Set ANDROID_SDK_ROOT}"
ANDROID="${ANDROID_JAR:-$SDK/platforms/android-35/android.jar}"
bash ./build-with-sdk.sh
mkdir -p build/test-classes
javac -encoding UTF-8 -source 8 -target 8 -cp "build/classes:$ANDROID" -d build/test-classes tests/DspTest.java tests/CaptureScopeTest.java tests/PlatformSupportTest.java tests/FourCornerTest.java tests/FullSceneTest.java tests/MovieTest.java tests/DynamicsTest.java tests/DynamicsPerfSmoke.java tests/RendererFingerprint.java tests/DialogueTest.java tests/Ship2PerfSmoke.java tests/Ship1OutputFingerprint.java tests/ContinuousQualityTest.java tests/BalancedTopTest.java tests/BassVocalProbe.java tests/BalancedPerfSmoke.java tests/AmbienceSteeringTest.java tests/AmbienceCompare.java tests/AmbiencePerfSmoke.java tests/HeadTrackingTest.java
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes DspTest app/src/main/assets/sadie-d1-grid.bin | tee build/dsp-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes CaptureScopeTest | tee build/scope-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes PlatformSupportTest | tee build/platform-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes FourCornerTest app/src/main/assets/sadie-d1-grid.bin | tee build/four-corner-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes FullSceneTest app/src/main/assets/sadie-d1-grid.bin | tee build/full-scene-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes MovieTest app/src/main/assets/sadie-d1-grid.bin | tee build/cinema-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes DynamicsTest app/src/main/assets/sadie-d1-grid.bin | tee build/dynamics-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes ContinuousQualityTest | tee build/continuous-quality-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes DialogueTest app/src/main/assets/sadie-d1-grid.bin | tee build/dialogue-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes DynamicsPerfSmoke app/src/main/assets/sadie-d1-grid.bin | tee build/dynamics-perf-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes RendererFingerprint app/src/main/assets/sadie-d1-grid.bin | tee build/renderer-fingerprint.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes Ship2PerfSmoke app/src/main/assets/sadie-d1-grid.bin | tee build/ship2-perf-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes Ship1OutputFingerprint app/src/main/assets/sadie-d1-grid.bin | tee build/ship1-output-fingerprint.txt

python3 tests/verify-android-api.py | tee build/api-audit-results.txt
python3 tests/verify-package.py | tee build/package-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes BalancedTopTest app/src/main/assets/sadie-d1-grid.bin | tee build/balanced-top-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes BassVocalProbe | tee build/bass-vocal-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes BalancedPerfSmoke app/src/main/assets/sadie-d1-grid.bin | tee build/balanced-perf-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes AmbienceSteeringTest app/src/main/assets/sadie-d1-grid.bin | tee build/ambience-steering-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes AmbienceCompare app/src/main/assets/sadie-d1-grid.bin | tee build/ambience-compare-results.txt
java -Dfile.encoding=UTF-8 -cp build/classes:build/test-classes AmbiencePerfSmoke app/src/main/assets/sadie-d1-grid.bin | tee build/ambience-perf-results.txt
java -Dfile.encoding=UTF-8 -cp "build/classes:build/test-classes:$ANDROID" HeadTrackingTest app/src/main/assets/sadie-d1-grid.bin | tee build/head-tracking-results.txt
mkdir -p build/baseline12-classes
javac -encoding UTF-8 -source 8 -target 8 -d build/baseline12-classes baseline-0.12/MasterDynamics.java
java -Dbaseline=true -Dfile.encoding=UTF-8 -cp build/baseline12-classes:build/classes:build/test-classes BassVocalProbe | tee build/baseline12-bass-vocal-results.txt
python3 tests/verify-balanced.py | tee build/balanced-static-results.txt
