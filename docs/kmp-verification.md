# Шаг 16. Финальная автоматизированная проверка KMP

15 декабря 2026 года, Москва. Сборки начаты на `27b10eb`. К завершению проверок HEAD — `7bc08ea2ad33980c72fff761b4a032225a951029`. Между ними добавлен только [план раскладки iPad](kmp-ipad-layout.md). Проверялся код рабочей копии. В Android SettingsScreen локально убран нижний предел расчёта стажа. Локальные настройки Xcode и Info.plist приведены ниже. Android Studio IDE Sync отдельно не проверялся.

| Среда | Что использовалось |
| --- | --- |
| Android | Pixel 9, API 36. Pixel Tablet, API 34, 2560×1600 px в landscape. Отдельный телефонный AVD Google APIs с Android 9, API 28. |
| iOS | iPhone SE 3-го поколения, iOS Simulator 18.6. iPad Air 5-го поколения, iOS Simulator 26.4. Xcode SDK 26.4. |
| Данные | Тестовые поля с известными ID и отметками, ARGB `-11790055`, отдельные документы эффектов и подкрепления. Для Apple и Android использовались тестовые JPEG и виртуальная камера Android Emulator. |

## 16A. Что собрано

### Xcode и Kotlin-фреймворк

В HEAD и рабочей копии фаза `Build Kotlin framework` выбирает Gradle-задачу по `PLATFORM_NAME`. Параметр `CONFIGURATION` в выборе задачи отсутствует. Проверка всех четырёх комбинаций сделана через `xcodebuild -showBuildSettings -json`. Пути в таблице приведены относительно `shared/build/bin`, рядом с ними Xcode добавляет каталог продуктов текущей конфигурации.

| Конфигурация и SDK | Kotlin-задача и путь поиска | Что подтверждено |
| --- | --- | --- |
| Debug · iphoneos | `linkDebugFrameworkIosArm64`, `iosArm64/debugFramework` | В предыдущем подписанном Debug-прогоне фреймворк собран, приложение установлено и запущено на iPad Air 11″ (M2). В шаге 16 сверены настройки и предыдущий журнал. |
| Debug · iphonesimulator | `linkDebugFrameworkIosSimulatorArm64`, `iosSimulatorArm64/debugFramework` | Новый Debug-прогон. Журнал линковки указывает на `iosSimulatorArm64/debugFramework/TokensShared.framework/TokensShared`. |
| Release · iphoneos | `linkDebugFrameworkIosArm64`, `iosArm64/debugFramework` | Статически подтверждена привязка Release к Debug-фреймворку. Исполняемый результат Release не проверен. |
| Release · iphonesimulator | `linkDebugFrameworkIosSimulatorArm64`, `iosArm64/debugFramework` | Путь явно указывает на устройство, хотя скрипт собирает симуляторный Debug-фреймворк. Исполняемый результат Release не проверен. |

Фаза в каждом случае также вызывает `syncComposeResourcesForIos`. В собранном iOS Simulator Debug присутствуют базовая, русская и итальянская таблицы Compose и `author.png` в `compose-resources`. Журнала успешной сборки Release для текущего проекта Tokens не обнаружено. Для Release подтверждены команда и настройки, упаковка ресурсов остаётся открытой. Повторный Release-прогон требует отдельного разрешения.

Подпись и идентификаторы. В HEAD Debug настроен на `com.cerebus.tokens.kmpdemo`, Automatic и выбранную Development Team. В HEAD Release использует тот же идентификатор и Automatic без явно записанной команды. В рабочей копии Release использует `com.cerebus.tokens` и выбранную Development Team. Локальная сериализация проекта Xcode сохраняет фазу и пути из таблицы. В локальном Info.plist добавлен `CADisableMinimumFrameDurationOnPhone=true`, остальные значения совпадают по смыслу. Данные IDE и локальные артефакты сборок не определяют проверяемую ревизию.

### Debug и минимальная iOS

| Ожидание | Фактический результат |
| --- | --- |
| Android Debug упакован и загружает локализации | `:app:assembleDebug` завершился успешно. На Pixel Tablet каждый запуск был COLD. Меню, настройки с фото автора и фотодиалог открылись на русском, английском и итальянском. |
| iOS Debug запускается на самом старом доступном рантайме и загружает локализации | Сборка iOS Simulator Debug прошла. XCUITest на iPhone SE с iOS 18.6 показал поле, настройки и фотодиалог на русском, английском и итальянском с отдельным холодным стартом. |
| Минимум приложения соответствует iOS 15.0 | `MinimumOSVersion` и `LC_BUILD_VERSION.minos` симуляторного `iosApp` равны 15.0. У предыдущей Debug-сборки для iPad исполняемый файл также указывает 15.0. |
| Проверка предупреждения линковщика | `TokensShared.framework/TokensShared[1888](libicu.icudtl_dat.o)` для `IOSSIMULATOR` имеет `minos 18.5`; компоновка приложения идёт с 15.0. У одноимённого объекта из текущего `iosArm64/debugFramework` поле `minos` равно 12.0, платформа `IOS`. Предупреждение подтверждено для симулятора. |
| Запуск на заявленном минимуме | Рантайм iOS 15.0 зарегистрирован в CoreSimulator как unavailable, поскольку хост новее macOS 14.99.0. Самый старый доступный рантайм — 18.6, он прошёл проверку. Запуск на 15.0 остаётся открытым. |

В Xcode также остались предупреждения о традиционном headermap и фазе сборки без описанных выходов. Они были в успешном Debug-прогоне.

## 16B. Android — обновление и восстановление

| Сценарий и ожидание | Фактический результат |
| --- | --- |
| Обновление предыдущей Debug APK с прежним хранилищем | Собрана отдельная APK из `1048db8` через `git archive`. У обеих APK `com.cerebus.tokens_new`, versionCode 12, versionName 3.3 и одинаковый SHA-256 сертификата. SHA-256 APK различаются. На Pixel Tablet предыдущая версия открыла тестовый DataStore JSON v1 и сохранила третью отметку из десяти. После `adb install -r` все три документа и JPEG совпали побайтно. Четвёртая отметка, изменённая после обновления, осталась после второго холодного старта. Сохранились число жетонов, тёмный цвет, разные флаги эффекта и доступный `content://com.cerebus.tokens.provider/reinforcement_photos/qa.jpg`. |
| Отдельная миграция прежних SharedPreferences | На Pixel 9 прошли все три метода `DataStoreMigrationTest` и `ReinforcementMigrationTest.rawFlagAndPhotoSurviveMigrationConcurrentWritesAndRestart`. Проверены точные позиции, старый счётчик, цвет, оба флага эффектов, повторное открытие и отсутствие повторного импорта. Проверка фото сохраняла строку `content://test/original`. Для этого URI тест проверяет перенос настройки и конкурентную запись. Доступность проверена отдельно для FileProvider URI из прогона обновления. |
| Галерея после завершения фонового процесса | Настоящий `com.google.android.photopicker/com.android.photopicker.MainActivity` получил `android.provider.action.PICK_IMAGES`. После Home у Tokens Activity состояние `STOPPED`, `mHaveState=true`, Bundle 7280 байт. Завершён PID 5187, задача восстановлена через Recents. PID 5554 принял результат, создана одна приватная `.img`-копия, совпадающая с исходным JPEG. После отмены следующего выбора диалог остался открыт, URI сохранился после холодного старта. |
| Камера после завершения фонового процесса | Настоящая внешняя `com.android.camera2/com.android.camera.CaptureActivity` с виртуальным изображением. После Home у Tokens Activity состояние `STOPPED`, `mHaveState=true`, Bundle 7532 байта. Завершён PID 5839. Через Recents восстановлена та же съёмка, после Shutter и Done результат принял PID 6275. Сохранён ожидающий JPEG, второго файла для результата не появилось. Отмена следующей съёмки оставила диалог доступным, временный снимок очищен, прежний JPEG остался доступен. После холодного старта URI и JPEG совпали с сохранёнными. |
| Android 9 · системный выбор фото | Открылся `com.android.documentsui/.picker.PickActivity`. Выбран `QA-Tokens.jpg`, приватная `.img`-копия побайтно совпала с исходным JPEG, URI сохранился после перезапуска. |
| Deep links и ориентация | На Pixel 9 прошли `FeatureNavigationTest.settingsAndPhotoDeepLinksRestoreTheirDestinations` и три метода `OrientationNavigationTest` для фото, диалогов количества и цвета и восстановления после пересоздания. |

При офлайн-сборке архивной APK этапа 6 из `70b4c30` первый значимый текст был `Could not download gradle-settings-9.0.1.jar ... No cached version available for offline mode`. Поэтому выполнено обновление между двумя KMP Debug-ревизиями с тем же versionCode. Системное обновление с APK Fragment-версии или опубликованной версии остаётся отдельным сценарием. Исторический прогон с Fragment APK зафиксирован в [этапе 6](stage-6.md).

## 16C. Сквозные сценарии

| Сценарий | Новый результат |
| --- | --- |
| Телефон iOS | iPhone SE открыл количество с поля и из настроек. С поля отменён выбор 10, осталось 5. Из настроек подтверждено 15, сохранился возврат в настройки. Back, прерванный и завершённый свайп проверены по состоянию экрана. После запуска осталось 15 жетонов, отметка первого и ARGB `-11790055` в DataStore. Отдельный XCUITest на поле с фото подтвердил 4×5 в landscape. |
| Телефон Android | На Pixel 9 с поля отменён выбор 10, осталось 5. Из настроек подтверждено 15, сохранился возврат в настройки, а после Back и холодного старта — 15 жетонов, две отметки и ARGB `-11790055`. Отдельный прогон Debug APK показал 4×5 с фото в landscape. Compose-тесты проверили аналогичные действия, пересоздание и точное подтверждение тёмного цвета. |
| Планшет и адаптивность | На настоящем экране Pixel Tablet с фото в landscape 2×10, в portrait 4×5. На iPad Air Simulator с фото 2×10 в обеих ориентациях. Все 20 жетонов находились в границах окна без прокрутки. iOS проверила равные размеры и отсутствие пересечения с фото. Текущий слот фото iPad — 150×150 pt, в портрете он внизу. Изменение раскладки запланировано [отдельно](kmp-ipad-layout.md). |
| Тесное окно и крупный шрифт | Android Compose проверил доступ к фото из меню в тесном окне, сетки 4×5/2×10 и доступность действий фотодиалога после поворота с крупным шрифтом. На iPhone SE в коротком landscape и на iPad Air в полноэкранном landscape проверены открытие и закрытие фотодиалога в трёх локалях с заданной Accessibility XXXL. Для тесного окна iPad отдельно прошла проверка расчёта в `IosBoardContentGeometryTest`. |
| PHPicker и сохранённое фото | iPad Air Simulator с настоящим PHPicker прошёл Cancel, прерванный свайп с сохранением открытой галереи, завершённый свайп, повторное открытие и сохранение нового JPEG. На iPhone SE отдельный XCUITest подтвердил прежний URI и SHA-256 JPEG после Cancel и холодного старта. Android системные подтверждения находятся в 16B. |
| Победа | На iPhone SE с реальной компоновкой и тестовым полем победа показалась после отметки, исчезла после фона и не повторилась при возврате на отмеченное поле. Очистка позволила получить новую победу. На Pixel 9 прошли Compose-сценарии однократного play, фона, очистки и новой победы. Android использовал тестовый `WinSoundOutput` и изолированные репозитории. XCUITest на iOS отслеживал анимацию и состояние поля, акустический результат отдельно не измерялся. |

### Подтверждения предыдущих шагов

- Шаг 12, `1048db8`. Команды play/stop, отложенная запись после ухода, привязка эффекта к сцене и отсутствие повторной фанфары уже подтверждены подменами плеера в `TokensFlowTest` и `IosTokensEffectsTest`, а также сценариями `IosBoardLifecycleTest`. Изменения после этой ревизии затронули тестовые пути чтения редьюсера, код доставки звука и lifecycle сохранился. Источники — [план и проверки 12](kmp-step-12.md), журналы `/private/tmp/tokens-12/12b.log`, `12c-gradle.log`, `12c-ui.log`.
- Шаг 13, `59f7f32`. Код `IosPhotoPicker` и `IosPhotoPreview` сохранился. Замеры 1200×800 и 8000×6000, кадрирование и EXIF взяты из [отчёта о логике](kmp-logic.md#проверки-ios-в-шаге-13). Новый прогон повторил жест и выбор, прежние замеры памяти применимы только к тому сценарию симулятора.
- Ранее измеренное исчезновение кадра затемнения и контрольные значения описаны в [проверке iOS Back](kmp-ios-settings-back.md#результат-проверки). `MainViewController` и явные переходы после шага 13 сохранились. В шаге 16 повторены функциональные жесты и переходы без покадрового замера.
- `8823f15`. Подписанная Debug-сборка iOS `iosApp.app` ранее установлен на физическом iPad Air 11″ (M2), холодный запуск подтверждён живым процессом. Источник — `/private/tmp/tokens-14-signing/after.log`, `launch.log`. Это подтверждение запуска, остальные проверки устройства относятся к шагу 17.

## 16D. Решение

- **Миграция данных.** Проверенный переход между KMP Debug APK и перенос SharedPreferences тестами прошли. Системный прогон обновления опубликованной APK и доступность прежнего MediaStore/SAF URI на устройстве остаются открытыми.
- **Android Debug.** Упаковка и основные эмуляторные сценарии прошли. Проверены реальные системные результаты после смены PID и fallback Android 9. Физическая камера производителя, разрешения, отмена и возврат из неё остаются на шаг 17.
- **iOS Debug.** Прогон прошёл на iPhone SE с 18.6 и iPad Air Simulator с 26.4. Проверки тесного окна iPad выполнены на уровне геометрии и отдельного компактного интерфейса SE. Интерактивное изменение ширины окна физического iPad ещё требует проверки.
- **Готовность iOS к выпуску.** Конфигурация Release остаётся блокером. Kotlin собирается в Debug, а Release Simulator ищет фреймворк для устройства. Нужно отдельно согласовать матрицу Release и упаковку ресурсов, затем подтвердить заявленный минимум iOS. Предупреждение по `libicu` относится к объекту симулятора и само по себе не подтверждает сбой устройства.
- **Шаг 17.** На iPad Air 11″ (M2) проверить настоящую камеру, разрешение и отказ, отмену и повторный выбор, обе ориентации и узкое окно, JPEG большого разрешения с EXIF, память импорта и показа, слышимость, фон, системное прерывание звука и возврат без повтора. На физическом Android проверить камеру производителя, разрешение и возврат после смены процесса.

## Повторная проверка раскладки iPad после шага 16

Исходная сборка — `3dd2a97`. Геометрия поля — `e19ea20`, настройки — `36f717d`. Сравнение выполнено на iPad Air 11″ (M2) Simulator, iOS 26.4, с одним JPEG и одинаковыми двумя отметками. Значения сняты с рамок элементов XCUITest в логических пунктах.

| Жетоны и окно | Сторона фото до → после | Отступ справа до → после | Зазор до сетки до → после |
| --- | ---: | ---: | ---: |
| 10, альбомное 1180×820 | 150 → 336 | 16 → 32 | 10 → 28 |
| 20, альбомное 1180×820 | 150 → 336 | 16 → 32 | 10 → 28 |
| 10, портретное 820×1180 | 150 → 394 | 335 → 213 | 443 → 28 |
| 20, портретное 820×1180 | 150 → 394 | 335 → 213 | 405 → 28 |

У 20 жетонов сохранилась сетка 2×10 и диаметр 68 pt. В альбомном окне Air 336 pt получаются из фактической ширины ряда (752 pt), зазора 28 pt и двух полей по 32 pt. В более широком окне тест геометрии подтверждает 450 pt. В портрете фото переместилось из нижней части окна над жетонами. Его сторона ограничена половиной доступной ширины поля. В настройках центры заголовка и стрелки совпали в обеих ориентациях, высота рамки заголовка увеличилась с 24 до 31 pt.

XCUITest на iPad подтвердил сохранность отметок после поворота, очистку свайпом, вход в фотодиалог с поля и через меню, изменение звука и количества, поворот открытых настроек и возврат стрелкой. При крупном шрифте правая панель прокручивалась независимо в русском, английском и итальянском интерфейсе. В тесте сохранения количества видимая кнопка подтверждения была нажата по рамке, поскольку в портретной ориентации дерево доступности не возвращало её имя.

Повторены iOS Debug, четыре проверки `IosBoardContentGeometryTest`, Android Debug-компиляция, 14 проверок `TokenBoardGeometryTest` и четыре адресных метода `SettingsScreenTest`. iPhone SE Simulator подтвердил прежнюю доступность стрелки. Проверка узких размеров выполнена расчётом геометрии и на компактном iPhone SE. Изменение ширины живого окна iPad отдельно не проверялось.

### Вариант 4×5 и возврат прежних настроек

На том же iPad Air M2 при 20 жетонах XCUITest подтвердил четыре ряда по пять и диаметр 96 pt в обеих ориентациях. Сторона фото составила 450 pt в альбомной и 316 pt в портретной ориентации, зазор до сетки — 28 pt. При 10 жетонах проверены два ряда по пять. Отметки сохранились при повороте. Восстановлены прежние рамки заголовка и стрелки, проверен возврат со страницы настроек. Прошли iOS Debug, тесты геометрии обеих платформ, Android Debug-компиляция и четыре Android UI-теста настроек.

## Команды и материалы

`JAVA_HOME` выбирался через `/usr/libexec/java_home -v 21`. Результаты новых проверок, тестовые сценарии и XML/XCResult лежат в `/private/tmp/tokens-16`. Эти файлы локальны и могут быть удалены системой.

- Android Debug: `./gradlew :app:assembleDebug --offline`. Системные проверки через `adb install -r`, `am start -W`, `uiautomator dump`, `dumpsys activity activities`, `run-as <package> kill -9 <pid>` и Recents. Для обновления — `git archive 1048db8`, `:app:assembleDebug --offline` в отдельном каталоге, `aapt2 dump badging`, `apksigner verify --print-certs`, затем `upgrade.py`.
- Адресная Android-инструментация: `ANDROID_SERIAL=emulator-5554 ./gradlew <модуль>:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=<классы или методы> --offline`. Модули `:app`, `:data:reinforcement`, `:feature:tokens_feature:impl`, `:feature:reinforcement_photo:impl`. Списки методов и результаты в `16b-navigation.log`, `16b-reinforcement-migration.log`, `16bc-tokens.log` и `16bc-photo.log`.
- iOS Debug: `xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' -derivedDataPath /private/tmp/tokens-16/ios-app CODE_SIGNING_ALLOWED=NO build`. Для сравнения настроек — `-configuration <Debug|Release> -sdk <iphoneos|iphonesimulator> -showBuildSettings -json`. Для бинарных минимумов — `vtool -show-build` и `ar -p <TokensShared> libicu.icudtl_dat.o`.
- iOS UI: `zsh /private/tmp/tokens-16/run-ios.sh <UUID> <имя-прогона> <метод-Check> [число-жетонов]`. Временный проект `Check.xcodeproj` и `Check.swift` содержат тесты количества и Back, раскладки, PHPicker, Cancel и перезапуска, локализации и победы. Для геометрии — `:shared:iosSimulatorArm64Test --tests '*IosBoardContentGeometryTest'` и три метода Android `TokenBoardGeometryTest`, журнал `16c-geometry.log`.
- Ключевые системные свидетельства: `16b-upgrade.log`, `16b-api28-selected.log`, `16b-gallery-kill-saved.txt`, `16b-gallery-selected.log`, `16b-camera-kill-saved.txt`, `16b-camera-selected.log`, `16c-android-phone.log`, `16c-android-tablet.log`, `16c-se-grid.log`, `16c-pad-grid.log` и `16c-pad-picker.log`.

## iOS Release и ICU — 15 декабря 2026 г.

Исходная ревизия `0dcfe7b`, исправление `8e5e36d`. Xcode 26.4 (17E192), SDK 26.4, JDK 21. Четыре сборки `xcodebuild build` выполнены с `CODE_SIGNING_ALLOWED=NO`, generic destination и отдельными свежими каталогами DerivedData.

Xcode выбирает задачу Kotlin по конфигурации и SDK, а затем дожидается `:shared:syncComposeResourcesForIos`. Проверки скрипта подтвердили выбор во всех четырёх случаях, ошибку для неизвестной комбинации и передачу ненулевого кода Gradle. Первый Release для симулятора попытался сформировать output для x86_64 и arm64 по одному пути карты линковки. В исправленном варианте Release использует arm64 в соответствии с целями Kotlin, а Xcode сам задаёт путь карты. У первого Release для устройства оптимизация Kotlin/Native исчерпала 2 ГиБ JVM Gradle. Для Release-фазы задано 6 ГиБ с переопределением через `KOTLIN_RELEASE_GRADLE_JVM_ARGS`.

| Конфигурация / SDK | Фактическая задача `:shared` | Вход из `shared/build/bin` | Платформа и минимум объекта Kotlin | Платформа и минимум приложения | Минимум ICU / предупреждение |
| --- | --- | --- | --- | --- | --- |
| Debug / iphoneos | `linkDebugFrameworkIosArm64` | `iosArm64/debugFramework` | IOS 15.0 | IOS 15.0 | IOS 12.0, без предупреждения ICU |
| Debug / iphonesimulator | `linkDebugFrameworkIosSimulatorArm64` | `iosSimulatorArm64/debugFramework` | IOSSIMULATOR 15.0 | IOSSIMULATOR 15.0 | IOSSIMULATOR 18.5, предупреждение |
| Release / iphoneos | `linkReleaseFrameworkIosArm64` | `iosArm64/releaseFramework` | IOS 15.0 | IOS 15.0 | IOS 12.0, без предупреждения ICU |
| Release / iphonesimulator | `linkReleaseFrameworkIosSimulatorArm64` | `iosSimulatorArm64/releaseFramework` | IOSSIMULATOR 15.0 | IOSSIMULATOR 15.0 | IOSSIMULATOR 18.5, предупреждение |

Во всех четырёх успешных сборках link map содержит объект `TokensShared.framework.o` из указанного каталога. Платформа входного объекта и исполняемого файла проверена через `vtool -show-build`. Deployment target и `MinimumOSVersion` приложения во всех случаях равны 15.0. В каждом `.app` проверены базовая, русская и итальянская таблицы Compose, `author.png` и `fanfare.mp3`. Bundle ID в собранных приложениях — `com.cerebus.tokens.kmpdemo` для Debug и локальный `com.cerebus.tokens` для Release.

Из архива коммита с исправлением повторно проверены все четыре пары через `xcodebuild -showBuildSettings` и запуск фазового скрипта с проверочной заменой Gradle. Для Release в архиве Xcode разрешил репозиторный Bundle ID `com.cerebus.tokens.kmpdemo` и пустой Development Team. Результаты архивного прогона подтверждают настройки и аргументы задачи. Результаты компиляции и линковки в таблице относятся к рабочей копии с локальными настройками.

SHA-256 объекта `libicu.icudtl_dat.o` из фреймворков совпал с одноимённым объектом arm64 из `libicu.a` во входных KLIB `org.jetbrains.skiko:skiko-iosarm64:0.150.2` и `org.jetbrains.skiko:skiko-iossimulatorarm64:0.150.2` соответственно. У устройства этот объект рассчитан на iOS 12.0. У симулятора минимум объекта 18.5 выше минимума приложения 15.0. Минимальный вариант устранения предупреждения — согласованный с текущим Skiko симуляторный артефакт с ICU, собранным для iOS 15.0. Перед заменой следует проверить ABI нативных библиотек Skiko, связку с Compose, холодный старт на iOS 15.0 и отрисовку текста на русском и итальянском. Изменение deployment target или версий зависимостей требует отдельного решения.

CoreSimulator видит установленный iOS 15.0 и помечает его недоступным на хосте с macOS новее 14.99.0. Холодный старт на iOS 15.0 остаётся открытым для симулятора и устройства. На выделенном симуляторе iOS 18.6 Release установился и запустился через `simctl`. Через пять секунд процесс оставался активным. Журнал — `ios18-release-launch.log`. Release для устройства проверен локальной сборкой и анализом Mach-O. Проверка подписи, установка на физическое устройство и распространение находятся за пределами этого прогона.

Xcode также сообщил о традиционном headermap, отсутствии выходов у фазы Kotlin и пропуске извлечения метаданных AppIntents. Сборки завершились успешно. IDE Sync в Android Studio в этом прогоне не проверялся.

Журналы и артефакты лежат в `/private/tmp/tokens-ios-release`. Итоговые журналы — `Debug-*-build.log` и `final-Release-*-build.log`, первые ошибки сохранены в `Release-*-build.log`. Настройки — соответствующие `*-settings.json`, Debug link maps — `Debug-*-link-map.txt`, Release link maps — `final-Release-*/Build/Intermediates.noindex/**/iosApp-LinkMap-normal-arm64.txt`. Сводка бинарных проверок — `products.txt`, проверка архива — `clean-checks.txt`, доступность iOS — `sim-runtimes.txt`. Файлы временные.
