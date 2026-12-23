#!/data/data/com.termux/files/usr/bin/bash
set -e

ROOT="$HOME/ultron-android"
SDK="$HOME/android-sdk/platforms/android-35/android.jar"
OUT="$ROOT/build/v1.6-onnx-test"

cd "$ROOT"

mkdir -p "$OUT/classes" "$OUT/generated" "$OUT/dex" "$OUT/lib/arm64-v8a"

echo "[1/6] Compiling resources..."
aapt2 compile -o "$OUT/resources.zip" app/res/values/strings.xml

echo "[2/6] Linking manifest..."
aapt2 link -I "$SDK" --manifest app/AndroidManifest.xml \
  --java "$OUT/generated" -A app/src/main/assets -o "$OUT/base.apk" "$OUT/resources.zip"

echo "[3/6] Compiling Java sources with ONNX..."
javac -source 8 -target 8 -bootclasspath "$SDK" \
  -classpath "$ROOT/app/libs/onnxruntime-android.jar" \
  -d "$OUT/classes" "$OUT/generated/com/ultron/assistant/R.java" \
  $(find app/src/main/java -name '*.java' -type f)

echo "[4/6] Creating DEX with ONNX..."
d8 --lib "$SDK" --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class' -type f) \
  app/libs/onnxruntime-android.jar

echo "[5/6] Packaging ARM64 libraries..."
cp app/src/main/jniLibs/arm64-v8a/*.so "$OUT/lib/arm64-v8a/"
cp "$OUT/base.apk" "$OUT/ULTRON-unsigned.apk"

cd "$OUT"
zip -q -j ULTRON-unsigned.apk dex/classes.dex
zip -q -r ULTRON-unsigned.apk lib/

echo "[6/6] Aligning APK..."
zipalign -f 4 ULTRON-unsigned.apk ULTRON-aligned.apk

echo "BUILD SUCCESS: $OUT/ULTRON-aligned.apk"
