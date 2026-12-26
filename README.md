# وكيلي (Amana)

تطبيق Android (Kotlin + Jetpack Compose + Material 3) لإدارة مصاريف ومشاريع الوكلاء والمغتربين مع مزامنة لحظية عبر Firebase Firestore وتصدير تقارير Excel (`.xlsx`) عربية منسّقة.

## متطلبات البناء
- JDK 21
- Android SDK Platform 37.0 (`platforms;android-37.0`) وBuild-Tools 36.0.0+
- Gradle Wrapper المرفق (`./gradlew`)

## إعداد Firebase (لتفعيل تسجيل الدخول وFirestore)
1. انسخ ملف القالب:
   ```bash
   cp app/google-services.json.example app/google-services.json
   ```
2. حمّل ملف `google-services.json` الحقيقي من **Firebase Console** لتطبيق Android بالحزمة:
   `com.aistudio.wakilledger.kqzmtx`
   وضعه في المسار `app/google-services.json` (لا يتم رفعه إلى Git).
3. لتشغيل GitHub Actions مع Firebase تلقائيًا، أضف سر المستودع التالي في **Settings → Secrets and variables → Actions**:
   - **`GOOGLE_SERVICES_JSON_BASE64`**: محتوى ملف `google-services.json` مُشفّرًا بـ Base64.
   - *(اختياري)* **`DEBUG_KEYSTORE_BASE64`**: مفتاح توقيع `debug.keystore` مُشفّرًا بـ Base64 للحفاظ على نفس بصمة SHA-1.

> **ملاحظة:** إذا لم يكن `app/google-services.json` مرفقًا أثناء البناء، سيُبنى التطبيق بنجاح دون انهيار وسيعرض رسالة تنبيه واضحة في شاشة تسجيل الدخول تطلب إرفاق ملف الإعدادات.

## الأوامر الأساسية
```bash
# تشغيل اختبارات الوحدة وRobolectric
./gradlew :app:testDebugUnitTest --no-daemon

# بناء Debug APK
./gradlew :app:assembleDebug --no-daemon
```
ملف الـ APK الناتج يكون في:
`app/build/outputs/apk/debug/app-debug.apk`
