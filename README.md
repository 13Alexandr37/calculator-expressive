<p align="center">
  <img src="screenshots/hero.png" width="100%" alt="Pixel Calculator для Android. Стеклянные клавиши на фоне моста и светлая тема с сиреневым акцентом">
</p>

<p align="center">
  <b><a href="https://github.com/13Alexandr37/calculator-expressive/releases/download/v2.0.0/PixelCalculator-2.0-release.apk">Скачать APK 2.0</a></b>
  &nbsp; · &nbsp; <a href="#сборка">Собрать 2.0</a>
  &nbsp; · &nbsp; <a href="https://github.com/13Alexandr37/calculator-expressive/issues">Предложить идею</a>
  &nbsp; · &nbsp; <a href="#авторы">Авторы</a>
</p>

**Pixel Calculator** помогает разделить счёт с друзьями, узнать цену со скидкой и решить задачу по тригонометрии. Работает на Android 8.0 и новее, без рекламы, аккаунта и подключения к интернету.

> **Переход с 1.1 или тестовой 2.0.** У релиза новый ключ подписи. Сначала сохраните важные расчёты и запишите настройки. Затем удалите прежнее приложение и установите APK 2.0. При удалении локальные данные приложения будут потеряны.

## Оформление

<p align="center">
  <a href="screenshots/glass.webp"><img src="screenshots/glass.webp" width="31%" alt="Жидкое стекло на фоне моста. Круглые клавиши преломляют изображение"></a>&nbsp;
  <a href="screenshots/material.webp"><img src="screenshots/material.webp" width="31%" alt="Светлая тема без стекла с сиреневым акцентом"></a>&nbsp;
  <a href="screenshots/dark.webp"><img src="screenshots/dark.webp" width="31%" alt="Тёмные волны и точечный шрифт Doto"></a>
</p>

Цвета можно взять из системной палитры **Material You** на Android 12+ или выбрать один из восьми акцентов. Для цифр доступны семь шрифтов, для фона подойдёт и собственная фотография.

В настройках **жидкого стекла** выберите «Воду», «Мороз» или «Линзу». Отдельно регулируются преломление, размытие и цветной край. Эффект можно отключить. На Android 13+ с аппаратным ускорением фон преломляется под клавишами, на старых устройствах используется упрощённый эффект.

## Что умеет версия 2.0

| Задача | Что нажать | Результат |
| --- | --- | --- |
| Разделить ужин на троих | ⇄ → Чаевые, счёт 2 400 ₽ и чаевые 10% | **880 ₽ с каждого** |
| Проверить цену на распродаже | Ввести `1 680 − 15%` | **1 428 ₽** |
| Перевести скорость | ⇄ → Единицы → Скорость, ввести 72 км/ч | **20 м/с** |
| Найти синус 30° | ƒx → DEG → `sin(30)` | **0,5** |

<p align="center">
  <a href="screenshots/tips.webp"><img src="screenshots/tips.webp" width="31%" alt="Чаевые и сумма на человека при разделе счёта на троих"></a>&nbsp;
  <a href="screenshots/units.webp"><img src="screenshots/units.webp" width="31%" alt="Перевод скорости из километров в час в метры в секунду"></a>&nbsp;
  <a href="screenshots/science.webp"><img src="screenshots/science.webp" width="31%" alt="Научная клавиатура в режиме градусов и синус 30 градусов"></a>
</p>

- **Конвертер** переводит единицы в 11 категориях, от длины и температуры до энергии и объёма данных. Результат можно сразу подставить в выражение.
- **Научная панель** переключается между градусами и радианами. Кнопка `2nd` открывает обратные и гиперболические функции, кубический корень и предыдущий ответ `Ans`.
- **История** хранит до 100 недавних расчётов и избранное. Нажмите на формулу, чтобы изменить её, или на ответ, чтобы подставить число. При очистке истории записи со звездой остаются.
- **Быстрые действия** позволяют отменить и повторить ввод, записать число в память или скопировать ответ касанием. Удерживайте результат, чтобы увидеть все цифры.

<details>
<summary><b>Посмотреть историю, настройку стекла и выбор темы</b></summary>

<p align="center">
  <a href="screenshots/history.webp"><img src="screenshots/history.webp" width="31%" alt="История и избранная операция со скидкой"></a>&nbsp;
  <a href="screenshots/lens.webp"><img src="screenshots/lens.webp" width="31%" alt="Три варианта стекла и ползунки преломления и размытия"></a>&nbsp;
  <a href="screenshots/preferences.webp"><img src="screenshots/preferences.webp" width="31%" alt="Выбор акцента, обоев и шрифта в настройках"></a>
</p>

</details>

### Приватность

Приложение не запрашивает доступ к интернету. История, память и настройки хранятся на устройстве. Запись новых расчётов можно отключить. Последний ответ при этом остаётся доступен через `Ans`.

## Сборка

Для сборки нужны JDK 17, Android SDK Platform 36 и Build Tools 34.0.0. В проект включён Gradle Wrapper 8.7. Укажите расположение SDK в `ANDROID_HOME` или `local.properties`.

```sh
git clone https://github.com/13Alexandr37/calculator-expressive.git
cd calculator-expressive
./gradlew testDebugUnitTest assembleDebug
```

В Windows используйте `gradlew.bat`. Готовый файл появится в `app/build/outputs/apk/debug/app-debug.apk`. У тестовой сборки своя подпись. Для проверки рядом с установленной версией 2.0 используйте эмулятор или отдельное устройство.

<details>
<summary><b>Где искать код и тесты</b></summary>

- [CalculatorEngine.kt](app/src/main/java/com/sanya/pixelcalc/CalculatorEngine.kt) и [Expression.kt](app/src/main/java/com/sanya/pixelcalc/Expression.kt) обрабатывают ввод и вычисляют выражения.
- [Conversions.kt](app/src/main/java/com/sanya/pixelcalc/Conversions.kt) отвечает за единицы, скидки и чаевые.
- [GlassKey.kt](app/src/main/java/com/sanya/pixelcalc/GlassKey.kt) рисует клавиши, [BackdropPainter.kt](app/src/main/java/com/sanya/pixelcalc/BackdropPainter.kt) готовит фон.
- [Тесты](app/src/test/java/com/sanya/pixelcalc) запускаются командой `./gradlew testDebugUnitTest testReleaseUnitTest`. Для проверки интерфейса и ресурсов выполните `./gradlew lintDebug`.

</details>

## Авторы

- **[Sanya · @13Alexandr37](https://github.com/13Alexandr37)** — автор проекта. Идея, дизайн и развитие Pixel Calculator.
- **OpenAI Codex** — ИИ-помощник. Участвовал в разработке версии 2.0, настройке стекла, тестировании и оформлении репозитория.

[Лицензия MIT](LICENSE) · [Лицензии шрифтов](app/src/main/assets/FONT-LICENSES.txt) · [Демо версии 1.1](screenshots/demo.gif)

Фон «Мост» создан для проекта с помощью OpenAI ImageGen.
