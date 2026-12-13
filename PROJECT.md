# File Manager + Mod

This build uses the repository APK (Git blob `856e9521674ef89e0d4c00ee0d8f609eaec75a50`) with application ID `com.alphainventor.filemanager.mod`. A white-rimmed turquoise and blue four-square badge distinguishes its launcher icon. Storage grants and preferences are separate from the original app.

## שימוש

בתפריט הצדדי לוחצים על סמל ארבעת הריבועים ליד שלוש הלשוניות המקוריות. מדף המסכים מרכז את כל התוספות.

* **כרטיסיות** — מפעילים את המתג ולוחצים על ‎+ כרטיסייה. אפשר לפתוח עד 16 כרטיסיות בתוך משימת האפליקציה.
* **מסך מפוצל** — מפעילים את המתג ולוחצים על פיצול. נדרש Android 7 ומעלה עם תמיכה בפיצול.
* **מסכים פתוחים** — לחיצה על התצוגה המקדימה או על השם מחזירה למסך. לחיצה ארוכה מאפשרת לסגור אותו, למעט החלון הראשי. הרשימה מציגה את המסכים החיים בתהליך.

העדכון שומר על הבחירות הקודמות לכרטיסיות ולפיצול. החלונות הצפים הוסרו.

## שינויים להעברה לגרסאות הבאות

- חיפוש תוך כדי הקלדה מסנן שמות קבצים ותיקיות בתצוגה הנוכחית מהתו הראשון. מחיקה משחזרת את הרשימה. אישור מפעיל את החיפוש המקורי, כולל אפשרויות תיקיות המשנה.
- מדף המסכים מציג פס בחירה יחיד. נגיעה בלשונית מקורית סוגרת אותו ומעבירה אליה את התצוגה.
- קרדיט החיפוש מצטרף לקרדיט התוספות של תמני אסלי בהגדרות ובאודות.
- לפני העברה יש לבדוק את התאמת live_search.py למבנה סייר הקבצים. אם שמות המחלקות או מבנה המסנן השתנו, הבנייה נעצרת ונדרשת התאמה.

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

The candidate branch contains the two signed APKs under candidate/ and SHA256SUMS at root. The probe is only for emulator tests. Distribute FileManagerPlus-Mod.apk alone. The verification workflow needs a draft release named windows-9.
