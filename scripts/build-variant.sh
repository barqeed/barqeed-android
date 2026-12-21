#!/usr/bin/env bash
# الاستخدام: bash scripts/build-variant.sh phone|tv
set -euo pipefail
V="${1:-phone}"
mkdir -p out
cp capacitor.config.json /tmp/capacitor.base.json
rm -rf android
if [ "$V" = "tv" ]; then
  node -e "const f='capacitor.config.json',c=require('./'+f);c.appName='Barqeed TV';c.server.url='https://barqeed.web.app/?tv=1';require('fs').writeFileSync(f,JSON.stringify(c,null,2))"
  OUT="out/barqeed-tv.apk"
else
  OUT="out/barqeed.apk"
fi
npx cap add android
bash scripts/patch-android.sh
npx cap sync android
(cd android && ./gradlew assembleDebug --no-daemon)
cp android/app/build/outputs/apk/debug/app-debug.apk "$OUT"
cp /tmp/capacitor.base.json capacitor.config.json
echo "تم بناء $OUT"
