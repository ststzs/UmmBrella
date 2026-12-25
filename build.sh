#!/bin/bash
# Pravi UmmBrella-<verzija>.apk. Treba: javac, aapt, dalvik-exchange, zipalign, apksigner (Ubuntu paketi).
set -euo pipefail
cd "$(dirname "$0")"
JAR="$PWD/android-34.jar" # iz paketa platform-34
if [ ! -f "$JAR" ]; then
    curl -fsSL -o platform.zip https://dl.google.com/android/repository/platform-34-ext7_r03.zip
    unzip -p platform.zip android-34/android.jar > "$JAR.tmp" && mv "$JAR.tmp" "$JAR"
    rm -f platform.zip
fi
# Lozinka kljuca: promjenljiva KEY_PASS ili fajl kljuc.pass (nije u repozitoriju).
export KEY_PASS="${KEY_PASS:-$(cat kljuc.pass 2>/dev/null || true)}"
[ -n "$KEY_PASS" ] || { echo "Postavi KEY_PASS ili napravi kljuc.pass" >&2; exit 1; }
rm -rf build; mkdir -p build/classes build/test
[ -f kljuc.jks ] || keytool -genkeypair -keystore kljuc.jks -storepass:env KEY_PASS -alias app \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Kisobran"
mkdir -p build/gen; aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -I "$JAR"
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath $JAR -d build/classes src/ba/kisobran/app/*.java build/gen/ba/kisobran/app/R.java
javac -encoding UTF-8 -d build/test src/ba/kisobran/app/{Forecast,Daily,Text,Palette,Update,Drift,Outing,Report,Facts,Webp,Sample,Outfit}.java test/*.java
java -Dstdout.encoding=UTF-8 -cp build/test ba.kisobran.app.ForecastTest
java -Dstdout.encoding=UTF-8 -cp build/test ba.kisobran.app.TextTest
java -Dstdout.encoding=UTF-8 -cp build/test ba.kisobran.app.DailyTest
java -Dstdout.encoding=UTF-8 -cp build/test ba.kisobran.app.PaletteTest
java -Dstdout.encoding=UTF-8 -cp build/test ba.kisobran.app.UpdateTest
java -Dstdout.encoding=UTF-8 -cp build/test ba.kisobran.app.DriftTest
java -Dstdout.encoding=UTF-8 -cp build/test ba.kisobran.app.OutingTest
java -Dstdout.encoding=UTF-8 -cp build/test ba.kisobran.app.FactsTest
java -Dstdout.encoding=UTF-8 -cp build/test ba.kisobran.app.WebpTest
java -Dstdout.encoding=UTF-8 -cp build/test ba.kisobran.app.SampleTest
java -Dstdout.encoding=UTF-8 -cp build/test ba.kisobran.app.OutfitTest
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
aapt package -f -M AndroidManifest.xml -S res -A assets -I $JAR -0 arsc -F build/u.apk
(cd build && aapt add u.apk classes.dex >/dev/null)
zipalign -f 4 build/u.apk build/a.apk
VER=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml)
apksigner sign --ks kljuc.jks --ks-pass env:KEY_PASS --out "UmmBrella-$VER.apk" build/a.apk
rm -f "UmmBrella-$VER.apk.idsig"
