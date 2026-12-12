set -eu
mkdir -p probe
echo '<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="modtest.probe"><uses-sdk android:minSdkVersion="24" android:targetSdkVersion="33"/><application/><instrumentation android:name="modtest.Probe" android:targetPackage="com.alphainventor.filemanager.mod"/></manifest>' > probe/AndroidManifest.xml
java -jar ecj.jar -8 -proc:none -cp android.jar -d probe ../repo/Probe.java
android-15/d8 --lib android.jar --min-api 24 --output probe probe/modtest/*.class
android-15/aapt package -f -M probe/AndroidManifest.xml -I android.jar -F probe.apk
zip -jq probe.apk probe/classes.dex
android-15/apksigner sign --ks release.p12 --ks-pass file:pass probe.apk
