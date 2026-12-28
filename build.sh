#!/bin/bash
set -eu
umask 077
cd "$(dirname "$0")"
B=$(realpath "${BUILD_DIR:-.build}")
T=$B/android-15
J=$B/android-35/android.jar
O=$(mktemp -d)
trap 'rm -rf "$O"' EXIT
mkdir -p "$O/classes"
"$T/aapt2" compile --dir res -o "$O/res.zip"
"$T/aapt2" link -I "$J" --manifest AndroidManifest.xml -A assets --java "$O" -o "$O/app.apk" "$O/res.zip"
libs=("$B"/{api,provider,shared,aidl,annotation}.jar)
java -jar "$B"/ecj*.jar -1.8 -proc:none -encoding UTF-8 -bootclasspath "$J" -classpath "$(IFS=:; echo "${libs[*]}"):$T/core-lambda-stubs.jar" -d "$O/classes" src/*.java "$O"/br/k56/diagnostico/R.java
(cd "$O/classes"; zip -qr "$O/app.jar" .)
"$T/d8" --min-api 30 --lib "$J" --output "$O" "$O/app.jar" "${libs[@]}"
(cd "$O"; zip -q app.apk classes*.dex)
"$T/zipalign" -f 4 "$O/app.apk" "$O/aligned.apk"
if [ ! -e "$B/sign.p12" ]; then
 openssl rand -hex 24 > "$B/pass"
 keytool -genkeypair -alias k56 -keystore "$B/sign.p12" -storepass:file "$B/pass" -dname 'CN=K56 Diagnostics' -keyalg RSA -keysize 3072 -validity 10000
fi
"$T/apksigner" sign --ks "$B/sign.p12" --ks-pass file:"$B/pass" --v4-signing-enabled false --out "$B/K56-Diagnostics.apk" "$O/aligned.apk"
"$T/apksigner" verify --verbose "$B/K56-Diagnostics.apk"
