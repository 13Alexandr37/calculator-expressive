# Pixel Calculator (Expressive)

Нативный Android-калькулятор в стиле **Pixel / Material 3 Expressive** с эффектом **Liquid Glass** (жидкое стекло), научными функциями, кастомными шрифтами и гибкой персонализацией.

> Open Source (MIT), Kotlin, Android 8.0+.

## Демо

https://github.com/13Alexandr37/calculator-expressive/raw/main/screenshots/demo.mp4

| Главное меню | Настройки |
|---|---|
| ![Main](screenshots/main.png) | ![Settings](screenshots/settings.png) |

## Возможности

### Калькулятор
- Базовые операции: `+`, `−`, `×`, `÷`, скобки `()`, десятичная точка.
- Утилиты: `%`, `+/−` (смена знака), `AC` (очистка), `⌫` (backspace).
- Живой предпросмотр результата при вводе выражения.
- Корректная обработка ошибок (деление на ноль, некорректное выражение) — показывается «Ошибка».
- Выражение и результат сохраняются при повороте/пересоздании Activity.

### Научные функции (панель `ƒx`)
- Тригонометрия (радианы): `sin`, `cos`, `tan`.
- Логарифмы: `ln` (натуральный), `log` (десятичный).
- Степени/корни: `√`, `x²`, `xʸ`.
- Константы и прочее: `π`, `e`, `n!` (факториал), `1/x`.
- Панель сворачивается/разворачивается кнопкой `ƒx`.

### Liquid Glass (жидкое стекло)
- Реальный эффект жидкого стекла на кнопках (библиотека [QWEA0/Liquid-Glass-Android](https://github.com/QWEA0/Liquid-Glass-Android)).
- 3 пресета: **Вода** (прозрачное), **Мороз** (матовое), **Линза** (сильное преломление/дисперсия).
- Эффект можно полностью выключить (плоский Material 3 режим).
- Стекло применяется к кнопкам/верхним пилюлям; дисплей результата остаётся чистым.

### Персонализация
- **Тема:** Системная / Светлая / Тёмная.
- **Акценты:** blue, orange, green, purple, pink, red, yellow, mono.
- **Dynamic Color (Material You):** на Android 12+.
- **Обои:** Сплошной (под тему/акцент), Пятна, Градиент, Фото из галереи.
- **Шрифты:** Системный, Doto, Orbitron, Pixelify, Space Grotesk, Space Mono, Rubik.
- **Хаптика:** вибро-отклик на каждое нажатие (вкл/выкл).

## Технологии
- **Язык:** Kotlin
- **UI:** XML + Material Components (Material 3 / Expressive)
- **Min SDK:** 26 (Android 8.0) | **Target/Compile SDK:** 35
- **Стекло:** [Liquid-Glass-Android v2.0.11](https://github.com/QWEA0/Liquid-Glass-Android)
- **Сборка:** Gradle (Kotlin DSL), AGP 8.7.3

## Структура проекта

```text
app/src/main/
  java/com/sanya/pixelcalc/
    MainActivity.kt        — UI, клавиатура, ввод, стекло/тема
    CalculatorEngine.kt    — вычисление выражений (базовые + научные)
    SettingsSheet.kt       — нижняя панель настроек
    ThemeManager.kt        — темы, акценты, шрифты, обои, prefs
    GlassStyle.kt          — пресеты Liquid Glass (Вода/Мороз/Линза)
    BackdropPainter.kt     — фон (solid/spots/gradient/photo)
  res/
    layout/                — activity_main.xml, bottom_sheet_settings.xml
    drawable/              — иконки/фоны
    font/                  — кастомные шрифты
    values/                — цвета, темы, строки
```

## Сборка

Требования: JDK 17, Android SDK (platform 35, build-tools 34.0.0).

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

Тесты: `./gradlew testDebugUnitTest`

## Лицензия

MIT — см. [LICENSE](LICENSE).

Сторонние компоненты:
- [Liquid-Glass-Android](https://github.com/QWEA0/Liquid-Glass-Android)
- Шрифты (Doto, Orbitron, Pixelify Sans, Space Grotesk, Space Mono, Rubik) — SIL OFL (Google Fonts).
