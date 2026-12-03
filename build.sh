#!/data/user/0/ai.antigem/files/usr/bin/bash
# On-device APK build for ChandanMotion (no Gradle, no Android SDK install).
set -e
cd "$(dirname "$0")"

SDK="${ANDROID_JAR:-../bm-ref/sdk/android-34/android.jar}"
OUT=build
NAME="ChandanMotion-2.0"
rm -rf $OUT/gen $OUT/obj $OUT/dex $OUT/res.zip $OUT/base.apk $OUT/raw.apk $OUT/unsigned.apk
mkdir -p $OUT/gen $OUT/obj $OUT/dex

echo "[1/6] resources"
aapt2 compile --dir app/res -o $OUT/res.zip

echo "[2/6] link"
aapt2 link -o $OUT/base.apk -I "$SDK" \
  --manifest app/AndroidManifest.xml --auto-add-overlay -R $OUT/res.zip \
  -A app/assets \
  --java $OUT/gen \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 2 --version-name 2.0 \
  --no-version-vectors

echo "[3/6] javac"
find app/src $OUT/gen -name '*.java' > $OUT/sources.txt
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath "$SDK" -cp "$SDK" \
  -d $OUT/obj @$OUT/sources.txt

echo "[4/6] dex"
find $OUT/obj -name '*.class' > $OUT/classes.txt
d8 --lib "$SDK" --min-api 26 --release --output $OUT/dex @$OUT/classes.txt

echo "[5/6] package"
cp $OUT/base.apk $OUT/raw.apk
(cd $OUT && zip -q -j raw.apk dex/classes.dex)
python3 tools/align.py $OUT/raw.apk $OUT/unsigned.apk

echo "[6/6] sign"
apksigner sign --ks build/chandanmotion.keystore --ks-pass pass:chandanmotion \
  --key-pass pass:chandanmotion --ks-key-alias cm \
  --min-sdk-version 26 --out "$OUT/$NAME.apk" $OUT/unsigned.apk

ls -lh "$OUT/$NAME.apk"
echo "OK -> $OUT/$NAME.apk"
