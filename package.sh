set -eu
src=$(dirname "$(realpath "$0")")
mkdir -p classes dex
java -jar ecj.jar -8 -proc:none -cp android.jar -d classes "$src/Windows.java"
android-15/d8 --min-api 21 --lib android.jar --output dex classes/mod/*.class
cp base.apk combined.apk
cp dex/classes.dex classes5.dex
zip -q combined.apk classes5.dex
android-15/zipalign -f -p 4 combined.apk aligned.apk
android-15/apksigner sign --ks release.p12 --ks-pass file:pass --out FileManagerPlus-Mod.apk aligned.apk
android-15/apksigner verify --verbose FileManagerPlus-Mod.apk
