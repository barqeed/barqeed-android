#!/usr/bin/env bash
# يُشغَّل بعد: npx cap add android
set -euo pipefail
JAVA_DIR="android/app/src/main/java/com/barqeed/app"
mkdir -p "$JAVA_DIR"
cp native/SecureScreenPlugin.java native/TvBridgePlugin.java native/MainActivity.java "$JAVA_DIR/"

MAN="android/app/src/main/AndroidManifest.xml"

# صلاحيات
for p in CAMERA RECORD_AUDIO MODIFY_AUDIO_SETTINGS POST_NOTIFICATIONS VIBRATE; do
  grep -q "android.permission.$p" "$MAN" || sed -i "s#<application#<uses-permission android:name=\"android.permission.$p\" />\n    <application#" "$MAN"
done
grep -q 'uses-feature android:name="android.hardware.camera"' "$MAN" || sed -i 's#<application#<uses-feature android:name="android.hardware.camera" android:required="false" />\n    <application#' "$MAN"

# دعم التلفاز: لا يتطلب شاشة لمس، ويدعم Leanback
grep -q 'android.hardware.touchscreen' "$MAN" || sed -i 's#<application#<uses-feature android:name="android.hardware.touchscreen" android:required="false" />\n    <application#' "$MAN"
grep -q 'android.software.leanback' "$MAN" || sed -i 's#<application#<uses-feature android:name="android.software.leanback" android:required="false" />\n    <application#' "$MAN"
if ! grep -q 'LEANBACK_LAUNCHER' "$MAN"; then
  sed -i 's#<category android:name="android.intent.category.LAUNCHER" />#<category android:name="android.intent.category.LAUNCHER" />\n                <category android:name="android.intent.category.LEANBACK_LAUNCHER" />#' "$MAN"
fi
grep -q 'LEANBACK_LAUNCHER' "$MAN" || { echo "تعذر إضافة LEANBACK_LAUNCHER إلى المانيفست"; exit 1; }

# رؤية خدمة التعرف على الكلام (أندرويد 11 فأعلى)
grep -q 'android.speech.RecognitionService' "$MAN" || sed -i 's#<application#<queries>\n        <intent>\n            <action android:name="android.speech.RecognitionService" />\n        </intent>\n    </queries>\n    <application#' "$MAN"

# لوحة مفاتيح النظام: تصغير الصفحة بدل تغطية الحقل
grep -q 'windowSoftInputMode' "$MAN" || sed -i 's#<activity#<activity android:windowSoftInputMode="adjustResize"#' "$MAN"

# رابط عميق لعودة دخول Google من المتصفح: barqeed://auth
if ! grep -q 'android:scheme="barqeed"' "$MAN"; then
  python3 - "$MAN" <<'PY'
import sys
p=sys.argv[1]; s=open(p,encoding='utf-8').read()
f='''
            <intent-filter>
                <action android:name="android.intent.action.VIEW" />
                <category android:name="android.intent.category.DEFAULT" />
                <category android:name="android.intent.category.BROWSABLE" />
                <data android:scheme="barqeed" android:host="auth" />
            </intent-filter>
        '''
i=s.index('</activity>')
open(p,'w',encoding='utf-8').write(s[:i]+f+s[i:])
PY
fi
grep -q 'android:scheme="barqeed"' "$MAN" || { echo "تعذر إضافة رابط barqeed://auth"; exit 1; }

# رقم الإصدار يزيد مع كل بناء كي يقبل الهاتف التحديث
GR="android/app/build.gradle"
[ -f "$GR" ] && sed -i -E "s/versionCode [0-9]+/versionCode ${GITHUB_RUN_NUMBER:-1}/; s/versionName \"[^\"]*\"/versionName \"1.${GITHUB_RUN_NUMBER:-0}\"/" "$GR"
grep -n "versionCode\|versionName" "$GR" || true

# بانر الشاشة الرئيسية للتلفاز (320x180)
mkdir -p android/app/src/main/res/drawable
BN="android/app/src/main/res/drawable/tv_banner.png"
if command -v convert >/dev/null 2>&1 && [ -f resources/icon.png ]; then
  convert -size 320x180 xc:'#0b1a19' \( resources/icon.png -resize 120x120 \) -gravity center -composite "$BN" || cp resources/icon.png "$BN"
else
  cp resources/icon.png "$BN"
fi
grep -q 'android:banner' "$MAN" || sed -i 's#<application#<application android:banner="@drawable/tv_banner"#' "$MAN"

# الأيقونة والشاشة الافتتاحية
if [ -f resources/icon.png ]; then
  npx --yes @capacitor/assets generate --android --iconBackgroundColor '#0b1a19' --iconBackgroundColorDark '#0b1a19' --splashBackgroundColor '#0b1a19' --splashBackgroundColorDark '#0b1a19' || echo "تخطي توليد الأيقونة"
fi
echo "تم تجهيز مشروع الأندرويد"
