# Стиль кода

Проект — Kotlin, Jetpack Compose, coroutines/Flow. Стиль выведен из существующего кода, придерживайтесь его при любых изменениях.

## Именование

- Классы и интерфейсы — `PascalCase`: `AppDetailsRepositoryImpl`, `FavoritesDao`, `GetAppsUseCase`.
- Функции и свойства — `camelCase`: `observeAppDetails`, `toggleFavorite`.
- Состояние экрана — sealed interface с конкретными case-классами: `AppListState.Loading`, `AppListState.Content`, `AppDetailsState.NotFound` ([AppListState.kt](../app/src/main/java/ru/itmo/storemini/presentation/applist/AppListState.kt)).
- События экрана — sealed interface с `data object`: `AppListEvent.Error`, `AppListEvent.UnderDevelopment` ([AppListEvent.kt](../app/src/main/java/ru/itmo/storemini/presentation/applist/AppListEvent.kt)).
- DTO — суффикс `Dto` (`AppCatalogItemDto`), entity Room — суффикс `Entity` (`AppDetailsEntity`), доменные модели — без суффикса (`AppDetails`, `AppSummary`).

## ViewModel

- Аннотация `@HiltViewModel`, зависимости — через `@Inject constructor` ([AppDetailsViewModel.kt](../app/src/main/java/ru/itmo/storemini/presentation/appdetails/AppDetailsViewModel.kt)).
- Состояние — `private val _state = MutableStateFlow<...>` + публичный `val state = _state.asStateFlow()`. Наружу — только неизменяемый `StateFlow`.
- Одноразовые события (snackbar, навигация) — `Channel` с `BUFFERED` + `receiveAsFlow`, не `StateFlow` и не `LiveData`.
- Обновление состояния — через `_state.update { ... }` с безопасным приведением (`as?` + `?: currentState`), чтобы поздние эмиссии не перетирали более свежее состояние.
- Все запуски корутин — в `viewModelScope`. Долгие загрузки хранятся в `Job`-поле (`loadJob`), отменяются перед повторным запуском.

## Обработка ошибок

- `CancellationException` всегда пробрасывается дальше (`catch (e: CancellationException) { throw e }`), ниже — общий `catch (e: Exception)`, который переводит ошибку в состояние `Error` или событие `AppListEvent.Error`.
- Ошибка не «глохнет» молча: либо новое состояние экрана, либо событие пользователю.

## Сетевой и доменный слои

- Retrofit-интерфейс отдаёт DTO, помеченные `@Serializable` ([StoreApi.kt](../app/src/main/java/ru/itmo/storemini/data/StoreApi.kt), [AppDto.kt](../app/src/main/java/ru/itmo/storemini/data/AppDto.kt)).
- За пределы `data` выходят только доменные модели — преобразование `toDomain()`/`toEntity()` в мапперах рядом с DTO/entity.
- Мапперы не тестируем — копирование полей не содержит поведения.
- Репозитории: интерфейс в `domain`, реализация `Impl` в `data`, связь через `@Binds` в `AppModule`.

## Тесты

- Класс — `*Test` (`FavoritesRepositoryImplTest`), тестовая функция — backtick-имя на английском, заканчивается словом `test`: `` `getFavoriteApps returns empty list when favorites are empty test` ``.
- Корутины — под `runTest`; диспатчеры — через `MainDispatcherRule`.
- Зависимости мокаются через `mockito-kotlin` (`mock()`, `whenever`, `verify`), либо фейки в `data/Fakes.kt`.
- Фикстуры DTO/моделей — в `test/.../Fixtures.kt` (`catalogItemDto("app-1")`).
- Один тест — одно проверяемое поведение.

## Compose

- Строки — только через `stringResource(R.string.…)`, никаких литералов в UI.
- Сбор состояния — `collectAsStateWithLifecycle()`, не `collectAsState()`.
- Stateless-компоненты: экран получает данные и колбэки параметрами, не лезет в ViewModel сам ([AppDetailsScreen.kt](../app/src/main/java/ru/itmo/storemini/presentation/appdetails/AppDetailsScreen.kt)).
- Preview-функции для экранов — с `AppTheme`-обёрткой.
- Модификатор — первым опциональным параметром `modifier: Modifier = Modifier`.
