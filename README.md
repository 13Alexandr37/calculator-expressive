# Pixel Calculator (Expressive)

Нативный Android-калькулятор в стиле **Pixel / Material 3 Expressive** с эффектом **Liquid Glass** (жидкое стекло), научными функциями, кастомными шрифтами и гибкой персонализацией.

> Открытый исходный код (Open Source), Kotlin, Android 8.0+.

## Скриншоты

| Светлая тема (по умолчанию) | Научные функции (оранжевый) | Стекло «Мороз» |
|---|---|---|
| ![Default](screenshots/01_light_blue_default.png) | ![Science](screenshots/02_water_orange_science.png) | ![Frost](screenshots/03_frost_orange.png) |

| Стекло «Линза» | Тёмная тема | Фото-обои + шрифт Doto |
|---|---|---|
| ![Lens](screenshots/04_lens_orange.png) | ![Dark](screenshots/05_dark_lens_orange.png) | ![Photo Doto](screenshots/06_dark_photo_doto.png) |

| Плоский режим (без стекла) | Градиент + фиолетовый | Настройки |
|---|---|---|
| ![Flat](screenshots/07_flat_no_glass.png) | ![Gradient](screenshots/08_dark_gradient_purple.png) | ![Settings](screenshots/09_settings_top.png) |

<details>
<summary>Ещё скриншоты</summary>

| Настройки (прокрутка) | Шрифт Doto | Шрифт Orbitron |
|---|---|---|
| ![Settings bottom](screenshots/10_settings_bottom.png) | ![Doto](screenshots/11_doto_font.png) | ![Orbitron](screenshots/12_orbitron_font.png) |

</details>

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
- Панель научных функций сворачивается/разворачивается кнопкой `ƒx` в верхней панели.

### Liquid Glass (жидкое стекло)
- Реальный эффект жидкого стекла на кнопках (библиотека [`QWEA0/Liquid-Glass-Android`](https://github.com/QWEA0/Liquid-Glass-Android)).
- 3 пресета стиля:
  - **Вода** — прозрачное, лёгкое размытие, видны обои.
  - **Мороз** — матовое, более заметное размытие.
  - **Линза** — сильное преломление/дисперсия, «линзовый» эффект.
- Эффект можно полностью выключить (плоские кнопки в стиле Material 3).
- Стекло применяется к кнопкам и верхним пилюлям (`ƒx`, настройки); дисплей результата остаётся чистым и читаемым.

### Персонализация
- **Тема:** Системная / Светлая / Тёмная.
- **Акцентные цвета:** blue, orange, green, purple, pink, red, yellow, mono (8 вариантов).
- **Dynamic Color (Material You):** на Android 12+ можно включить системную динамическую палитру.
- **Обои:**
  - Сплошной (цвет подстраивается под тему и акцент).
  - Пятна (векторный фон).
  - Градиент.
  - Фото из галереи (выбор через системный picker).
- **Шрифты:** Системный, Doto (dot-matrix/Nothing-стиль), Orbitron, Pixelify, Space Grotesk, Space Mono, Rubik.
- **Хаптика:** вибро-отклик на каждое нажатие (вкл/выкл, по умолчанию включена).

## Технологии
- **Язык:** Kotlin
- **UI:** XML layouts + Material Components (Material 3 / Material 3 Expressive)
- **Min SDK:** 26 (Android 8.0)
- **Target/Compile SDK:** 35
- **Эффект стекла:** [Liquid-Glass-Android v2.0.11](https://github.com/QWEA0/Liquid-Glass-Android) (AGSL/RenderEffect)
- **Сборка:** Gradle (Kotlin DSL), AGP 8.7.3

## Структура проекта

```text
app/src/main/
  java/com/sanya/pixelcalc/
    MainActivity.kt        — UI, сборка клавиатуры, обработка ввода, применение стекла/темы
    CalculatorEngine.kt    — парсер/вычислитель выражений (базовые + научные)
    SettingsSheet.kt       — нижняя панель настроек
    ThemeManager.kt        — темы, акценты, шрифты, обои, prefs
    GlassStyle.kt          — пресеты Liquid Glass (Вода/Мороз/Линза)
    BackdropPainter.kt     — отрисовка фона (solid/spots/gradient/photo)
  res/
    layout/                — activity_main.xml, bottom_sheet_settings.xml
    drawable/              — иконки/фоны
    font/                  — кастомные шрифты
    values/                — цвета, темы, строки
```

## Сборка

### Требования
- JDK 17
- Android SDK (platform 35, build-tools 34.0.0)

### Debug APK
```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug
```
APK: `app/build/outputs/apk/debug/app-debug.apk`

### Release (подписанный)
```bash
./gradlew assembleRelease
# затем zipalign + apksigner (см. Android docs)
```

### Тесты
```bash
./gradlew testDebugUnitTest
```

## Примечания
- Эффект Liquid Glass лучше всего виден на «живом» фоне (обои Пятна/Градиент/Фото) и в пресетах «Вода»/«Линза».
- На устройствах без поддержки аппаратного RenderEffect/AGSL библиотека может откатываться на более простой рендеринг.
- Шрифты Doto/Orbitron/Space Grotesk/Space Mono не содержат кириллицу/некоторые символы — для них используется системный fallback по глифам.

## Лицензия

Исходный код проекта распространяется под лицензией **MIT** — см. файл [LICENSE](LICENSE).

Сторонние компоненты:
- [Liquid-Glass-Android](https://github.com/QWEA0/Liquid-Glass-Android) — лицензия upstream-проекта.
- Шрифты (Doto, Orbitron, Pixelify Sans, Space Grotesk, Space Mono, Rubik) — SIL Open Font License (Google Fonts).
