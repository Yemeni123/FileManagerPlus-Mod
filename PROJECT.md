# File Manager + Mod

This build uses the repository APK (Git blob `856e9521674ef89e0d4c00ee0d8f609eaec75a50`) with application ID `com.alphainventor.filemanager.mod`. A small plus badge distinguishes its launcher icon. Storage grants and preferences are separate from the original app.

## שימוש

פותחים את התפריט הצדדי הקיים באמצעות סמל התפריט או החלקה מהקצה. ליד שלוש הלשוניות המקוריות מופיעים ארבעה סמלים חדשים.

* **ארבעה ריבועים** — פתיחת מדף המסכים וסגירתו. בראש המדף נמצאות הגדרות התוספות. לחיצה על תמונה או שם מחזירה למסך הקיים. לחיצה ארוכה מאפשרת לסגור מסך, למעט החלון הראשי. נקודה מסמנת את המסך הפעיל. תצוגות מקדימות אינן נשמרות כקבצים ומסכים מוגנים אינם מצוירים.
* **פלוס במסגרת**, **מלבן מחולק** ו**מלבנים חופפים** — פתיחת כרטיסייה, פיצול וחלון צף בהתאמה. לחיצה על פעולה כבויה פותחת את ההגדרות. מסמנים את הפעולה, לוחצים על סיום ולוחצים שוב על הסמל.
* **כרטיסיות וחלונות צפים** — לחיצה על ‎+ כרטיסייה או חלון צף פותחת מסך בתוך משימת האפליקציה. אפשר לפתוח עד 16 מכל סוג. בחלון צף גוררים את ידית ההזזה במדף המסכים. הרשימה משקפת את המסכים החיים בתהליך ויכולה להתאפס אם Android מפנה אותו.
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

The candidate branch contains the two signed APKs under candidate/ and SHA256SUMS at root. The probe is only for emulator tests. Distribute FileManagerPlus-Mod.apk alone. The verification workflow needs a draft release named windows-4.
