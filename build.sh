#!/bin/bash
# Compila sin Gradle, con las herramientas de Ubuntu/Debian:
#   sudo apt install aapt apksigner zipalign dalvik-exchange libandroid-23-java android-sdk-platform-23 default-jdk zip
#   KEYSTORE=clave.jks KSPASS=contraseña ./build.sh Rubi.apk
# Sin KEYSTORE firma con una clave de usar y tirar: esa APK no se puede instalar encima de otra ya instalada.
set -euo pipefail
OUT="$(realpath -m "${1:-Rubi.apk}")"
[ -n "${KEYSTORE:-}" ] && KEYSTORE="$(realpath "$KEYSTORE")"
cd "$(dirname "$0")"
if [ -z "${KEYSTORE:-}" ]; then
  export KSPASS=provisional; KEYSTORE=$(mktemp -u).jks
  keytool -genkeypair -keystore "$KEYSTORE" -storepass "$KSPASS" -alias prueba -keyalg RSA -keysize 2048 -validity 365 -dname CN=Prueba
fi
SDK=/usr/lib/android-sdk/platforms/android-23/android.jar
S=app/src/main; B=$(mktemp -d); mkdir -p $B/gen $B/cls
sed 's|<manifest |<manifest package="com.nocturno.player" |' $S/AndroidManifest.xml > $B/AndroidManifest.xml
aapt package -f -m -J $B/gen -M $B/AndroidManifest.xml -S $S/res -A $S/assets -I $SDK -F $B/a.apk \
  --min-sdk-version 23 --target-sdk-version 28 --version-code 10 --version-name 5.0
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath $SDK -d $B/cls $(find $S/java $B/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=23 --output=$B/classes.dex $B/cls
(cd $B && zip -q a.apk classes.dex)
zipalign -f 4 $B/a.apk $B/b.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:KSPASS --out "$OUT" $B/b.apk
