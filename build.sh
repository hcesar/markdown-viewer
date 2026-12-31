#!/usr/bin/env bash
# Build do Markdown Viewer sem Gradle: aapt2 + javac + d8 + zipalign + apksigner.
set -euo pipefail
cd "$(dirname "$0")"

TOOLS="${TOOLS:-$HOME/workspace/tools}"
# JDK 17: o d8 das build-tools 34 quebra (NPE) rodando no JDK 21
export JAVA_HOME="${JAVA_HOME:-$TOOLS/android/jdk}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_HOME:-$TOOLS/android/sdk}"
BT="$SDK/build-tools/36.0.0"
PLATFORM="$SDK/platforms/android-36/android.jar"
VERSION="$(grep -o 'android:versionName="[^"]*"' AndroidManifest.xml | cut -d'"' -f2)"
OUT="MarkdownViewer-$VERSION.apk"
WORK="build"
KEYSTORE="markdown-viewer.keystore"
: "${KEYSTORE_PASSWORD:?defina KEYSTORE_PASSWORD com a senha da keystore}"

rm -rf "$WORK"
mkdir -p "$WORK/res" "$WORK/classes" "$WORK/dex"

# Recursos
"$BT/aapt2" compile --dir res -o "$WORK/res.zip"
"$BT/aapt2" link -o "$WORK/unsigned.apk" \
  -I "$PLATFORM" \
  --manifest AndroidManifest.xml \
  "$WORK/res.zip"

# Java -> class -> dex
javac --release 8 -encoding UTF-8 -cp "$PLATFORM" \
  -d "$WORK/classes" src/app/mdviewer/MainActivity.java
"$BT/d8" --lib "$PLATFORM" --min-api 26 --output "$WORK/dex" \
  $(find "$WORK/classes" -name '*.class')

# Junta dex no APK
cp "$WORK/unsigned.apk" "$WORK/with-dex.apk"
(cd "$WORK/dex" && zip -q ../with-dex.apk classes.dex)

# Alinha e assina
"$BT/zipalign" -f 4 "$WORK/with-dex.apk" "$WORK/aligned.apk"

if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -keystore "$KEYSTORE" -alias markdown \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$KEYSTORE_PASSWORD" -keypass "$KEYSTORE_PASSWORD" \
    -dname "CN=Markdown Viewer, O=Henrique, C=BR" >/dev/null 2>&1
  echo "Keystore criado: $KEYSTORE (guarde para atualizar o app depois)"
fi

"$BT/apksigner" sign --ks "$KEYSTORE" \
  --ks-pass "pass:$KEYSTORE_PASSWORD" --key-pass "pass:$KEYSTORE_PASSWORD" \
  --out "$OUT" "$WORK/aligned.apk"

"$BT/apksigner" verify --verbose "$OUT" | head -5
ls -la "$OUT"
