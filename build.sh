#!/bin/sh
# Builds 365cycle-HR.apk using only Ubuntu packages:
#   sudo apt install openjdk-21-jdk-headless aapt aidl apksigner dalvik-exchange libandroid-23-java zipalign
set -e
cd "$(dirname "$0")"
SDK=/usr/lib/android-sdk/platforms/android-23
rm -rf build && mkdir -p build/gen build/classes
# The app shows its own license, so it always ships the current one.
cp LICENSE src/main/assets/LICENSE.txt
aapt package -f -m -J build/gen -M src/main/AndroidManifest.xml -S src/main/res -A src/main/assets -I $SDK/android.jar -F build/base.apk
for f in IHandler IKarooExtension IKarooSystem; do
  aidl -p$SDK/framework.aidl -Isrc/main/aidl -obuild/gen src/main/aidl/io/hammerhead/karooext/aidl/$f.aidl
done
javac -nowarn -Xlint:-options -encoding UTF-8 -source 8 -target 8 -bootclasspath $SDK/android.jar -cp libs/antpluginlib_3-9-0.jar:libs/antlib_4-16-0.jar -d build/classes \
  $(find src/main/java build/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=23 --output=build/classes.dex build/classes libs/antpluginlib_3-9-0.jar libs/antlib_4-16-0.jar
(cd build && aapt add base.apk classes.dex >/dev/null)
zipalign -f 4 build/base.apk build/aligned.apk
# Keep packhr.keystore: updates only install over the app when signed with the same key.
[ -f packhr.keystore ] || keytool -genkeypair -keystore packhr.keystore -storepass packhr -keypass packhr \
  -alias packhr -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Pack HR"
apksigner sign --min-sdk-version 23 --ks packhr.keystore --ks-pass pass:packhr --out 365cycle-HR.apk build/aligned.apk
echo "Built 365cycle-HR.apk"
