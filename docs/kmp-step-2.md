# Шаг 2. Подготовить Koin, Lifecycle и Compose Navigation для KMP

## Задание исполнителю

Выполни только шаг 2 по этому файлу. Начни с проверки текущего состояния. Если часть уже сделана, проверь её и продолжай с первого незавершённого пункта. После каждой части запиши в ответе результат, команды и причины оставшихся блокировок. Следуй корневому AGENTS.md и правилам затронутых модулей.

**Готовый результат** — Android запускается с Koin 4.2.2, существующие ViewModel создаются через прежний механизм, а shared имеет зависимости для общей ViewModel и типизированной Navigation 2. Android и iOS компилируются. Проверки ниже подтверждают сохранение поведения Android при пересоздании Activity.

База плана — f6d871a на ветке kmp. В отдельной копии на Kotlin 2.4.21, Compose Multiplatform 1.12.2, AGP 9.3.1 и Gradle 9.6.0 компилировались viewModelOf, koinViewModel с владельцем NavBackStackEntry, NavHost, composable<T> и dialog<T> с toRoute<T>(). Собран framework для iOS Simulator. Это проверка API на этапе компиляции. Жизненный цикл общей ViewModel в работающем приложении ещё предстоит проверить после подключения маршрутов. Временный патч для выполнения плана не нужен.

## 0. Сверить исходное состояние

- Прочитай AGENTS.md, shared/AGENTS.md, feature/tokens_feature/impl/AGENTS.md, feature/reinforcement_photo/impl/AGENTS.md. Для проверок посмотри app/AGENTS.md и core/ui/AGENTS.md.
- Проверь текущие версии в settings.gradle.kts, build.gradle.kts, gradle/libs.versions.toml, gradle/wrapper/gradle-wrapper.properties и shared/build.gradle.kts. Если версии уже новее, не понижай их автоматически.
- Сверь изменения пользователя. На момент планирования отдельно изменены SettingsScreen.kt, файлы IDE и каталог app/release/. Индексируй только свои изменения.
- Документ docs/kmp-logic.md описывает более ранний этап. Сейчас SharedSettingsScreen, SettingsUiState, SettingsAction, SettingsReducer и SettingsController уже общие. ViewModel и навигация пока платформенные.

```sh
git status --short
git log -1 --oneline
rg -n 'libs\.(koin|navigationCompose|androidxLifecycle)|org.koin.androidx.viewmodel.dsl' -g '*.kts' -g '*.kt'
```

## 2A. Обновить существующий Android DI

1. В gradle/libs.versions.toml поменяй только значение koin с 3.5.0 на 4.2.2. Существующие koinCore, koinAndroid и koinTest должны продолжать ссылаться на эту версию.
2. Замени импорт `org.koin.androidx.viewmodel.dsl.viewModel` на `org.koin.core.module.dsl.viewModel` в двух файлах.
   - feature/tokens_feature/impl/src/main/java/com/cerebus/tokens/feature/tokens_feature/di/TokensFeatureDi.kt
   - feature/reinforcement_photo/impl/src/main/java/com/cerebus/tokens/reinforcement_photo/di/ReinforcementPhotoDi.kt
3. Сохрани определения viewModel, factory и single, порядок параметров, закрытие SettingsSnapshotSource и единственный startKoin в Android Application. В core/ui/.../NavigationViewModel.kt владелец ViewModel и SavedStateHandle берутся из конкретного NavBackStackEntry. Замена этого кода относится к переносу маршрутов.
4. Проверь компиляцию. При первом запуске разреши Gradle получить недостающие зависимости из настроенных репозиториев.

```sh
./gradlew :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin :feature:tokens_feature:impl:compileDebugAndroidTestKotlin --console=plain
```

**Контрольная точка** — нет ошибок компиляции и предупреждений о старом пакете Koin viewModel. Выполни Android-проверки из раздела 2C. При успехе зафиксируй отдельно изменение версии и двух импортов.

## 2B. Подключить зависимости в commonMain

В gradle/libs.versions.toml добавь в существующие секции следующие ключи. Имена выбраны отдельно от Android-алиасов, чтобы не переопределить зависимости модулей api и impl.

```toml
[versions]
lifecycleKmp = "2.11.0"
navigationKmp = "2.9.2"

[libraries]
koinComposeViewModel = { module = "io.insert-koin:koin-compose-viewmodel", version.ref = "koin" }
lifecycleKmpViewModelCompose = { module = "org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose", version.ref = "lifecycleKmp" }
navigationKmpCompose = { module = "org.jetbrains.androidx.navigation:navigation-compose", version.ref = "navigationKmp" }
```

В shared/build.gradle.kts внутри существующего commonMain.dependencies добавь три строки.

```kotlin
implementation(libs.koinComposeViewModel)
implementation(libs.lifecycleKmpViewModelCompose)
implementation(libs.navigationKmpCompose)
```

Android-алиасы lifecycle 2.6.1 и navigation 2.9.6 пока остаются отдельными. Номера версий у разных групп Maven могут отличаться. Проверь фактически выбранные Android-зависимости, включая транзитивные. Если в отчёте есть FAILED, успешного завершения задачи dependencyInsight недостаточно.

```sh
./gradlew :app:dependencyInsight --configuration debugRuntimeClasspath --dependency koin-core
./gradlew :app:dependencyInsight --configuration debugRuntimeClasspath --dependency lifecycle-viewmodel
./gradlew :app:dependencyInsight --configuration debugRuntimeClasspath --dependency navigation-compose
./gradlew :shared:compileAndroidMain :shared:compileKotlinIosSimulatorArm64 :shared:compileKotlinIosArm64 :app:compileDebugKotlin --console=plain
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64 --console=plain
```

**Контрольная точка** — все три цели компилируются, framework линкуется, Android runtime classpath разрешается. Повтори 2C на итоговом графе, если изменились Android runtime-зависимости. Зафиксируй отдельно изменения каталога и shared/build.gradle.kts после проверки.

## 2C. Проверить создание ViewModel и восстановление состояния

Используй тестовый Android-эмулятор. Выбери его по adb devices и укажи настоящий serial вместо примера. На macOS при отсутствии adb в PATH используй ~/Library/Android/sdk/platform-tools/adb. Запускай команды последовательно.

```sh
adb devices
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=com.cerebus.tokens.FeatureNavigationTest#boardSettingsAndPhotoKeepTheirDestinationAfterRecreation'
ANDROID_SERIAL=emulator-5554 ./gradlew :feature:tokens_feature:impl:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=presentation.SettingsFlowTest#draftSurvivesActivityRecreationAndSavedCountUpdatesSettings'
ANDROID_SERIAL=emulator-5554 ./gradlew :feature:tokens_feature:impl:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=presentation.SettingsFlowTest#colorDraftSurvivesRecreationAndConfirmationWritesOnce'
```

Проверь по выводу или XML в build/outputs/androidTest-results/connected соответствующего модуля, что каждый фильтр действительно запустил выбранный метод. Первый тест проверяет реальный граф приложения и восстановление поля, настроек и фото. Остальные проверяют черновики количества и цвета, обновление настроек и однократное подтверждение цвета. Эти проверки покрывают все пять регистраций ViewModel двух изменённых DI-модулей.

## Если проверка не прошла

- При ошибке загрузки отличи отсутствие артефакта в кеше от конфликта версий. Сохрани координаты и первую содержательную причину. Для конфликта проверь dependencyInsight по конкретному артефакту.
- При сбое Koin найди вложенную причину InstanceCreationException. Сверь параметры SavedStateHandle, наличие нужного определения и владельца записи. Не превращай ViewModel или navigator в single для обхода сбоя.
- При ошибке линковки сохрани первую ошибку линкера. Известные предупреждения о bundle ID и libicu сами по себе не доказывают сбой. Не меняй deployment target в этом шаге.
- Если недоступен эмулятор или Xcode, заверши независимые проверки и явно отметь, что осталось неподтверждённым. Не отмечай шаг пройденным по одному Gradle help или нулю запущенных тестов.
- Если для исправления потребуется менять архитектуру, версию Kotlin, Compose или AGP, сначала покажи конкретный конфликт и варианты решения.

## Передача результата

Проверь git diff --check, git diff --cached --check и состав каждого изменения. В итоговом сообщении перечисли изменённые файлы, выбранные версии Android runtime, результаты компиляции и тестов, предупреждения и хеши проверенных изменений. Укажи отдельно статус IDE Sync и запуска на устройстве.

**Граница шага** — готовые зависимости. Следующий шаг 3 посвящён общему модулю DI. Перевод IosApp на NavHost, замена navigationViewModel на koinViewModel, общая SettingsViewModel и делегат записи выполняются позже. Тогда отдельно проверить, что диалог сохраняет экземпляр ViewModel настроек, возврат на поле освобождает его, а повторный вход создаёт новый.
