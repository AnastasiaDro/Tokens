# Шаг 6A. Общий диалог количества жетонов

## Задание исполнителю

Выполни только 6A. Начни с проверки фактического состояния. После каждой части запускай указанные адресные проверки и фиксируй стабильный результат отдельно. Если часть уже выполнена, проверь её и продолжай с первой незавершённой. Основа плана — ветка kmp, коммит 2af1157. История чата и временные файлы прошлых проверок не нужны.

**Результат** — Android и iOS используют одну разметку выбора количества, одну ViewModel, UiState, Action и чистый reducer в commonMain. Новое открытие получает собственный черновик. Входы с поля и из настроек возвращают на исходный экран. Пользователь видит изменения только после подтверждения записи. Шаг 6B про цвет выполняется отдельно.

## 0. Прежде чем менять код

Прочитай AGENTS.md, shared/AGENTS.md, feature/tokens_feature/impl/AGENTS.md и docs/kmp-logic.md. Для проверок навигации сверь app/AGENTS.md и core/ui/AGENTS.md. Проверь локальные изменения, особенно SettingsScreen.kt, который уже был изменён пользователем. Индексируй только относящиеся к 6A изменения.

```sh
git status --short
git log -3 --oneline
rg -n 'SelectTokensNumber|reduceTokensNumber|CountDestination|IosCountDialog|countDialog|tokens_count_draft|tokens_count_saved' shared/src feature/tokens_feature/impl/src
```

Далее **Android** означает feature/tokens_feature/impl/src/main/java, **общий код** — shared/src/commonMain/kotlin, **iOS** — shared/src/iosMain/kotlin/com/cerebus/tokens/kmp/spike.

| Где смотреть | Что учитывать |
| --- | --- |
| Android, presentation/tokens_screen/SelectTokensNumber{ViewModel,UiState,Screen}.kt | Эталон поведения и колеса. Текущий SelectTokensNumberAction смешивает ввод и внутренние результаты записи. |
| Android, presentation/SelectTokensNumberAlertData.kt и presentation/state/SaveState.kt | Диапазон и начальное значение. SaveState также нужен цвету. Сохрани полное имя и единственное объявление. |
| Android, com/cerebus/tokens/feature/tokens_feature/TokensMediatorImpl.kt и di/TokensFeatureDi.kt | Типизированный CountDestination, два входа, GuardedDialogProperties, NavigationDialog, проверка popEntryIfCurrent. |
| Общий код, di/SettingsModule.kt и presentation/settings_screen/SettingsViewModel.kt | Образец Koin и привязки к entry из шага 5. Количество имеет собственное состояние и собственный срок жизни. |
| iOS, MainViewController.kt, IosCountDialog.kt, IosSettingsModule.kt, IosBoardLifecycle.kt | Сейчас черновик хранится через remember, запись запускается в scope приложения. KoinIsolatedContext охватывает только настройки. |
| Общий код, domain/repository/TokenBoardRepository.kt | Единственная операция подтверждения — resize(count). Сохрани MIN_TOKEN_COUNT, MAX_TOKEN_COUNT и правила прогресса. |

## 6A.1. Общая логика и подключение Android

1. Перенеси состояние, ViewModel, необходимые данные и SaveState в общий код с прежними пакетами. Проверь импорты потребителей цвета. Сохрани аргументы маршрута Android, включая его сериализуемое имя. Публичный API mediator остаётся прежним.
2. Раздели ввод и результат операции. Экран отправляет Select(count), Confirm и Cancel через один onAction. Инициализация из аргумента маршрута принадлежит Route и VM. Внутренние переходы начала, успеха и ошибки записи доступны VM. Разбирай действия во ViewModel. Чистые преобразования оформи extension-функциями объекта reducer по корневым правилам.
3. Синхронно инициализируй VM один раз на entry. Сначала восстановленный черновик, затем исходное значение. Ограничь восстановленное значение действующим диапазоном. Неверный выбор игнорируй. Повторная инициализация не меняет выбор. Сохрани ключи tokens_count_draft и tokens_count_saved и типы значений.
4. На Confirm захвати выбранное число и заблокируй повторное действие до запуска корутины. В viewModelScope вызови TokenBoardRepository.resize ровно один раз. При CancellationException продолжи отмену. При ошибке сохрани черновик, разреши правку и повтор. После успеха сохрани SAVED. Восстановление SAVED закрывает текущий диалог без записи, восстановление незавершённой операции оставляет редактируемый черновик без автоповтора.
5. Отмену проверяй по актуальному state.value и передавай через навигатор диалога, привязанный к Route. Успех наблюдай как устойчивое состояние SAVED. Закрывай только текущую запись стека. Поздний результат не должен закрыть поле или настройки. Не передавай NavController во ViewModel. Прямого вызова resize достаточно для одной операции.
6. Зарегистрируй VM и её навигатор в общем Koin-модуле количества, включи его в tokensFeatureModule. Убери повторную регистрацию VM. Возьми существующий TokenBoardRepository. Привяжи koinViewModel к entry диалога. Сначала проверь на Android и обеих целях iOS доступность SavedStateHandle и его создание из CreationExtras. Не передавай пустой handle вместо восстановленного. Если общий путь недоступен, оставь минимальный адаптер восстановления на платформе и опиши ограничение.
7. Подключи существующий Android UI через передачу действий. Сохрани GuardedDialogProperties и NavigationDialog. Back, нажатие снаружи и кнопка отмены проходят через одну проверку. В тестах обнови вызовы прежнего API. В SelectTokensNumberViewModelTest есть store.put, несовместимый с используемой версией Lifecycle. Используй ViewModelProvider, как в ScreenStateTest. Каждому восстановленному экземпляру дай отдельное хранилище или ключ.

### Проверка 6A.1

В commonTest создай presentation.tokens_screen.CountDialogTest для общих сценариев, сохрани Android-проверки настоящего SavedStateHandle. Проверь обе границы, выбор без записи, двойное подтверждение с задержанной записью, отклонение отмены во время записи, ошибку и повтор, восстановление после успеха и незавершённой записи. Проверь, что очистка владельца отменяет ожидающую операцию, а новый вход получает актуальное число.

```sh
./gradlew :shared:testAndroidHostTest --tests 'presentation.tokens_screen.CountDialogTest' :shared:iosSimulatorArm64Test --tests 'presentation.tokens_screen.CountDialogTest' :shared:compileKotlinIosArm64
./gradlew :feature:tokens_feature:impl:testDebugUnitTest --tests 'presentation.tokens_screen.SelectTokensNumberViewModelTest' --tests 'presentation.ScreenStateTest.countDialogOnlyCompletesAfterSuccessfulWrite' --tests 'presentation.ScreenStateTest.twoScreensAndLateSubscriberSeeSameSavedSettings' :app:compileDebugKotlin
```

Выполни блок A ниже до завершения 6A.1. Если теряется черновик, проверь владельца и CreationExtras до изменения логики хранения.

## 6A.2. Общая разметка и колесо

1. Сравни обе реализации и перенеси Android-содержимое в общий Compose-компонент. Разметка получает неизменяемое состояние, onAction, локализованные строки и при необходимости параметры оформления. Платформа предоставляет окно, строки и системное закрытие. Из общего экрана исключи доступ к репозиторию, DI и навигации.
2. Сохрани максимальную ширину 364 dp, высоту колеса 132 dp, компактные кнопки, пресеты 1, 5, 10, 15, 20 и смысл выделения. Соблюдай правила именованных констант. Диапазон бери из состояния. Сохрани русские, английские и итальянские подписи и текущую тему обеих платформ.
3. Сохрани поведение VerticalPager, фиксацию выделенного числа при медленном отпускании в обе стороны, ограничение перелистывания, синхронизацию пресета и колеса, семантику setProgress и disabled. Программный скролл не должен возвращать старый выбор. Сохрани Android COUNT_VALUE_TAG и COUNT_WHEEL_TAG и используемые iOS-теги. Проверь видимость internal при переносе между модулями.
4. При SAVING блокируй элементы, сохраняя геометрию. Проверь также повтор после ERROR. При необходимости сохрани место ошибки на время повторной записи. На Android оставь тонкую обёртку ресурсов. На iOS подключи общий компонент в 6A.3, чтобы не создавать временную вторую модель состояния.

### Блок A. Android, владельцы и навигация

Используй тестовый эмулятор. Подставь реальный serial из adb devices. Запускай по очереди. В 6A.2 после замены содержимого повтори блок A и добавь блок B. Сверь имена и число выполненных методов по XML в build/outputs/androidTest-results/connected соответствующего модуля.

```sh
adb devices
ANDROID_SERIAL=emulator-5554 ./gradlew :feature:tokens_feature:impl:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=presentation.SettingsFlowTest#draftSurvivesActivityRecreationAndSavedCountUpdatesSettings,presentation.SettingsFlowTest#cancelDiscardsDraftAndReopeningUsesSavedCount,presentation.SettingsFlowTest#savingSurvivesRecreationBlocksBackAndFailureCanRetry,presentation.tokens_screen.TokensFlowTest#countDialogUpdatesBoardThroughFlowWithoutVictory'
```

### Блок B. Android, колесо и кнопки

```sh
./gradlew :app:compileDebugKotlin :shared:compileKotlinIosSimulatorArm64
ANDROID_SERIAL=emulator-5554 ./gradlew :feature:tokens_feature:impl:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=presentation.tokens_screen.TokenCountWheelTest,presentation.SettingsScreenTest#countWheelAndPresetsDelegateDraftWithoutSaving,presentation.SettingsScreenTest#countSaveBlocksAllActionsAndErrorKeepsSelection'
```

## 6A.3. iOS, оба входа и жизненный цикл

1. В существующий изолированный контейнер IosApp подключи тот же модуль количества и зарегистрируй TokenBoardRepository через repositories.tokens. Убедись, что KoinIsolatedContext доступен и для диалога, открытого с поля. Сохрани единственный контейнер и один набор DataStore.
2. Предпочтительный вариант — типизированный dialog с аргументом count в существующем NavHost и собственным entry. Проверь фактическую поддержку guarded dismissal на iOS. Используй одну оконную оболочку. При переходе на dialog убери вложенный Dialog и старый countDialog, перенаправь TokensDestination.SelectCount и SettingsNavigator.Destination.SelectCount. Привязка переходов освобождается вместе с композицией.
3. В MainViewController текущий listener передаёт destination.hasRoute<Board>() в IosBoardLifecycle. При появлении диалога сохраняй активность базового маршрута. Иначе при закрытии можно повторно запустить поле либо потерять остановку при сворачивании. Проверь поле → количество → фон → возврат и настройки → количество → отмена. За диалогом остаётся тот же экземпляр SettingsViewModel. Шаг 4 уже останавливает эффекты при переходе в настройки.
4. Проверь отмену жестом и снаружи окна до и во время записи. Если системный dialog обходит блокировку, сохрани управляемую iOS-оболочку с отдельным владельцем ViewModelStore на одно открытие и явным clear при окончательном закрытии. Проверь его тестом. Выбери один из вариантов, не поддерживай оба пути одновременно.
5. После миграции в IosCountDialog.kt не должно остаться параллельного черновика, вызова resize из UI или запуска сохранения в application scope. Обнови связанные правила shared/AGENTS.md, feature/tokens_feature/impl/AGENTS.md и раздел количества в docs/kmp-logic.md.

### Проверка 6A.3

Добавь iOS-тест создания VM через реальный модуль количества и изолированное хранилище по образцу IosSettingsViewModelTest. Проверь отмену, успешную запись и повторное открытие, отсутствие второй записи и сохранность прогресса. При изменении IosBoardLifecycle добавь целевые проверки базового маршрута и запусти его класс.

```sh
./gradlew :shared:iosSimulatorArm64Test --tests 'com.cerebus.tokens.kmp.spike.IosCountDialogTest' :shared:compileKotlinIosArm64 :shared:linkDebugFrameworkIosSimulatorArm64
xcodebuild -quiet -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' -derivedDataPath /private/tmp/tokens-6a-derived CODE_SIGNING_ALLOWED=NO build
xcrun simctl list devices booted
```

На отдельном тестовом симуляторе запусти XCUITest. В прошлых шагах использовался временный проект, его наличие не гарантировано. При необходимости создай временный UI-test target вне рабочего дерева и запускай через xcodebuild test с явным id симулятора. Bundle ID приложения — com.cerebus.tokens.kmpdemo. Тестовые данные изолируй, уменьшение количества может убрать отметки.

- С поля открой меню → количество, измени черновик и отмени. Повторный вход показывает прежнее число.
- Из настроек открой количество, выбери другое число, подтверди. Проверь возврат в настройки, обновлённое число и соответствующее поле после возврата. Проверь сохранение после перезапуска.
- Проверь повторный вход, доступность кнопок на небольшом iPhone в landscape, колесо и крайние значения. Ошибку и долгую запись моделируй через fake в тестах. Укажи отдельно, какие проверки прошли через UI.

## Завершение

После каждой итерации проверь git diff --check, git diff --cached --check и состав изменений. Сохрани только проверенные изменения задачи. При блокировке продолжай независимые проверки и укажи точную причину. Известное предупреждение libicu не требует изменения deployment target. В отчёте дай хеши, файлы, команды, число выполненных тестов и ограничения. Отдельно укажи статус IDE Sync и физических устройств. Остановись перед 6B.
