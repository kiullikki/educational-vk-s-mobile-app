---
name: kotlin-code-style
description: Пишет и правит Kotlin-код в проекте StoreMini по принятым конвенциям. Применять при любых изменениях в app/src — новых экранах, ViewModel, репозиториях, use-case'ах, тестах и рефакторинге.
---

# Стиль Kotlin-кода StoreMini

Полный свод правил — `docs/code-style.md`. Здесь — рабочий порядок действий.

## Шаги

1. **Найти образец.** Прежде чем писать код, открыть ближайший существующий файл той же роли:
   - экран/ViewModel → `presentation/applist/` или `presentation/appdetails/`;
   - репозиторий → `data/*RepositoryImpl.kt` + интерфейс в `domain/`;
   - use-case → `domain/catalog/GetAppsUseCase.kt`;
   - тест → `app/src/test/...` (`*Test`, `Fakes.kt`, `Fixtures.kt`).

2. **Соблюсти именование и устройство слоёв:**
   - DTO — суффикс `Dto` + `@Serializable`, entity Room — `Entity`, доменные модели — без суффикса;
   - реализация репозитория в `data`, интерфейс в `domain`, связь через `@Binds` в `di/AppModule`;
   - наружу из `data` выходят только доменные модели — через `toDomain()`/`toEntity()` мапперы.

3. **ViewModel — по канону проекта:**
   - `@HiltViewModel` + `@Inject constructor`, создание только через `hiltViewModel()`;
   - `private val _state = MutableStateFlow(...)` + `asStateFlow()`, состояние — sealed interface с `@Immutable`;
   - одноразовые события — `Channel(BUFFERED)` + `receiveAsFlow`, не класть их в state;
   - обновления — `_state.update { }` с безопасным `as?` и `?: currentState`, чтобы поздние эмиссии не перетирали свежие case'ы;
   - корутины — только `viewModelScope`; повторные загрузки отменять через `Job`-поле.

4. **Ошибки:** `CancellationException` — всегда `throw e`; прочее — в состояние `Error` или событие `*Event.Error`. Ничего не глотать молча.

5. **Compose:**
   - строки — `stringResource(R.string.…)`, литералов в UI нет;
   - сбор состояния — `collectAsStateWithLifecycle()`;
   - экран stateless: данные и колбэки параметрами, `modifier: Modifier = Modifier` первым опциональным.

6. **Тесты (если задача их требует):**
   - класс `*Test`, функция — backtick-имя, заканчивается словом `test`;
   - `runTest`, `MainDispatcherRule`, моки через `mockito-kotlin`, фикстуры — в `Fixtures.kt`;
   - мапперы не тестировать — копирование полей не поведение; один тест — одно поведение.

7. **Проверка:** `./gradlew :app:testDebugUnitTest :app:assembleDebug` — оба зелёные. Полный порядок с эмулятором — в `docs/git.md`.
