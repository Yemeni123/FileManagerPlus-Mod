# File Manager + Mod

This build uses the repository APK (Git blob `856e9521674ef89e0d4c00ee0d8f609eaec75a50`) with application ID `com.alphainventor.filemanager.mod`. A small plus badge distinguishes its launcher icon. Storage grants and preferences are separate from the original app.

## שימוש

במסך ההגדרות פותחים את **הגדרות תוספות** בסרגל העליון או בתפריט שלו. כל שלושת המתגים כבויים בהתקנה חדשה. חוזרים למסך הראשי כדי לראות את הפעולות בתחתית המסך. אפשר לגלול את הסרגל לצדדים.

* **כרטיסיות** — לחיצה על ‎+ כרטיסייה פותחת מסך בית נפרד. בחירת מספר מחזירה למשימה המתאימה. לחיצה ארוכה על הכרטיסייה הפעילה מאפשרת לסגור אותה. Android מנהל את המשימות ועשוי לפנות אותן מהזיכרון.
* **חלונות צפים** — לחיצה על חלון צף פותחת את הסייר מעל המסך הנוכחי. גוררים באמצעות הזזה וסוגרים באמצעות סגור.
* **מסך מפוצל** — פיצול מבקש מ־Android לפתוח משימה סמוכה. נדרש Android 7 ומעלה. במכשירים מסוימים יש להיכנס קודם למצב מסך מפוצל מתפריט היישומים האחרונים. המערכת עשויה לפתוח משימה במסך מלא.

## Build

Use a clean sibling directory named work next to a checkout named repo. Place Apktool 2.11.1 (a.jar), Eclipse ECJ 3.39.0 (ecj.jar), Android 35 android.jar and build tools 35 (android-15/) in work. Supply a private release.p12 and its single-line password file pass outside Git. Run from work with Java 21.

```sh
set -eu
test "$(git hash-object ../repo/*.apk)" = 856e9521674ef89e0d4c00ee0d8f609eaec75a50
java -jar a.jar d -p framework ../repo/*.apk -o decoded
python3 ../repo/patch.py
java -jar a.jar b -p framework decoded -o base.apk
bash ../repo/package.sh
bash ../repo/test.sh
```

The candidate branch contains the two signed APKs under candidate/ and SHA256SUMS at root. The probe is only for emulator tests. Distribute FileManagerPlus-Mod.apk alone. The verification workflow needs a draft release named windows-1.
