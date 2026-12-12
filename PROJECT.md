# File Manager + Mod

This build uses the repository APK (Git blob `856e9521674ef89e0d4c00ee0d8f609eaec75a50`) with application ID `com.alphainventor.filemanager.mod`. A small plus badge distinguishes its launcher icon. Storage grants and preferences are separate from the original app.

## שימוש

פותחים את התפריט הצדדי הקיים באמצעות סמל התפריט או החלקה מהקצה. בתחתית התפריט לוחצים על **הגדרות תוספות**, מסמנים את הפעולות הרצויות ולוחצים על **סיום**. אפשר לגלול את אזור התוספות למעלה ולמטה.

* **חלונות פתוחים** — מתחת לפעולות מופיעים החלון הראשי, הכרטיסיות והחלונות הצפים הפעילים. נקודה מסמנת את המסך הנוכחי. לחיצה על שם מחזירה למסך ולחיצה ארוכה מאפשרת לסגור אותו, למעט החלון הראשי.
* **כרטיסיות וחלונות צפים** — לחיצה על ‎+ כרטיסייה או חלון צף פותחת מסך בתוך משימת האפליקציה. אפשר לפתוח עד 16 מכל סוג. בחלון צף גוררים את ידית ההזזה בתפריט הצדדי. הרשימה משקפת את המסכים החיים בתהליך ויכולה להתאפס אם Android מפנה אותו.
* **מסך מפוצל** — Android 7 ומעלה פותח משימה סמוכה לפי תמיכת המכשיר. המשימה הנוספת מסומנת להסתרה ברשימת היישומים האחרונים. במכשירים מסוימים צריך לבחור קודם מצב מסך מפוצל במערכת.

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

The candidate branch contains the two signed APKs under candidate/ and SHA256SUMS at root. The probe is only for emulator tests. Distribute FileManagerPlus-Mod.apk alone. The verification workflow needs a draft release named windows-3.
