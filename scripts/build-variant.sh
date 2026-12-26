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
# توقيع ثابت: بدونه يولّد كل تشغيل مفتاحًا جديدًا فيرفض الهاتف التحديث فوق النسخة المثبّتة
# إن لم يُرفع ملف المفتاح إلى GitHub نفكّه من النسخة النصية المرفقة (نفس المفتاح تمامًا)
if [ ! -f keystore/debug.keystore ]; then mkdir -p keystore && base64 -d scripts/debug.keystore.b64 > keystore/debug.keystore; fi
mkdir -p "$HOME/.android" && cp keystore/debug.keystore "$HOME/.android/debug.keystore"
(cd android && ./gradlew assembleDebug --no-daemon)
cp android/app/build/outputs/apk/debug/app-debug.apk "$OUT"
AS=$(ls -d "${ANDROID_HOME:-/usr/local/lib/android/sdk}"/build-tools/*/apksigner 2>/dev/null | tail -1 || true)
[ -n "$AS" ] && "$AS" verify --print-certs "$OUT" | head -3 || true
cp /tmp/capacitor.base.json capacitor.config.json
echo "تم بناء $OUT"
