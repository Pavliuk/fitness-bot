# Публікація ScrollStop у Google Play

Усе, що потрібно для подачі. Тексти для Play Console — англійською (їх читають рецензенти), українські — для локалізованого опису.

> Гарантувати 100% схвалення не може ніхто: рішення приймає рецензент Google. Але додаток зроблено за чинними правилами для Accessibility API, і нижче — все, що зменшує ризик відмови.

## 1. Що вже зроблено в коді (відповідність правилам)

| Вимога Google Play | Як виконано |
|---|---|
| Не-accessibility застосунок не має ставити `isAccessibilityTool=true` | `isAccessibilityTool="false"` у `accessibility_config.xml` |
| Розкриття в самому додатку (не лише в описі служби чи в магазині) | Діалог перед переходом у налаштування: що читається, як використовується, що зберігається |
| Активна згода користувача | Кнопка «Agree and continue»; закриття поза діалогом неможливе (`setCancelable(false)`) |
| Відмова поважається, розкриття показується знову | «No, thanks» → пояснення; кнопка знову показує діалог |
| Мінімальний доступ | Служба отримує події лише від Instagram, YouTube і TikTok, читає тільки id елементів / який додаток відкрито |
| Не змінювати налаштування без дозволу, не заважати видаленню/вимкненню | Додаток лише показує паузу, натискає «Назад» або «Додому»; вимкнути службу чи видалити додаток можна завжди |
| Немає збору даних | Немає дозволу INTERNET, жодних SDK/аналітики, `allowBackup=false` |
| Target API | `targetSdk = 36` (Android 16) — вимога для нових додатків з 31.08.2026 |
| Політика конфіденційності | `PRIVACY_POLICY.md` + екран у додатку |
| Англійська й українська мова інтерфейсу | `values/` (EN) і `values-uk/` (UK) |

## 2. Що треба зробити тобі

### 2.1 Акаунт розробника
- https://play.google.com/console → реєстрація, разовий внесок $25, підтвердження особи.
- Особисті акаунти, створені після листопада 2023: спершу **закрите тестування — щонайменше 12 тестувальників протягом 14 днів поспіль**, тоді відкривається доступ до релізу. Перевір актуальні цифри в консолі.

### 2.2 Ключ підпису (upload key)
Play не приймає збірки, підписані debug-ключем. Ключ у репозиторій не кладемо — CI бере його з секретів GitHub.

```bash
keytool -genkeypair -keystore upload-keystore.jks -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=ScrollStop Upload"
base64 -w0 upload-keystore.jks   # це значення для UPLOAD_KEYSTORE_BASE64
```
GitHub → репозиторій → Settings → Secrets and variables → Actions → New repository secret:
`UPLOAD_KEYSTORE_BASE64`, `UPLOAD_STORE_PASSWORD`, `UPLOAD_KEY_PASSWORD`, `UPLOAD_KEY_ALIAS` (= `upload`).
Після цього кожен push збирає `ScrollStop-play-bundle` (`app-release.aab`) — його й завантажуєш у Play Console. Увімкни **Play App Signing** (за замовчуванням). Збережи `upload-keystore.jks` і пароль у надійному місці.

### 2.3 Політика конфіденційності — публічне посилання
Play вимагає активну публічну веб-сторінку (не PDF). Репозиторій приватний, тому розмісти текст із `PRIVACY_POLICY.md` на будь-якій публічній сторінці (Google Sites, GitHub Pages окремого публічного репо, Notion «Publish to web» тощо) і впиши e-mail підтримки.

### 2.4 Назва пакета
`com.scrollstop.app` має бути унікальною в Play. Якщо консоль скаже, що вона зайнята — зміни `applicationId` у `app/build.gradle.kts` (наприклад, `ua.<твоє_ім'я>.scrollstop`). Після першої публікації змінити вже не можна.

## 3. Сторінка в магазині

**App name (≤30):** `ScrollStop: Limit Short Videos`
Не використовуй «Instagram»/«YouTube»/«TikTok» у назві та графіці — це чужі торгові марки.

**Short description (≤80):**
`Limit Reels, Shorts and TikTok: block or set a daily limit. No data collected.`

**Full description (EN):**
```
ScrollStop helps you take back your time from endless short videos.

• Block Instagram Reels, YouTube Shorts and TikTok completely, or
• Set a daily limit in minutes – when it's used up, ScrollStop gently takes you back.
• Take a breath: a calm 5-second breathing pause before Reels, Shorts or TikTok – often that's all it takes to change your mind.
• Choose separately for each app.
• Your limit resets every midnight.

Private by design
ScrollStop has no internet permission, no ads, no analytics and no account. Nothing you do leaves your device.

How it works
ScrollStop uses Android's Accessibility Service API to recognise when the Reels or Shorts player, or TikTok, is on screen and take you out of it. It only works inside Instagram, YouTube and TikTok and only checks which screen is open – it never reads your messages, posts or anything you type. You are asked for permission inside the app, and you can turn it off at any time.

ScrollStop is an independent app and is not affiliated with, endorsed or sponsored by Instagram, Meta, YouTube, Google, TikTok or ByteDance.
```

**Повний опис (UK):**
```
ScrollStop допомагає повернути собі час, який з'їдають короткі відео.

• Повністю блокуйте Instagram Reels, YouTube Shorts і TikTok, або
• Встановіть денний ліміт у хвилинах — коли він вичерпаний, ScrollStop поверне вас назад.
• Пауза на вдих: спокійні 5 секунд дихання перед Reels, Shorts чи TikTok — часто цього досить, щоб передумати.
• Окремо для кожного додатка.
• Ліміт скидається щоночі.

Приватність понад усе
Без доступу до інтернету, без реклами, без аналітики й без акаунта. Ніщо не залишає ваш пристрій.

Як це працює
ScrollStop використовує Accessibility Service API Android, щоб розпізнати плеєр Reels, Shorts або TikTok і вивести вас звідти. Працює лише в Instagram, YouTube і TikTok і перевіряє тільки, який екран відкрито — не читає повідомлення, дописи чи введений текст. Дозвіл запитується в додатку, вимкнути можна будь-коли.

ScrollStop — незалежний додаток, не пов'язаний з Instagram, Meta, YouTube, Google, TikTok чи ByteDance.
```

**Графіка:** `play-store/icon-512.png`, `play-store/feature-graphic-1024x500.png`.
**Скриншоти:** мінімум 2 з телефона (головний екран, діалог згоди, підказка «Reels заблоковано»).
**Категорія:** Productivity. **Контакт:** e-mail підтримки (обов'язково).

## 4. Розділи «App content» у Play Console

- **Privacy policy:** публічне посилання з п. 2.3.
- **Ads:** No.
- **App access:** All functionality available without special access. В інструкції для рецензента:
  `No login needed. Install Instagram, YouTube and/or TikTok, open ScrollStop (tap "Try it" in the Pause section to preview the breathing pause without other apps), tap "Turn on the limiter", accept the disclosure, enable ScrollStop in Accessibility settings, then open Reels, Shorts or TikTok – the app leaves it and shows "Reels blocked" / "Shorts blocked" / "TikTok blocked".`
- **Content rating:** анкета — без насильства, без чату, без покупок → найнижчий рейтинг.
- **Target audience:** 13+ (без дітей до 13, щоб не потрапити під програму Families).
- **Data safety:** «Does your app collect or share any of the required user data types?» → **No**. Encryption in transit — N/A (дані не передаються). Users can request deletion — дані видаляються разом із додатком.
- **Government / Financial / Health apps:** No.

### Accessibility API declaration (Permissions declaration form)
- Is your app an accessibility tool? → **No**.
- Опис використання (вставити):
```
ScrollStop is a digital wellbeing app that limits short-form video (Instagram Reels, YouTube Shorts and TikTok). The AccessibilityService is the app's core feature: it receives events only from the Instagram, YouTube and TikTok packages (packageNames filter), checks the view IDs of the current screen to detect whether the Reels or Shorts player is visible (for TikTok, whether the app is in the foreground), optionally shows a full-screen "take a breath" pause (TYPE_ACCESSIBILITY_OVERLAY, with transient audio focus so the video's sound pauses) that the user can close or continue past, and performs GLOBAL_ACTION_BACK (GLOBAL_ACTION_HOME for TikTok) when the user has chosen to block it or their own daily limit is used up. It does not read text content, does not collect, store or transmit any data (the app has no INTERNET permission), does not change device settings and does not prevent the user from disabling the service or uninstalling any app. A prominent in-app disclosure is shown and affirmative consent is collected before the user is sent to Accessibility settings.
```
- **Відео** (YouTube, можна «Не для всіх»/unlisted), 30–90 с, без монтажу:
  1. Відкрити ScrollStop → натиснути «Turn on the limiter» → показати весь текст розкриття.
  2. Натиснути **No, thanks** → показати повідомлення про відмову → знову натиснути кнопку, діалог з'являється ще раз.
  3. Натиснути **Agree and continue** → налаштування спеціальних можливостей → увімкнути ScrollStop.
  4. Відкрити Instagram → вкладка Reels → додаток повертає назад, тост «Reels blocked». Те саме з YouTube Shorts і TikTok.
  5. Увімкнути «Пауза перед переглядом», знову відкрити Reels → екран дихання → «Continue» через 5 с; ще раз → «Close».
  6. Повернутися в ScrollStop, показати денний ліміт.
  Записувати з англійською мовою системи — рецензенту так легше.

## 5. Типові причини відмови (і чому їх тут немає)
- Немає розкриття або воно лише в описі служби → є окремий діалог у додатку.
- Згода «за замовчуванням» або без кнопки → явна кнопка згоди.
- Відео не показує сценарій відмови → п. 4, крок 2.
- Data safety не збігається з поведінкою → даних немає, дозволу INTERNET немає.
- Невідповідна назва/графіка з чужими марками → нейтральна назва й графіка.
