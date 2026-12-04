# ScrollStop

Android-додаток, який обмежує **Instagram Reels**, **YouTube Shorts** і **TikTok**.

- Повна заборона (ліміт 0) або денний ліміт у хвилинах, що скидається опівночі.
- Пауза на вдих: 5 секунд дихання перед Reels/Shorts/TikTok (звук відео на цей час ставиться на паузу); «Закрити» або «Продовжити».
- Підказка про батарею на телефонах, що вимикають фонові служби (Xiaomi, Huawei, Honor, Oppo, Vivo, OnePlus, Samsung тощо).
- Підтримка офіційного YouTube і ReVanced.
- Окремі перемикачі для Instagram, YouTube і TikTok. TikTok обмежується цілком (це суцільні короткі відео); при блокуванні додаток виходить на головний екран.
- Коли Reels/Shorts заборонені, додаток натискає «Назад» і показує підказку.

Працює через службу спеціальних можливостей (Accessibility Service): вона бачить, який екран відкритий
в Instagram чи YouTube. Дані нікуди не надсилаються.

## Навантаження на телефон

- Служба отримує події лише від Instagram, YouTube і TikTok; в інших додатках вона не працює взагалі.
- Екран перевіряється не частіше ніж раз на 0,5 с, налаштування тримаються в пам'яті.
- Час використання пишеться на диск не частіше ніж раз на 30 с.
- Без сторонніх бібліотек, APK стиснутий R8.

## Google Play

Усе для публікації — у [`PLAY_SUBMISSION.md`](PLAY_SUBMISSION.md), політика — у [`PRIVACY_POLICY.md`](PRIVACY_POLICY.md),
графіка — у `play-store/`.

## Як отримати APK

Кожен push збирає APK у GitHub Actions: вкладка **Actions** → останній запуск **Build APK** →
**Artifacts** → `ScrollStop-apk` (zip з `app-release.apk`).
Для Google Play — артефакт `ScrollStop-play-bundle` (`app-release.aab`, з'являється після налаштування ключа, див. `PLAY_SUBMISSION.md`).

## Встановлення

1. Встановіть `app-release.apk` на телефон (дозвольте встановлення з невідомих джерел).
2. Відкрийте ScrollStop → «Відкрити налаштування спеціальних можливостей» → ScrollStop → увімкнути.
3. Android 13+: якщо служба сіра («Обмежене налаштування»): Налаштування → Додатки → ScrollStop → ⋮ →
   «Дозволити обмежені налаштування», і увімкніть службу знову.

## Якщо перестало блокувати

Instagram і YouTube іноді перейменовують внутрішні id екранів. Список id —
у `app/src/main/java/com/scrollstop/app/BlockerService.kt` (`INSTAGRAM_REELS_IDS`, `YOUTUBE_SHORTS_IDS`).
