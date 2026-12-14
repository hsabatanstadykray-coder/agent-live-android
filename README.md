# Agent Live — تطبيق Android لسكربت الوكيل

نسخة أصلية (Native) من سكربت عميل الوكيل المرفق، مبنية بـ **Kotlin + Jetpack Compose + Material 3**.
تطبق نفس تدفق العمل: إنشاء الحساب، بدء المحادثة، بث الأحداث، عرض التفكير والأوامر والمخرجات،
رفع الملفات، الإجابة على الاستفتاءات، ومتابعة الرد حتى ظهور ملفات APK أو السورس.

## التحميل

- **APK:** <https://github.com/hsabatanstadykray-coder/agent-live-android/releases/latest/download/AgentLive-1.0.0.apk>
- **السورس:** <https://github.com/hsabatanstadykray-coder/agent-live-android>
- **كل الإصدارات:** <https://github.com/hsabatanstadykray-coder/agent-live-android/releases>

يتطلب أندرويد 8.0 (API 26) أو أحدث. التطبيق موقّع بمفتاح التطوير داخل GitHub Actions، لذا فعّل
«تثبيت من مصادر غير معروفة» لمرة واحدة عند التثبيت المباشر.

## المزايا

- **حساب تلقائي**: ينشئ كلمة مرور محلية ويحفظ الجلسة، مع إمكانية استعادة الحساب بكلمة المرور.
- **بث حي**: نص الرد، التفكير، أدوات التنفيذ، الأوامر، stdout/stderr، والأخطاء لحظة وصولها.
- **محادثات محفوظة**: سجل محلي لكل محادثة، مع معاينة وآخر وقت، وحذف مستقل.
- **استيراد محادثة**: ألصق `conversation_id` لعرض رسائله وملفاته داخل التطبيق.
- **مرفقات**: اختيار عدة ملفات، رفعها عبر روابط artifacts، ثم إرسالها مع النص.
- **استفتاءات**: نافذة أسئلة مع اختيارات أو إجابات نصية، ثم متابعة التنفيذ حيًا.
- **الملفات**: بطاقات قابلة للتنزيل لكل ملف، وطلب «السورس + APK» من قائمة المحادثة.
- **الوضع الليلي**: ليلي، نهاري، أو حسب النظام، مع تبديل سريع من الشريط العلوي.
- **واجهة عربية RTL** وأيقونة وشاشة Splash مخصصة.

## البنية

```
app/src/main/java/app/agentlive/
├── AgentLiveApp.kt          # التنقل، السبلاش، الثيم، Snackbars
├── AgentViewModel.kt        # الحالة، البث، الرفع، الاستفتاءات، الحفظ
├── data/
│   ├── Models.kt            # نماذج الحساب والمحادثة والأجزاء
│   ├── Preferences.kt       # الجلسة والثيم وإعدادات الخادم
│   └── ChatStore.kt         # حفظ المحادثات JSON داخل SharedPreferences
├── network/AgentApi.kt      # OkHttp + SSE + بوابة mode-gateway + artifacts
└── ui/
    ├── components/          # Markdown، البطاقات، الأيقونة، التنسيقات
    ├── screens/             # البداية، المحادثات، الدردشة، الإعدادات
    └── theme/Theme.kt       # ألوان وخطوط الوضعين
```

## نقاط الـAPI المستخدمة

| الوظيفة | المسار |
|---|---|
| صحة الحساب | `GET /accounts/health` |
| استعادة الحساب | `POST /accounts/api/restore` |
| إنشاء الحساب | `POST /accounts/api/signup` |
| محادثة جديدة | `POST /mode/api/conversations/new` |
| إرسال/بث | `POST /mode/api/call` مع `path=/v1/responses` |
| متابعة رد | `POST /mode/api/call` مع `GET /v1/conversations/{cid}/responses/{rid}` |
| رفع ملف | `/v1/artifacts/upload-url` ثم PUT ثم `/v1/artifacts/commit` |
| الرسائل والملفات | `/mode/api/messages` و`/mode/api/files/list` |
| الاستفتاء | `/mode/api/clarify` |
| تنزيل ملف | `GET /d/{conversationId}/{artifactId}` |

العنوان الافتراضي: `http://107.172.78.104`. يمكن تغييره من شاشة البداية أو الإعدادات.

## البناء

المشروع يستخدم Gradle 8.9 وAndroid SDK 35:

```bash
gradle :app:assembleRelease
```

أو ادفع إلى فرع `main` ليبني GitHub Actions ملف APK وينشره تلقائيًا في Releases.

## ملاحظات

- بوابة المحادثة على الخادم المرفق قد تكون متوقفة أو بطيئة؛ التطبيق يعرض الخطأ بوضوح
  ويسمح بتعديل العنوان من الإعدادات.
- الحساب وكلمة المرور يُحفظان داخل مساحة التطبيق الخاصة، وليس في تخزين مشترك.
- سجل المحادثات محلي فقط ولا يُرفع تلقائيًا.

## الترخيص

هذا المشروع تحويل عميل للسكربت المرفق من المستخدم. احتفظ بحقوق المؤلف الأصلي عند إعادة النشر.
