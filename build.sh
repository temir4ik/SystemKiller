#!/bin/sh
set -e

PROJ=$(cd "$(dirname "$0")" && pwd)
SDK=${ANDROID_SDK:-/root/android-sdk}
BT="$SDK/build-tools/34.0.0"
AJAR="$SDK/platforms/android-34/android.jar"
SYSROOT=/root/x86_64-sysroot

export JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/default-jvm}
export PATH="$JAVA_HOME/bin:$PATH"
export LD_LIBRARY_PATH="$SYSROOT/lib/x86_64-linux-gnu:$SYSROOT/usr/lib/x86_64-linux-gnu:$BT/lib64"

QEMU="qemu-x86_64 -L $SYSROOT"
BUILD="$PROJ/build"

rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex"

echo "==> Compiling resources"
$QEMU "$BT/aapt2" compile --dir "$PROJ/res" -o "$BUILD/resources.zip"

echo "==> Linking resources"
$QEMU "$BT/aapt2" link \
    -o "$BUILD/unsigned.apk" \
    -I "$AJAR" \
    --manifest "$PROJ/AndroidManifest.xml" \
    --java "$BUILD/gen" \
    "$BUILD/resources.zip"

echo "==> Compiling Java"
find "$PROJ/src" "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
LIBS=$(ls "$PROJ"/libs/*.jar | tr '\n' ':')
javac -source 8 -target 8 -encoding UTF-8 \
    -bootclasspath "$AJAR:$BT/core-lambda-stubs.jar" \
    -classpath "$LIBS" \
    -d "$BUILD/classes" \
    @"$BUILD/sources.txt"

echo "==> Dexing"
jar cf "$BUILD/classes.jar" -C "$BUILD/classes" .
java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 \
    --min-api 24 \
    --lib "$AJAR" \
    --output "$BUILD/dex" \
    "$BUILD/classes.jar" "$PROJ"/libs/*.jar

echo "==> Packaging"
cp "$BUILD/unsigned.apk" "$BUILD/unaligned.apk"
(cd "$BUILD/dex" && zip -qj "$BUILD/unaligned.apk" classes.dex)
$QEMU "$BT/zipalign" -f 4 "$BUILD/unaligned.apk" "$BUILD/aligned.apk"

if [ ! -f "$PROJ/debug.keystore" ]; then
    keytool -genkeypair \
        -keystore "$PROJ/debug.keystore" \
        -alias androiddebugkey \
        -storepass android \
        -keypass android \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000 \
        -dname "CN=Android Debug,O=Android,C=US"
fi

java -cp "$BT/lib/apksigner.jar" com.android.apksigner.ApkSignerTool sign \
    --ks "$PROJ/debug.keystore" \
    --ks-pass pass:android \
    --key-pass pass:android \
    --out "$PROJ/SystemKiller.apk" \
    "$BUILD/aligned.apk"

echo "==> Done: $PROJ/SystemKiller.apk"
