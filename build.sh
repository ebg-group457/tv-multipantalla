#!/bin/bash
# Compila Cuadrantes sin Gradle: aapt2 + javac + d8 + apksigner.
set -euo pipefail
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:-/workspace/android-sdk}
BT=$SDK/build-tools/35.0.0
JAR=$SDK/platforms/android-34/android.jar
OUT=salida; rm -rf $OUT; mkdir -p $OUT/res $OUT/gen $OUT/classes $OUT/dex
$BT/aapt2 compile --dir app/res -o $OUT/res/res.zip
$BT/aapt2 link -o $OUT/base.apk -I $JAR --manifest app/AndroidManifest.xml -A app/assets \
   --java $OUT/gen --min-sdk-version 26 --target-sdk-version 34 $OUT/res/res.zip
javac --release 8 -encoding UTF-8 -nowarn -classpath $JAR -d $OUT/classes $(find app/src $OUT/gen -name '*.java')
$BT/d8 --min-api 26 --release --lib $JAR --output $OUT/dex $(find $OUT/classes -name '*.class')
cp $OUT/base.apk $OUT/sin_firma.apk
python3 -c "import zipfile,sys;z=zipfile.ZipFile(sys.argv[1],'a',zipfile.ZIP_DEFLATED);z.write(sys.argv[2],'classes.dex');z.close()" $OUT/sin_firma.apk $OUT/dex/classes.dex
$BT/zipalign -f -p 4 $OUT/sin_firma.apk $OUT/alineado.apk
if [ ! -f firma/cuadrantes.jks ]; then
  keytool -genkeypair -keystore firma/cuadrantes.jks -alias cuadrantes -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass cuadrantes -keypass cuadrantes -dname "CN=Cuadrantes, O=EBG, C=CO" >/dev/null 2>&1
fi
$BT/apksigner sign --ks firma/cuadrantes.jks --ks-pass pass:cuadrantes --key-pass pass:cuadrantes --out Cuadrantes.apk $OUT/alineado.apk
$BT/apksigner verify Cuadrantes.apk && ls -la Cuadrantes.apk
