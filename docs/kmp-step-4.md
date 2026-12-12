# Шаг 4. Общая навигация поля и настроек

База — 94fea38. SettingsNavigator уже создаётся общей фабрикой Koin. Выполни только шаг 4. Сначала прочитай корневой AGENTS.md и правила shared, app, feature/tokens_feature/api и impl. Сверь git status --short и последние коммиты. Проверь каждую итерацию отдельно.

## 4A. Общая регистрация двух экранов

Цель — одна регистрация поля и настроек в shared/commonMain для двух платформ. На Android существующий NavHost в MainActivity также обслуживает фото и ориентацию. Сохрани этот корневой хост и его rememberNavController.

1. Изучи TokensMediator.kt в api, TokensMediatorImpl.kt в impl, MainActivity.kt и SettingsTestActivity.kt. Контракт api не зависит от shared. Сохрани публичные сериализуемые TokensGraph, TokensBoard, TokensSettings, TokensEntry и их полные имена.
2. Добавь в shared/src/commonMain/kotlin/navigation общую функцию регистрации двух composable в NavGraphBuilder. Предлагаемый способ — inline с reified типами Board и Settings, параметром для deep links настроек и двумя composable-слотами с NavBackStackEntry. Для inline проверь noinline/crossinline и доступность типов в публичной сигнатуре. Общий код не импортирует Android-модули. Используй уже подключённую Navigation 2.
3. Подключи функцию внутри существующего builder.navigation<TokensGraph> в TokensMediatorImpl. Сохрани выбор стартового экрана, исходный URI настроек, launchSingleTop в open, TokensLifecycle и navigationViewModel(entry). Для каждого экрана передавай именно его entry. Количество, цвет, фото и обработка ссылок остаются в текущих местах.
4. Проверь, что Android не получил второй стек и тестовый host может по-прежнему стартовать сразу в настройках.

Подставь serial тестового эмулятора из adb devices. Проверяй число реально выполненных методов.

```sh
./gradlew :shared:compileAndroidMain :shared:compileKotlinIosSimulatorArm64 :app:compileDebugKotlin --console=plain
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=com.cerebus.tokens.FeatureNavigationTest#settingsEntryRestoresAndReturnsToBoard'
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=com.cerebus.tokens.OrientationNavigationTest#featureDialogsKeepUnderlyingOrientationPolicy'
ANDROID_SERIAL=emulator-5554 ./gradlew :feature:tokens_feature:impl:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=presentation.SettingsFlowTest#draftSurvivesActivityRecreationAndSavedCountUpdatesSettings'
```

## 4B. Подключить iOS к общей регистрации

1. В shared/src/iosMain/kotlin/com/cerebus/tokens/kmp/spike/MainViewController.kt замени переключение IosScreen через when на rememberNavController и NavHost внутри TokensSharedApp. Используй типизированные сериализуемые маршруты iOS и функцию 4A. Старт — поле. Стек становится единственным источником текущего экрана.
2. Свяжи TokensDestination.Settings с переходом в настройки через актуальный обработчик композиции. Привязку освобождай при выходе, не удерживай NavController в IosApp. Защити повторный переход. SettingsNavigator.Destination.Back должен закрывать только текущие настройки. Возврат стрелкой и системным жестом должен приводить к одному результату.
3. Проверь жизненный цикл. TokensController уже вызывает onStop при SettingsClicked. Каждый onStop увеличивает номер посещения. Избегай повторной остановки для одного перехода. После возврата активируй поле, только если сцена активна. Обработай оба порядка событий — старт сцены до создания графа и после него. При уходе в фон останови звук. Не запускай старую победу при возврате. Учти перекрытие композиций во время перехода.
4. Сохрани текущие iOS-диалоги поверх графа. Количество открывается с обоих экранов, цвет из настроек, фото с поля. Закрытие диалога возвращает к исходному экрану. Проверь запрет ухода во время сохранения, включая жест назад. Ссылки остаются у IosSettingsRoute.
5. Сохрани единственный контейнер Koin и текущую IosSettingsViewModel. Перенос владения ViewModel к записи стека относится к шагу 5. Не создавай второй набор DataStore или новый iOS scope при рекомпозиции.

### Проверка iOS

- Добавь адресную проверку изменённой логики активности поля с последовательностью поле → настройки → фон → возврат в приложение → поле. Проверь также возврат в фоне и отсутствие повторного запуска победы. Запусти по фактическому имени нового теста через :shared:iosSimulatorArm64Test --tests.
- Собери приложение и запусти на доступном симуляторе через xcrun simctl. Проверь переходы, стрелку, жест назад, повторное открытие и возврат из диалога. Если UI-автоматизации нет, явно укажи непроверенные сценарии. Успешный запуск процесса подтверждает только старт.

```sh
./gradlew :shared:compileKotlinIosArm64 :shared:linkDebugFrameworkIosSimulatorArm64 --console=plain
xcodebuild -quiet -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
xcrun simctl list devices booted
```

Перед завершением проверь отсутствие оставшихся обращений к IosScreen и showBoard, обнови описание навигации в правилах затронутых модулей. Проверь git diff --check и git diff --cached --check. Фиксируй проверенные итерации отдельно. В отчёте перечисли файлы, проверки, ограничения и хеши. Остановись перед объединением ViewModel.
