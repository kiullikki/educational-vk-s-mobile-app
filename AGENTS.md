# AGENTS

Android-приложение StoreMini — учебный магазин приложений. Kotlin, Jetpack Compose, Hilt, Retrofit + kotlinx.serialization, Room, coroutines/Flow. Одномодульный проект, пакет `ru.itmo.storemini`.

## Архитектура

Слои разделены пакетами: `presentation` (экраны, ViewModel, навигация) → `domain` (модели, интерфейсы репозиториев, use-case'ы) ← `data` (реализации, Retrofit, Room, мапперы), плюс `di` (модули Hilt). Подробно, со ссылками на код и трассировкой данных: [docs/architecture.md](docs/architecture.md).

## Стиль кода

Полный свод — [docs/code-style.md](docs/code-style.md). Ключевое, что пригодится в любой задаче:

- ViewModel: `@HiltViewModel` + `@Inject constructor`, создание через `hiltViewModel()`; `_state`/`asStateFlow()`, состояние — sealed interface с `@Immutable`; одноразовые события — `Channel` + `receiveAsFlow`.
- Ошибки: `CancellationException` всегда `throw e`; остальное — в состояние `Error` или событие.
- Слои не смешивать: DTO и entity не выходят из `data`; реализация в `data`, интерфейс в `domain`, связь `@Binds` в `di/AppModule`.
- Compose: строки через `stringResource`, состояние — `collectAsStateWithLifecycle()`, экраны stateless.
- Тесты: класс `*Test`, backtick-имя на `test`, `runTest`, `MainDispatcherRule`, моки `mockito-kotlin`, фикстуры в `Fixtures.kt`. Мапперы не тестируем.

## Коммиты и ветки

- Ветка — `feat/VK-NN` / `fix/VK-NN` по тикету; коммит — `тип/VK-NN: описание` на русском, одна строка, одно осмысленное изменение; в `main` — через PR. Детали: [docs/git.md](docs/git.md).

## Проверка изменений — порядок

Перед коммитом, каждый шаг зелёный:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew :app:testDebugUnitTest   # 1. юнит-тесты
./gradlew :app:assembleDebug     # 2. сборка (компиляция, KSP, ресурсы)
```

Затем глазами на эмуляторе:

```bash
~/Library/Android/sdk/emulator/emulator -avd Pixel_10 &   # имена: emulator -list-avds
./gradlew :app:installDebug
adb shell am start -n ru.itmo.storemini/.presentation.MainActivity
```

Проверить затронутые сценарии и `git diff` на лишнее (println, закомментированный код, чужие правки). Полный чек-лист — [docs/git.md](docs/git.md).

## Скиллы проекта

- `/task-specification` — постановка задачи: рамки, требования, критерии приёмки (`.agents/skills/task-specification/`).
- `/kotlin-code-style` — как писать код по конвенциям проекта (`.agents/skills/kotlin-code-style/`).
