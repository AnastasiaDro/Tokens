# Шаг 3. Общий модуль Koin для настроек

## Задание исполнителю

Выполни шаг 3 по этому файлу. Начни с проверки фактического состояния проекта. Если часть уже готова, продолжи с первой незавершённой проверки. База плана — aa2fcd6, ветка kmp. Шаг 2 добавил Koin 4.2.2, Lifecycle ViewModel Compose 2.11.0 и Navigation Compose 2.9.2 в shared.

**Цель** — Android и iOS получают SettingsNavigator из одной декларации Koin в commonMain. Каждая ViewModel получает собственный экземпляр. Маршрут привязывает актуальный обработчик и освобождает его при уходе. Фактический переход или открытие URL выполняет платформа.

Это первый рабочий модуль общего DI. Шаг 4 посвящён NavHost, шаг 5 — общей ViewModel и делегату записи. Сейчас сохраняются существующие владельцы ViewModel, репозиториев и корутин. На iOS настройки по-прежнему принадлежат IosApp. Переход на время жизни записи в стеке проверяется отдельно на этапе маршрутов.

## 0. Сверка

- Прочитай AGENTS.md, shared/AGENTS.md, feature/tokens_feature/impl/AGENTS.md и app/AGENTS.md. Сверь git status --short и git log -3 --oneline. Не включай чужие изменения в свои коммиты.
- Проверь shared/build.gradle.kts и gradle/libs.versions.toml. Используй имеющиеся зависимости. Если публичная декларация модуля требует явного экспорта Koin Core, проверь classpath потребителя до изменения зависимостей. Android impl уже подключает libs.koinCore.
- Android-код ниже указан относительно feature/tokens_feature/impl/src/main/java, iOS — shared/src/iosMain/kotlin/com/cerebus/tokens/kmp/spike.
- Найди все точки создания и тестовые подмены.

```sh
rg -n 'IosSettingsNavigator|SettingsNavigator|tokensFeatureModule|startKoin|koinApplication' app feature shared
```

Сегодня App.onCreate запускает Koin один раз. Android-тесты также могут загружать tokensFeatureModule напрямую. На iOS IosApp создаёт настройки вручную. В docs/kmp-logic.md зафиксирован более ранний этап.

## 3A. Общий навигатор и Android DI

1. Перенеси Android presentation/settings_screen/SettingsNavigator.kt в shared/src/commonMain/kotlin/presentation/settings_screen/SettingsNavigator.kt, сохрани пакет и имена. Не оставляй два объявления одного полного имени. Метод bind сейчас internal. Сделай его доступным Android Route через границу модулей, оставив Binding приватным. Проверь AutoCloseable на обоих таргетах.
2. Сохрани Back, SelectCount(count), SelectColor, Youtube и OtherApps. Отправка синхронная. Команда без активной привязки не воспроизводится позже. Старый close не снимает новую привязку, даже если передан тот же callback. Навигатор не хранит Activity или NavController.
3. Создай shared/src/commonMain/kotlin/di/SettingsModule.kt. Предпочтительный вариант — функция, создающая свежий модуль для каждого контейнера, в том числе тестового.

```kotlin
package di

import org.koin.dsl.module
import presentation.settings_screen.SettingsNavigator

fun settingsModule() = module {
    factory { SettingsNavigator() }
}
```

4. В com/cerebus/tokens/feature/tokens_feature/di/TokensFeatureDi.kt замени локальную регистрацию SettingsNavigator на includes(settingsModule()). Оставь создание SettingsViewModel через get(). Проверь, что тестовые хосты, подключающие только tokensFeatureModule с подменами, видят фабрику. Не регистрируй модуль повторно в App.
5. В shared/src/commonTest/kotlin/di/SettingsModuleTest.kt подними изолированный koinApplication с настоящим модулем. Получи два навигатора. Проверь независимость переходов и отсутствие повторной доставки после перепривязки. Закрой контейнер в finally. Используй именованные константы для переиспользуемых значений. Существующий Android SettingsNavigatorTest уже покрывает закрытие устаревшей привязки.

### Проверка 3A

```sh
./gradlew :shared:testAndroidHostTest --tests 'di.SettingsModuleTest' :shared:iosSimulatorArm64Test --tests 'di.SettingsModuleTest' --console=plain
./gradlew :feature:tokens_feature:impl:testDebugUnitTest --tests 'presentation.settings_screen.SettingsNavigatorTest' --tests 'presentation.settings_screen.SettingsViewModelTest' :app:compileDebugKotlin --console=plain
adb devices
ANDROID_SERIAL=emulator-5554 ./gradlew :feature:tokens_feature:impl:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=presentation.SettingsFlowTest#draftSurvivesActivityRecreationAndSavedCountUpdatesSettings'
```

Подставь serial тестового эмулятора из adb devices. На macOS adb обычно находится в ~/Library/Android/sdk/platform-tools. Проверь, что фильтры запустили нужные тесты. Последний сценарий проверяет разрешение зависимостей через Android-модуль, открытие количества и возврат обновлённого значения после пересоздания Activity. При успехе зафиксируй 3A отдельно.

## 3B. Подключить тот же модуль в iOS

1. В MainViewController.kt задай один контейнер Koin на время жизни IosApp. Простой вариант — приватное свойство koinApplication { modules(settingsModule()) }. Получай SettingsNavigator через его koin.get<SettingsNavigator>() один раз при сборке IosSettingsViewModel. Не создавай контейнер в createViewController, в теле composable или в onStart. Для повторного запуска в тестах используй отдельный контейнер.
2. В IosSettingsViewModel.kt замени тип параметра на общий SettingsNavigator и убери дублирующий класс IosSettingsNavigator после переноса потребителей. Проверь IosSettingsScreen.kt и MainViewController.kt, включая все ветви Destination. Сохрани открытие ссылок через iOS UriHandler, выключение кнопки назад при сохранении, текущие переходы к количеству и цвету, восстановление поля после возврата.
3. В shared/src/iosTest/kotlin/com/cerebus/tokens/kmp/spike/IosSettingsViewModelTest.kt обнови типы. В сценарии с действиями получи навигатор через тот же модуль Koin. В тесте на перепривязку можно оставить прямой конструктор. Закрой тестовый контейнер и сохрани существующую очистку временного хранилища.
4. Обнови описание DI настроек в shared/AGENTS.md и feature/tokens_feature/impl/AGENTS.md по факту реализации. Укажи способ подключения модуля и владения экземпляром. Важно для шага 4 — изолированный koinApplication сам по себе не предоставляет контекст Compose. При переходе на koinViewModel передай существующий контейнер в Compose или явно укажи его scope. Проверь, что запрос не уходит во второй граф.

### Проверка 3B

```sh
./gradlew :shared:iosSimulatorArm64Test --tests 'com.cerebus.tokens.kmp.spike.IosSettingsViewModelTest' :shared:compileKotlinIosArm64 :shared:linkDebugFrameworkIosSimulatorArm64 --console=plain
xcodebuild -quiet -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
rg -n 'IosSettingsNavigator|factory *\{ *SettingsNavigator\(' shared/src feature/tokens_feature/impl/src
```

Ожидается одна фабрика в commonMain и ноль ссылок на старый тип. Если доступен симулятор, запусти собранное приложение через simctl и проверь отсутствие сбоя при инициализации IosApp. Запуск приложения отдельно от проверки переходов. Для интерактивных сценариев отмечай только реально подтверждённое.

## Диагностика и завершение

- NoDefinitionFoundException — проверь includes, точный импорт типа и какой контейнер делает get. При конфликте регистрации найди второе определение. Не скрывай конфликт глобальным разрешением переопределений.
- Если события получают оба экрана, проверь factory и принадлежность экземпляра ViewModel. Если навигация пропадает после пересоздания, проверь сравнение идентичности привязок при close.
- Если окружение блокирует одну проверку, заверши независимые и укажи причину. Известное предупреждение libicu о версиях симулятора учитывай отдельно от статуса сборки.
- Перед каждым коммитом проверь git diff --check, git diff --cached --check и git diff --cached --stat. В отчёте перечисли файлы, проверки с результатами, ограничения и хеши. После 3B остановись перед переносом NavHost.
