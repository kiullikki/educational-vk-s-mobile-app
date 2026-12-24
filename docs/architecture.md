# Архитектура

Одномодульное приложение (`app`), пакет `ru.itmo.storemini`. Слои разделены пакетами, границы держатся на договорённости (не на Gradle-модулях).

## Пакеты

| Пакет | Ответственность | Файлы |
|-------|----------------|-------|
| `presentation` | Экраны Compose, ViewModel, навигация, тема. Состояния и события каждого экрана — в своём подпакете (`applist`, `appdetails`). | [presentation/](../app/src/main/java/ru/itmo/storemini/presentation/) |
| `domain` | Доменные модели (`AppSummary`, `AppDetails`), интерфейсы репозиториев, use-case'ы (`GetAppsUseCase`, `ApplyRatingsUseCase`). Чистый Kotlin: без Android-зависимостей, без сетевых и БД-аннотаций. | [domain/](../app/src/main/java/ru/itmo/storemini/domain/) |
| `data` | Реализации репозиториев (`*RepositoryImpl`), Retrofit API (`StoreApi`, `RatingApi`), DTO, Room (`AppDatabase`, DAO, entity), мапперы DTO/entity → домен. | [data/](../app/src/main/java/ru/itmo/storemini/data/) |
| `di` | Модули Hilt: `NetworkModule` (Retrofit, Json), `AppModule` (`@Binds` репозиториев), `DatabaseModule` (Room, DAO, application scope). | [di/](../app/src/main/java/ru/itmo/storemini/di/) |

Направление зависимостей: `presentation → domain ← data`. Слой `domain` не знает ни о сети, ни о БД, ни об Android.

## Как карточка приложения получает данные

Трасcировка сверху вниз:

1. **Навигация.** Тап по элементу списка вызывает `navController.navigate(AppDetailsRoute(it.id))` — маршрут `@Serializable data class AppDetailsRoute(val appId: String)` ([AppNavigation.kt](../app/src/main/java/ru/itmo/storemini/presentation/AppNavigation.kt)).

2. **ViewModel.** `AppDetailsViewModel` получает `appId` из `SavedStateHandle` (Hilt заполняет его из аргументов маршрута) и в `init` запускает `loadApp()` ([AppDetailsViewModel.kt](../app/src/main/java/ru/itmo/storemini/presentation/appdetails/AppDetailsViewModel.kt)).

3. **Репозиторий.** `appDetailsRepository.getAppById(appId)` идёт в `AppDetailsRepositoryImpl`: запрос `api.getAppDetails(id)` (Retrofit → бэкенд), ответ-DTO кэшируется в Room через `appDetailsDao.upsert(...)`, затем DTO превращается в доменную `AppDetails` через `toDomain()` с учётом `favoriteIds` и `isInWishlist` из БД ([AppDetailsRepositoryImpl.kt](../app/src/main/java/ru/itmo/storemini/data/AppDetailsRepositoryImpl.kt)). HTTP 404 маппится в `null` → состояние `NotFound`, а не крах.

4. **Витрина.** Параллельно в `supervisorScope` грузится `getShowcaseApps(appId)` — её ошибка изолирована: карточка остаётся, у витрины — флаг `showcaseError`.

5. **Живые обновления.** `observeAppDetails()` подписан на `combine(appDetailsDao.getAppDetails(id), favoriteIds)` — любая запись в Room или смена избранного заново эмитит модель, и экран обновляется без перезапроса сети.

## Как Compose узнаёт об изменении состояния

- ViewModel держит `MutableStateFlow<AppDetailsState>`, наружу — `asStateFlow()`.
- В навигации `val state by viewModel.state.collectAsStateWithLifecycle()` превращает Flow в Compose-`State`: каждый `emit` запускает рекомпозицию `when (state)` ([AppNavigation.kt](../app/src/main/java/ru/itmo/storemini/presentation/AppNavigation.kt)).
- `AppDetailsState` — sealed interface (`Loading` / `Error` / `NotFound` / `Content`), аннотирован `@Immutable` — Compose доверяет стабильности и не делает лишних рекомпозиций ([AppDetailsState.kt](../app/src/main/java/ru/itmo/storemini/presentation/appdetails/AppDetailsState.kt)).
- Одноразовые события (snackbar об ошибке действия, «в разработке») идут отдельным каналом: `Channel` → `receiveAsFlow` → `LaunchedEffect` внутри экрана собирает их и показывает `SnackbarHost`. События не входят в состояние и не теряются при рекомпозиции.

## Как ViewModel получает зависимости

Пример `AppDetailsViewModel`:

```kotlin
@HiltViewModel
class AppDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val appDetailsRepository: AppDetailsRepository,
    private val favoritesRepository: FavoritesRepository,
) : ViewModel()
```

- В навигации ViewModel создаётся через `hiltViewModel()` — не вручную и не через фабрики.
- `SavedStateHandle` подставляет Hilt автоматически — в нём аргумент `appId` из `AppDetailsRoute`.
- `AppDetailsRepository` — интерфейс из `domain`; реализация `AppDetailsRepositoryImpl` привязана через `@Binds` в `AppModule` ([AppModule.kt](../app/src/main/java/ru/itmo/storemini/di/AppModule.kt)).
- Внутри `AppDetailsRepositoryImpl` тоже `@Inject constructor`: `StoreApi` провайдится `NetworkModule` ([NetworkModule.kt](../app/src/main/java/ru/itmo/storemini/di/NetworkModule.kt)), `AppDetailsDao` — `DatabaseModule` ([DatabaseModule.kt](../app/src/main/java/ru/itmo/storemini/di/DatabaseModule.kt)).
- Точка входа DI — `@HiltAndroidApp` на `StoreMiniApplication` и `@AndroidEntryPoint` на `MainActivity` ([StoreMiniApplication.kt](../app/src/main/java/ru/itmo/storemini/StoreMiniApplication.kt), [MainActivity.kt](../app/src/main/java/ru/itmo/storemini/presentation/MainActivity.kt)).

## Правила, пригодные при разных задачах

- Новый источник данных → интерфейс в `domain`, реализация в `data`, `@Binds` в `AppModule`. Не тащите Retrofit/Room в `domain` и `presentation`.
- Новый экран → подпакет в `presentation` со своими `*Screen`, `*ViewModel`, `*State`, `*Event`; маршрут — `@Serializable` object/data class в `AppNavigation`.
- Состояние, зависящее от БД или избранного, — поток (`Flow`/`StateFlow` + `combine`), а не разовый запрос: так экран сам узнаёт об изменениях.
- Защита от гонок: терминальные состояния (`NotFound`) не перетираются поздними эмиссиями — эмиссии применяются только к соответствующему case состояния (см. `applyFavoriteIds`/`takeIf` в [AppListViewModel.kt](../app/src/main/java/ru/itmo/storemini/presentation/applist/AppListViewModel.kt)).
- Запись в Room, которой могут мешать параллельные чтения, — под `Mutex` (см. `writeMutex` в `AppDetailsRepositoryImpl`).
