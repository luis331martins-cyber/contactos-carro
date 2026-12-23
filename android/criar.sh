#!/usr/bin/env bash
# Cria o APK sem Android Studio.
#   FERRAMENTAS  pasta das build-tools 34 do Android; ANDROID_JAR  android.jar da API 34
#   CHAVE, SENHA ficheiro .p12 e senha para assinar. Nunca os guardes num repositório público.
# Uso: android/criar.sh saida.apk
set -euo pipefail
saida=$(realpath -m "$1"); cd "$(dirname "$0")"; t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
mkdir "$t/c"
"$FERRAMENTAS/aapt2" compile --dir res -o "$t/res.zip"
"$FERRAMENTAS/aapt2" link --java "$t/g" -I "$ANDROID_JAR" --manifest AndroidManifest.xml -o "$t/a.apk" "$t/res.zip"
# -parameters: sem isto, o Java 21 faz falhar o d8 nas classes anónimas
javac -parameters -nowarn -Xlint:-options -source 8 -target 8 -classpath "$ANDROID_JAR" -d "$t/c" $(find src "$t/g" -name "*.java")
"$FERRAMENTAS/d8" --release --min-api 21 --lib "$ANDROID_JAR" --output "$t" $(find "$t/c" -name "*.class")
(cd "$t" && zip -q a.apk classes.dex)
"$FERRAMENTAS/zipalign" -f 4 "$t/a.apk" "$t/b.apk"
"$FERRAMENTAS/apksigner" sign --ks "$CHAVE" --ks-pass env:SENHA --out "$saida" "$t/b.apk"
rm -f "$saida.idsig"
# a app instalada compara-se com este ficheiro para saber se há versão nova
sed -nE 's/.*versionCode="([0-9]+)" android:versionName="([^"]+)".*/{"codigo":\1,"nome":"\2"}/p' AndroidManifest.xml > "$(dirname "$saida")/versao.json"
