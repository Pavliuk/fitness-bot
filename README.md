# ScrollStop

Android-додаток, який обмежує **Instagram Reels** і **YouTube Shorts**.

- Повна заборона (ліміт 0) або денний ліміт у хвилинах, що скидається опівночі.
- Окремі перемикачі для Instagram і YouTube.
- Коли Reels/Shorts заборонені, додаток натискає «Назад» і показує підказку.

Працює через службу спеціальних можливостей (Accessibility Service): вона бачить, який екран відкритий
в Instagram чи YouTube. Дані нікуди не надсилаються.

## Як отримати APK

Кожен push збирає APK у GitHub Actions: вкладка **Actions** → останній запуск **Build APK** →
**Artifacts** → `ScrollStop-apk` (zip з `app-debug.apk`).

## Встановлення

1. Встановіть `app-debug.apk` на телефон (дозвольте встановлення з невідомих джерел).
2. Відкрийте ScrollStop → «Відкрити налаштування спеціальних можливостей» → ScrollStop → увімкнути.
3. Android 13+: якщо служба сіра («Обмежене налаштування»): Налаштування → Додатки → ScrollStop → ⋮ →
   «Дозволити обмежені налаштування», і увімкніть службу знову.

## Якщо перестало блокувати

Instagram і YouTube іноді перейменовують внутрішні id екранів. Список id —
у `app/src/main/java/com/scrollstop/app/BlockerService.kt` (`INSTAGRAM_REELS_IDS`, `YOUTUBE_SHORTS_IDS`).
