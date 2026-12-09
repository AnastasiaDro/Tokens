# Общий KMP-код

- Читать корневой `AGENTS.md`. Модуль содержит общий Compose entry point и переносимую логику; платформенные API держать в соответствующих source sets.
- `resizeTokenProgress` сохраняет позиции оставшихся отметок. При уменьшении незавершённого поля переносит отметки удаляемых жетонов в свободные позиции слева направо и снимает лишние справа налево; завершённое поле остаётся завершённым.
- Модели и контракты репозиториев жетонов живут в `commonMain`; генерация ID жетона остаётся платформенной и должна выдавать непустые уникальные значения.
- `presentation/state/BoardState.kt` содержит состояние поля, тип ошибки хранения и преобразование `TokenBoard.toState()`. Проверять `BoardStateTest` на Android host и iOS Simulator.
- `presentation/tokens_screen` содержит `TokensUiState`, `WinEffectsState` и чистый `TokensReducer`; настройка фото представлена `ReinforcementUiState`. Проверять переходы `TokensReducerTest` на Android host и iOS Simulator. Android-адаптер снимка настроек находится в impl.
- Реализации `DataStoreTokenBoardRepository` и `DataStoreWinEffectsRepository` находятся в `commonMain`, принимают готовый DataStore. Создание файлов и подключение миграций относятся к платформенной сборке зависимостей.
- На iOS `IosApp` владеет единственным набором `IosRepositories` в `Application Support/Tokens`. `CommittedWriteStorage` завершает транзакцию Okio до обновления кеша DataStore 1.2.1; не убирать его без проверки отказа `atomicMove` в `IosRepositoriesTest`. Тестировать восстановление прогресса/эффектов, конкурентные изменения, повреждение файла и повтор после ошибки записи.
- Документы сохранений, JSON-кодек, валидация и Okio-сериализатор находятся в `commonMain/data/persistence`. Сохранять формат версии 1, обязательность полей и совместимость документов без `recentColors`. Повреждённые данные не заменять начальными значениями. Проверять `DocumentSerializerTest` на обеих платформах и `OkioDataStoreFileTest` на iOS.
- `TokenBoardRules` содержит чистые преобразования отметок, количества и очистки. Новые ID передаются аргументом; правила проверять `TokenBoardRulesTest` на Android host и iOS Simulator. Репозиторий применяет их внутри атомарной записи.
- Изменения правила проверять `ResizeTokenProgressTest`, генерацию ID — `TokenTest` на Android host и iOS Simulator. Потребитель репозитория находится в `feature/tokens_feature/impl`.
