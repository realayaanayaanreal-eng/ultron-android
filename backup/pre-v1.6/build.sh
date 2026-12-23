#!/data/data/com.termux/files/usr/bin/bash
set -e

ROOT="$HOME/ultron-android"
SDK="$HOME/android-sdk/platforms/android-35/android.jar"
OUT="$ROOT/build/v1.5"
KEY="$ROOT/ultron-test.keystore"

cd "$ROOT"

mkdir -p "$OUT/classes" "$OUT/generated" "$OUT/dex"

echo "[1/5] Compiling resources..."
aapt2 compile -o "$OUT/resources.zip" app/res/values/strings.xml

echo "[2/5] Linking Android manifest..."
aapt2 link -I "$SDK" \
  --manifest app/AndroidManifest.xml \
  --java "$OUT/generated" \
  -o "$OUT/base.apk" \
  "$OUT/resources.zip"

echo "[3/5] Compiling Java..."
javac -source 8 -target 8 \
  -bootclasspath "$SDK" \
  -d "$OUT/classes" \
  "$OUT/generated/com/ultron/assistant/R.java" \
  app/src/main/java/com/ultron/assistant/MainActivity.java \
  app/src/main/java/com/ultron/assistant/VoiceReceiver.java

echo "[4/5] Creating DEX..."
d8 --lib "$SDK" --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')

cp "$OUT/base.apk" "$OUT/ULTRON-unsigned.apk"
cd "$OUT"
zip -q -j ULTRON-unsigned.apk dex/classes.dex

echo "[5/5] Aligning APK..."
zipalign -f 4 ULTRON-unsigned.apk ULTRON-aligned.apk

echo "BUILD SUCCESS: $OUT/ULTRON-aligned.apk"
