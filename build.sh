#!/usr/bin/env bash
# Ubuntu: sudo apt install aapt apksigner zipalign dalvik-exchange android-sdk-platform-23 default-jdk-headless
set -e
J=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
rm -rf build && mkdir -p build/obj build/gen
[ -f mi-clave.jks ] || keytool -genkeypair -keystore mi-clave.jks -storepass android -keypass android -alias a -keyalg RSA -validity 10000 -dname CN=climaf3n1x
aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -I "$J"
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath "$J" -d build/obj src/mx/clima/*.java build/gen/mx/clima/R.java
dalvik-exchange --dex --min-sdk-version=24 --output=build/classes.dex build/obj
aapt package -f -M AndroidManifest.xml -S res -I "$J" -A assets -0 arsc --min-sdk-version 24 --target-sdk-version 34 -F build/u.apk
(cd build && aapt add u.apk classes.dex)
zipalign -f 4 build/u.apk build/a.apk
apksigner sign --ks mi-clave.jks --ks-pass pass:android --out climaf3n1x.apk build/a.apk
