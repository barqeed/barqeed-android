#!/usr/bin/env bash
# يُشغَّل بعد: npx cap add android
set -euo pipefail
JAVA_DIR="android/app/src/main/java/com/barqeed/app"
mkdir -p "$JAVA_DIR"
cp native/SecureScreenPlugin.java native/MainActivity.java "$JAVA_DIR/"

MAN="android/app/src/main/AndroidManifest.xml"
for p in CAMERA RECORD_AUDIO MODIFY_AUDIO_SETTINGS POST_NOTIFICATIONS VIBRATE; do
  grep -q "android.permission.$p" "$MAN" || sed -i "s#<application#<uses-permission android:name=\"android.permission.$p\" />\n    <application#" "$MAN"
done
grep -q 'uses-feature android:name="android.hardware.camera"' "$MAN" || sed -i 's#<application#<uses-feature android:name="android.hardware.camera" android:required="false" />\n    <application#' "$MAN"

# الأيقونة والشاشة الافتتاحية
if [ -f resources/icon.png ]; then
  npx --yes @capacitor/assets generate --android --iconBackgroundColor '#0b1a19' --iconBackgroundColorDark '#0b1a19' --splashBackgroundColor '#0b1a19' --splashBackgroundColorDark '#0b1a19' || echo "تخطي توليد الأيقونة"
fi
echo "تم تجهيز مشروع الأندرويد"
