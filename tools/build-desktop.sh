#!/bin/bash
# Build a signed Neaux APK on a desktop Linux box with aapt2 + javac + d8 + apksigner.
# No Gradle or Android Studio needed. Set SDK_JAR / BUILD_TOOLS if yours are elsewhere.
#   tools/build-desktop.sh [github|fdroid]
# Output: build/neaux-debug.apk
set -euo pipefail
cd "$(dirname "$0")/.."

SDK_JAR=${SDK_JAR:-$HOME/android-sdk/android-36/android.jar}
BUILD_TOOLS=${BUILD_TOOLS:-$HOME/android-sdk/android-16}
FLAVOR=${1:-github}
PACKAGE=app.neaux.assistant
SRC=app/src/main
INFO=$SRC/java/app/neaux/assistant/BuildInfo.java
OUT=build

VERSION_NAME=$(sed -n 's/.*VERSION = "\(.*\)";/\1/p' "$INFO")
VERSION_CODE=$(sed -n 's/.*VERSION_CODE = \([0-9]*\);/\1/p' "$INFO")

for t in javac keytool python3; do
  command -v "$t" >/dev/null || { echo "$t missing" >&2; exit 1; }
done
for f in "$SDK_JAR" "$BUILD_TOOLS/aapt2" "$BUILD_TOOLS/lib/d8.jar" "$BUILD_TOOLS/lib/apksigner.jar"; do
  [ -f "$f" ] || { echo "missing $f" >&2; exit 1; }
done

rm -rf "$OUT/gen" "$OUT/classes" "$OUT/dex"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "1/6 resources"
"$BUILD_TOOLS/aapt2" compile --dir "$SRC/res" -o "$OUT/res.zip"

echo "2/6 link"
sed "s|<manifest |<manifest package=\"$PACKAGE\" |" "$SRC/AndroidManifest.xml" > "$OUT/AndroidManifest.xml"
"$BUILD_TOOLS/aapt2" link -I "$SDK_JAR" --manifest "$OUT/AndroidManifest.xml" \
  --min-sdk-version 30 --target-sdk-version 36 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  -A "$SRC/assets" --java "$OUT/gen" -o "$OUT/base.apk" "$OUT/res.zip"

echo "3/6 java"
javac --release 8 -classpath "$SDK_JAR" -Xlint:-options -encoding UTF-8 -nowarn \
  -d "$OUT/classes" $(find "$SRC/java" "app/src/$FLAVOR/java" "$OUT/gen" -name '*.java')

echo "4/6 dex"
java -Xmx1g -cp "$BUILD_TOOLS/lib/d8.jar" com.android.tools.r8.D8 \
  --release --min-api 30 --lib "$SDK_JAR" --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')

echo "5/6 package"
python3 - "$OUT/base.apk" "$OUT/dex/classes.dex" "$SRC/jniLibs" "$OUT/unaligned.apk" <<'EOF'
import os, sys, zipfile
src, dex, jni, dst = sys.argv[1:]
with zipfile.ZipFile(src) as zin, zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED) as zout:
    for info in zin.infolist():
        out = zipfile.ZipInfo(info.filename, date_time=info.date_time)
        out.compress_type = info.compress_type
        out.external_attr = info.external_attr
        zout.writestr(out, zin.read(info.filename))
    zout.write(dex, "classes.dex")
    if os.path.isdir(jni):
        for abi in sorted(os.listdir(jni)):
            for name in sorted(os.listdir(os.path.join(jni, abi))):
                zout.write(os.path.join(jni, abi, name), "lib/%s/%s" % (abi, name))
EOF
python3 tools/zipalign.py "$OUT/unaligned.apk" "$OUT/aligned.apk"

echo "6/6 sign"
KEYDIR=${KEYDIR:-$HOME/.neaux-keys}
if [ ! -f "$KEYDIR/apps.jks" ]; then
  mkdir -p "$KEYDIR"; chmod 700 "$KEYDIR"
  head -c 24 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 24 > "$KEYDIR/password"
  chmod 600 "$KEYDIR/password"
  keytool -genkeypair -keystore "$KEYDIR/apps.jks" -alias neaux -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$(cat "$KEYDIR/password")" -keypass "$(cat "$KEYDIR/password")" -dname "CN=Neaux" >/dev/null 2>&1
fi
java -Xmx512m -jar "$BUILD_TOOLS/lib/apksigner.jar" sign \
  --ks "$KEYDIR/apps.jks" --ks-key-alias neaux --ks-pass "file:$KEYDIR/password" \
  --out "$OUT/neaux-debug.apk" "$OUT/aligned.apk"
java -Xmx512m -jar "$BUILD_TOOLS/lib/apksigner.jar" verify "$OUT/neaux-debug.apk"
ls -lh "$OUT/neaux-debug.apk"
echo "Built $OUT/neaux-debug.apk ($VERSION_NAME / $VERSION_CODE, $FLAVOR)"
