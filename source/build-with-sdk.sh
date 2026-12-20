#!/usr/bin/env bash
# Dependency-light development build. Requires a JDK 17 (Filament 1.51.0 is Java 17
# bytecode), Python 3, OpenSSL, Android platform 35 and Android build tools 35.0.0.
# Run on Linux/macOS.
set -euo pipefail
umask 077
cd "$(dirname "$0")"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
: "${SDK:?Set ANDROID_SDK_ROOT to your Android SDK directory}"
TOOLS="${BUILD_TOOLS_DIR:-$SDK/build-tools/35.0.0}"
ANDROID="${ANDROID_JAR:-$SDK/platforms/android-35/android.jar}"
# Filament 1.51.0 ships Java 17 class files; prefer JAVA_HOME's javac when set.
JAVAC="javac"
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/javac" ]; then JAVAC="$JAVA_HOME/bin/javac"; fi
mkdir -p build/gen .dev-signing
rm -rf build/classes
mkdir -p build/classes
python3 - <<'PY'
from pathlib import Path
s=Path('app/src/main/AndroidManifest.xml').read_text().replace('<manifest ','<manifest package="in.roomstage.cinema" ',1)
Path('build/AndroidManifest.xml').write_text(s)
PY
"$TOOLS/aapt2" compile --dir app/src/main/res -o build/resources.zip
"$TOOLS/aapt2" link -o build/resources.apk --manifest build/AndroidManifest.xml -I "$ANDROID" --java build/gen --min-sdk-version 26 --target-sdk-version 35 --version-code 30 --version-name 0.5.4 -A app/src/main/assets build/resources.zip
find app/src/main/java build/gen -name '*.java' > build/java-sources.txt
"$JAVAC" -source 8 -target 8 -encoding UTF-8 -nowarn -classpath "$ANDROID:$(echo third_party/libs/*.jar | tr ' ' ':')" -d build/classes @build/java-sources.txt
find build/classes -name '*.class' > build/class-sources.txt
"$TOOLS/d8" --lib "$ANDROID" --min-api 26 --output build @build/class-sources.txt third_party/libs/*.jar
python3 - <<'PY'
import shutil,zipfile,os,glob
shutil.copyfile('build/resources.apk','build/unsigned.apk')
with zipfile.ZipFile('build/unsigned.apk','a',zipfile.ZIP_DEFLATED) as z:
    z.write('build/classes.dex','classes.dex')
    # Package Google Filament native libraries under lib/<abi>/
    for so in sorted(glob.glob('third_party/filament/jni/*/*.so')):
        abi=os.path.basename(os.path.dirname(so))
        arc='lib/%s/%s'%(abi,os.path.basename(so))
        z.write(so,arc)
PY
"$TOOLS/zipalign" -f 4 build/unsigned.apk build/aligned.apk
if [ ! -f .dev-signing/development.pk8 ]; then
    openssl req -x509 -newkey rsa:2048 -keyout .dev-signing/development-key.pem -out .dev-signing/development-cert.pem -days 3650 -nodes -subj '/CN=RoomStage Cinema Preview'
    openssl pkcs8 -topk8 -inform PEM -outform DER -in .dev-signing/development-key.pem -out .dev-signing/development.pk8 -nocrypt
fi
if [ -n "${ROOMSTAGE_SIGNING_KEY:-}" ] && [ -n "${ROOMSTAGE_SIGNING_CERT:-}" ]; then
    # Original preview certificate (owner-supplied, kept outside the source tree).
    "$TOOLS/apksigner" sign --key "$ROOMSTAGE_SIGNING_KEY" --cert "$ROOMSTAGE_SIGNING_CERT" --out build/RoomStage-Cinema-0.5.4.apk build/aligned.apk
    "$TOOLS/apksigner" verify --verbose --print-certs build/RoomStage-Cinema-0.5.4.apk | grep 'SHA-256 digest'
    echo 'Created build/RoomStage-Cinema-0.5.4.apk (ORIGINAL preview certificate — same-certificate update; verify the printed SHA-256 digest is f7317495a0e9e38d20610d1fd66289309717bba3a39c177c4118acaa5c31327a).'
else
    "$TOOLS/apksigner" sign --key .dev-signing/development.pk8 --cert .dev-signing/development-cert.pem --out build/RoomStage-Cinema-0.5.4.apk build/aligned.apk
    "$TOOLS/apksigner" verify --verbose build/RoomStage-Cinema-0.5.4.apk
    echo 'Created build/RoomStage-Cinema-0.5.4.apk (local development signature — NOT update-compatible with the installed certificate; set ROOMSTAGE_SIGNING_KEY/ROOMSTAGE_SIGNING_CERT for the original certificate).'
fi
