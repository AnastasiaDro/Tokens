# KMP. Логика приложения и общие настройки

Обновлено после шага 5. Поле и настройки зарегистрированы через navigation.tokensDestinations. Экран настроек, действия, состояние, ViewModel, навигатор и делегат записи находятся в commonMain.

## Что находится в `shared/commonMain`

| Область | Общая реализация | Правило |
| --- | --- | --- |
| Жетоны | `domain/models/TokenBoardRules.kt`, `ResizeTokenProgress.kt` | Отметка по ID, очистка и изменение количества от 1 до 20. При уменьшении незавершённое поле не становится завершённым только из-за удаления жетонов; отметки оставшихся жетонов сохраняются по возможности. Завершение от действия пользователя отмечается отдельно. |
| Данные жетонов | `domain/repository/TokenBoardRepository.kt`, `data/tokens/DataStoreTokenBoardRepository.kt` | `Flow` текущего поля и цветов; изменения выполняются атомарно через DataStore. У поля есть ревизия, у жетонов — непустые уникальные ID. Подтверждённый цвет попадает в историю недавних цветов. |
| Эффекты победы | `domain/repository/WinEffectsRepository.kt`, `data/effects/DataStoreWinEffectsRepository.kt` | Сохраняются флаги анимации и звука. |
| Экран жетонов | `presentation/tokens_screen/TokensController.kt`, `TokensReducer.kt`, `TokensUiState.kt` | Контроллер принимает действия, наблюдает снимок данных и последовательно записывает изменения. Победа привязана к ревизии поля и текущему посещению экрана; при уходе с экрана эффекты останавливаются. Состояние содержит загрузку и ошибки чтения/записи с повтором операции. |
| Настройки | `presentation/settings_screen/SettingsViewModel.kt`, `SettingsWriteDelegate.kt`, `SettingsReducer.kt` | SettingsSource даёт текущий снимок и поток обновлений. ViewModel атомарно блокирует конкурирующие записи и запускает их в viewModelScope. Делегат сохраняет последнюю неудачную операцию для повтора. При ошибке чтения сначала восстанавливается снимок. |
| Настройка фото | `domain/repository/ReinforcementRepository.kt`, `data/reinforcement/SharedReinforcementRepository.kt` | `Flow` выдаёт флаг показа и URI фото; записи обновляют общий документ DataStore, не теряя остальные поля. |
| Результат выбора фото | `presentation/photo/PhotoSelectionState.kt` | Общие состояния ожидания источника и записи. Результат принимается только от ожидаемой камеры или галереи: устаревший callback игнорируется, отмена не выбирает фото, выбранное значение передаётся платформенному обработчику. |
| Формат сохранений | `data/persistence/TokenDocuments.kt`, `DocumentSerializer.kt`, `data/reinforcement/SharedReinforcementRepository.kt` | JSON-документы версии 1. Обязательные поля и версия проверяются при чтении; повреждённый файл не заменяется пустым состоянием. Старый документ без `recentColors` остаётся читаемым. |

## Что остаётся платформенным

- **Android:** `feature/tokens_feature/impl` и `feature/reinforcement_photo/impl` связывают общую логику с ViewModel, Compose Navigation и Activity Result. Создание DataStore и миграция старых SharedPreferences выполняются в Android-модулях. Выбор из галереи копируется в приватный файл; для камеры используется временный файл и FileProvider URI. `SavedStateHandle` хранит ожидающий источник, URI съёмки и незавершённую запись при пересоздании экрана. Отмена удаляет только собственный временный файл, не сохранённое ранее фото.
- **iOS:** `IosRepositories` создаёт DataStore в `Application Support/Tokens`; `IosTokensSource` собирает наблюдаемый снимок. `iosSettingsModule` связывает его с общей ViewModel настроек через изолированный контейнер Koin. Фото обслуживает `IosPhotoViewModel`. Системные галерея и камера возвращают байты; выбранное изображение записывается как JPEG в приватную папку `Photos`, а в документе хранится безопасное имя файла. При неудачной записи новый неподтверждённый файл удаляется, прежнее фото сохраняется.
- На обеих платформах открытие системной камеры, галереи, ссылок, навигация и жизненный цикл экрана принадлежат платформенным адаптерам. Общий код не вызывает эти API.

## Важные сценарии для следующего шага

- Обе платформы получают SettingsViewModel через di.settingsViewModel(entry). Диалог сохраняет владельца настроек. При удалении записи из стека прекращается подписка, повторный вход создаёт новую ViewModel. Данные берутся из действующих репозиториев.
- При показе фото источником истины остаётся `ReinforcementRepository.settings`; результат выбора не передаётся через отдельный навигационный кеш.
- Для фото нельзя считать отмену успехом. На Android нужно сохранять ожидающий результат после пересоздания экрана и не запускать внешний picker повторно после уже принятой команды. На iOS повторный callback от закрытого или другого источника игнорируется.

## Где проверять логику

- Общие правила: `TokenBoardRulesTest`, `ResizeTokenProgressTest`, `TokensControllerTest`, `SettingsViewModelTest`, `PhotoSelectionStateTest`, `DocumentSerializerTest`, `SharedReinforcementRepositoryTest` в `shared/src/commonTest`; они запускаются на Android host и iOS Simulator.
- Платформенное связывание: `PhotoStateTest` и тесты DataStore на Android; `IosPhotoViewModelTest`, `IosSettingsViewModelTest`, `IosRepositoriesTest` на iOS.
- Android SettingsFlowTest проверяет переходы и восстановление диалогов. При изменениях владельца настроек на iOS проверять повторный вход, стрелку и жест назад.
