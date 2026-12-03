#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:-/workspace/android-sdk}; BT=$SDK/build-tools/35.0.0; JAR=$SDK/platforms/android-34/android.jar
OUT=salida; rm -rf $OUT; mkdir -p $OUT/classes $OUT/dex
$BT/aapt2 link -o $OUT/base.apk -I $JAR --manifest AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 34 
javac --release 8 -encoding UTF-8 -nowarn -classpath $JAR -d $OUT/classes $(find src -name '*.java') 2>&1 | grep -v "^warning\|^Note" || true
$BT/d8 --min-api 26 --release --lib $JAR --output $OUT/dex $(find $OUT/classes -name '*.class')
python3 -c "import zipfile,sys;z=zipfile.ZipFile(sys.argv[1],'a',zipfile.ZIP_DEFLATED);z.write(sys.argv[2],'classes.dex');z.close()" $OUT/base.apk $OUT/dex/classes.dex
$BT/zipalign -f -p 4 $OUT/base.apk $OUT/al.apk
$BT/apksigner sign --ks ../../firma/cuadrantes.jks --ks-pass pass:cuadrantes --key-pass pass:cuadrantes --out Lab.apk $OUT/al.apk
ls -la Lab.apk
