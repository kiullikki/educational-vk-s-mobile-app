# Git: коммиты и проверка изменений

## Ветки и коммиты

- Ветка на задачу — `feat/VK-NN` или `fix/VK-NN` по номеру тикета (см. историю: `feat/VK-11`, `fix/VK-10`, `feat/VK-12`).
- Коммит — однострочный, на русском, в формате `тип/VK-NN: описание`:
  - `feat/VK-11: добавлено локальное хранение избранного с помощью Room`
  - `fix/VK-10: поправлены unit-тесты репозиториев с Mockito`
- Описание — что добавлено/исправлено с точки зрения продукта, а не перечень файлов.
- Один коммит — одно осмысленное изменение; в `main` попадает через PR и merge.
- В репозиторий не коммитим: `local.properties`, `build/`, `.idea` — они уже в `.gitignore`, проверяйте `git status` перед коммитом.

## Порядок проверки изменений

Перед коммитом прогоняем по порядку, сверху вниз; каждый шаг должен быть зелёным.

### 0. JAVA_HOME

Gradle собирается JDK из Android Studio:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

### 1. Юнит-тесты

```bash
./gradlew :app:testDebugUnitTest
```

Все `*Test` в `app/src/test` должны быть зелёными. Отчёт — `app/build/reports/tests/testDebugUnitTest/index.html`.

### 2. Сборка

```bash
./gradlew :app:assembleDebug
```

Проверяет компиляцию, KSP (Hilt, Room) и ресурсы. APK — `app/build/outputs/apk/debug/app-debug.apk`.

### 3. Проверка экрана на эмуляторе

Запуск эмулятора (список имён: `emulator -list-avds`):

```bash
~/Library/Android/sdk/emulator/emulator -avd Pixel_10 &
```

Установка и запуск приложения:

```bash
./gradlew :app:installDebug
adb shell am start -n ru.itmo.storemini/.presentation.MainActivity
```

Проверяем затронутые сценарии глазами: состояния экрана (загрузка/контент/ошибка/пусто), переходы, snackbar'ы, реакцию на поворот/уход-возврат. Если меняли избранное или установку — проверяем, что состояние едино на всех экранах и переживает перезапуск.

### 4. Дифф на здравый смысл

```bash
git status
git diff
```

В диффе — только то, что относится к задаче: без отладочных `println`, закомментированного кода, лишних файлов и случайных правок.

## Шпаргалка: полный прогон

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:installDebug
adb shell am start -n ru.itmo.storemini/.presentation.MainActivity
```
