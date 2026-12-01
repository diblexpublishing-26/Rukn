# رُكْن — المفكرة العربية الفاخرة (Rukn v2.4.0)

ملف البناء التلقائي لـ GitHub Actions موجود جاهز في المسار:
`.github/workflows/build.yml`

## تعليمات الرفع والبناء التلقائي (Zero-Touch APK Build)
1. فك ضغط الملف `rukn-source-fixed.zip` على جهازك.
2. **مهم جداً عند الرفع عبر موقع GitHub بالمتصفح:** المجلد `.github` يبدأ بنقطة (مجلد مخفي في ويندوز/أندرويد/ماك). تأكد من تفعيل **"إظهار الملفات المخفية / Show hidden files"** قبل سحب الملفات وإفلاتها في المستودع، أو ارفع عبر `git push` لكي يظهر مجلد `.github/workflows/build.yml` في جذر المستودع.
3. فور وصول الملفات إلى GitHub، سيبدأ تبويب **Actions** تلقائياً ببناء `Rukn-Luxury-Notepad.apk` ونشره في **Releases**.
