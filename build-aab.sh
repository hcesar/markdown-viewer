#!/usr/bin/env bash
# Gera o Android App Bundle (.aab) assinado para o Google Play, sem Gradle:
# aapt2 --proto-format + javac + d8 + bundletool + jarsigner.
# A keystore do projeto é a chave de upload (upload key); o Google guarda a
# chave de assinatura do app (Play App Signing).
set -euo pipefail
cd "$(dirname "$0")"

TOOLS="${TOOLS:-$HOME/workspace/tools}"
export JAVA_HOME="${JAVA_HOME:-$TOOLS/android/jdk}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_HOME:-$TOOLS/android/sdk}"
BT="$SDK/build-tools/36.0.0"
PLATFORM="$SDK/platforms/android-36/android.jar"
BUNDLETOOL="$TOOLS/bundletool-all-1.18.1.jar"
VERSION="$(grep -o 'android:versionName="[^"]*"' AndroidManifest.xml | cut -d'"' -f2)"
OUT="MarkdownViewer-$VERSION.aab"
WORK="build-aab"
KEYSTORE="markdown-viewer.keystore"
: "${KEYSTORE_PASSWORD:?defina KEYSTORE_PASSWORD com a senha da keystore}"

rm -rf "$WORK"
mkdir -p "$WORK/res" "$WORK/classes" "$WORK/dex"

"$BT/aapt2" compile --dir res -o "$WORK/res.zip"
"$BT/aapt2" link --proto-format -o "$WORK/base-proto.apk" \
  -I "$PLATFORM" \
  --manifest AndroidManifest.xml \
  "$WORK/res.zip"

javac --release 8 -encoding UTF-8 -cp "$PLATFORM" \
  -d "$WORK/classes" src/app/mdviewer/MainActivity.java
"$BT/d8" --lib "$PLATFORM" --min-api 26 --output "$WORK/dex" \
  $(find "$WORK/classes" -name '*.class')

# Monta o módulo base no formato que o bundletool espera.
python3 - "$WORK" <<'EOF'
import sys, zipfile
work = sys.argv[1]
src = zipfile.ZipFile(f"{work}/base-proto.apk")
with zipfile.ZipFile(f"{work}/base.zip", "w", zipfile.ZIP_DEFLATED) as out:
    for name in src.namelist():
        data = src.read(name)
        if name == "AndroidManifest.xml":
            out.writestr("manifest/AndroidManifest.xml", data)
        elif name in ("resources.arsc", "resources.pb"):
            out.writestr("resources.pb", data)
        elif name.startswith(("res/", "assets/", "lib/")):
            out.writestr(name, data)
    out.write(f"{work}/dex/classes.dex", "dex/classes.dex")
print("base.zip pronto")
EOF

java -jar "$BUNDLETOOL" build-bundle \
  --modules="$WORK/base.zip" \
  --output="$WORK/unsigned.aab"

cp "$WORK/unsigned.aab" "$OUT"
jarsigner -keystore "$KEYSTORE" \
  -storepass "$KEYSTORE_PASSWORD" -keypass "$KEYSTORE_PASSWORD" \
  -sigalg SHA256withRSA -digestalg SHA-256 \
  "$OUT" markdown

java -jar "$BUNDLETOOL" validate --bundle="$OUT"
jarsigner -verify "$OUT"
ls -la "$OUT"
