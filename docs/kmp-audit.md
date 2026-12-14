# Шаг 10. Аудит KMP после переноса экранов и навигации

14 декабря 2026 года. Проверена ревизия `8fedeafbb3f636b282f89bcae965ef5c94b720a9`. Последняя ревизия приложения в этой истории — `3184de3`. Между ними добавлен только план аудита. Выводы относятся к содержимому HEAD. В рабочей копии Android [SettingsScreen][android-settings] локально убран нижний предел для расчёта стажа. Правки IDE, состояние окна Xcode и локальный каталог `app/release/` также вне проверяемой ревизии. Предыдущие сборки, выполненные в этой рабочей копии, могли включать локальный расчёт стажа.

## Вывод

Решения о победе, повторе записи, подтверждении и отмене диалогов, а также о приёме фото находятся в общем коде. Блокирующих дефектов исполнения пяти экранов при статическом аудите не подтверждено. Для выпуска iOS обнаружена отдельная конфигурационная проблема. Xcode-конфигурация Release подключает Debug-фреймворк Kotlin. Перед завершением миграции приоритетны физическая камера iOS, проверка минимальной версии iOS и обновление Android с сохранёнными данными. Объединение оставшихся источников состояния можно делать отдельно.

## 10A. Реальные цепочки вызовов

Android запускает [MainActivity][android-host] с `rememberNavController` и стартовым `TokensGraph`. [App][android-app] подключает Koin, [TokensMediatorImpl][tokens-mediator] регистрирует вложенный граф, а [ReinforcementPhotoMediatorImpl][photo-mediator] отдельно регистрирует фото в корне. На iOS [TokensApp.swift][swift-host] вызывает `mainViewController` и передаёт активность сцены в [IosApp][ios-host]. Его `KoinIsolatedContext` подключает [iosSettingsModule и iosPhotoModule][ios-di]. Общая [регистрация][destinations] передаёт реальный `NavBackStackEntry` в контент. [Обработчики][navigation] проверяют ID записи перед переходом или закрытием. Поэтому позднее завершение старого диалога не снимает заново открытый диалог того же типа.

| Экран | Общая цепочка | Android | iOS и различия |
| --- | --- | --- | --- |
| Поле | [tokensViewModel][tokens-di] привязывает ViewModel к записи. [TokensRoute][tokens-route] собирает состояние и привязывает навигатор. [TokensViewModel][tokens-vm] принимает отметку или очистку по ID, ставит операции записи в очередь и повторяет неудавшуюся операцию. [DataStoreTokenBoardRepository][board-repo] вычисляет результат по общим правилам и отдаёт новую ревизию. Победа требует пользовательского завершения, совпадения ревизии и того же активного посещения. | [tokensFeatureModule][android-di] даёт `SettingsSnapshotSource.asTokensSource()`. `AndroidTokensContent` передаёт Android-ресурсы, предпросмотр и анимацию. [TokensLifecycle][android-effects] привязывает активность к записи и управляет проигрывателем. Ориентация берётся по базовой записи под диалогом. | [IosTokensSource][ios-source] даёт тот же контракт `TokensSource`. `IosTokensScreen` передаёт ресурсы Compose и свою анимацию. [IosBoardLifecycle][ios-lifecycle] учитывает сцену и запись под диалогом, [IosTokensEffects][ios-effects] управляет звуком. [Общий экран][board-ui] сохраняет приоритет всех жетонов над фото и вход в фото через меню в тесном окне. Android отдельно резервирует место для фото сверху в широком портрете. |
| Настройки | [settingsModule][settings-di] создаёт ViewModel, навигатор и делегат записи для записи стека. [SettingsViewModel][settings-vm] читает `SettingsSource`, блокирует конкурирующую запись и через [SettingsWriteDelegate][settings-write] пишет в репозитории эффектов и подкрепления. При одновременной ошибке чтения и записи сначала восстанавливается чтение, затем повторяется последняя неудачная операция. Поле получает обновления тех же репозиториев. | [asSettingsSource][android-settings-source] проецирует Android-снимок в общее состояние. Русские, английские и итальянские строки, фото автора и URL приходят из Android-ресурсов. [androidSettingsLinks][android-links] передаёт ссылку через `ACTION_VIEW` и показывает сообщение, если обработчика нет. | [toSettingsObservation][ios-di] строит ту же проекцию из `TokensObservation`. [IosSettingsRoute][ios-settings] добавляет стрелку Back, блокирует системный жест во время записи и открывает URL через `UriHandler`. Контент и состояния редактирования общие. Источники текста и отдельные формулировки отличаются. |
| Количество | Вход с поля или настроек передаёт `count`. [countDialogViewModel][count-di] использует CreationExtras записи. [CountDialogRoute][count-route] и [SelectTokensNumberViewModel][count-vm] восстанавливают черновик, проверяют диапазон, пишут через `TokenBoardRepository.resize`, закрывают после успеха и блокируют отмену при записи. Повторное открытие получает отдельную запись и новый черновик. | Внутренний `CountDestination(count)`, `toRoute`, [NavigationDialog][android-dialog] перехватывает Back и касание снаружи. | `IosCountDestination(count)` и [IosCountDialog][ios-count] направляют жест и касание снаружи в Cancel. Количество над полем сохраняет его активность в активной сцене. Количество над настройками поле не активирует. |
| Цвет | [colorDialogViewModel][color-di] использует CreationExtras записи. [SelectColorViewModel][color-vm] наблюдает `colorSettings`, держит черновик ARGB и при подтверждении вызывает `setColor`. История меняется в той же записи репозитория. При ошибке черновик сохраняется. [ColorDialogRoute][color-route] закрывает текущий диалог после успеха. | [SelectColorScreen][android-color] использует Skydoves. Действия идут от пользовательских событий, а история и пресеты выставляют точный ARGB. Блокировка ввода распространяется на обработчики библиотеки. | [IosColorDialog][ios-color] использует HSV-круг и Material Slider. Нулевую яркость компенсирует сохранённое в композиции положение круга. Этот тон не является отдельным полем сохранённого черновика. Back возвращает в ту же запись настроек. |
| Фото | [PhotoRoute][photo-route] потребляет команду запуска в STARTED и слушает результат сохранения. [PhotoViewModel][photo-vm] сверяет идентичность ожидающего запроса, различает отмену и отказ, готовит файл через адаптер, сверяет репозиторий после неопределённой записи и закрывает только свою запись. [SharedReinforcementRepository][photo-repo] публикует сохранённый URI в поток для поля. | [ChangePhotoViewModel][android-photo-vm] сохраняет прежний ключ владельца. [PhotoDestinationContent][android-picker] регистрирует оба Activity Result launcher, а [AndroidPhotoFiles][android-files] проверяет временный JPEG камеры и импортирует галерею в приватную копию. Подготовленный URI доступен для повтора записи. Камера показывается как доступная до попытки запуска. | [photoDialogViewModel][photo-di] получает SavedStateHandle записи. [IosPhotoRoute][ios-photo] отсоединяет результат при удалении записи. [IosPhotoPicker][ios-picker] использует PHPicker и UIImagePickerController, [IosPhotoFiles][ios-files] сохраняет JPEG в `Application Support/Tokens/Photos`. Доступность камеры проверяется до ввода. После ошибки записи можно выбрать другое фото, а JPEG для повтора остаётся в памяти ViewModel. |

[SharedPhotoDialog][photo-ui] закрепляет шапку и предусматривает прокрутку действий. На iOS в низком окне предпросмотр и действия стоят рядом. На Android действия расположены вертикально и рассчитаны на крупный шрифт. На обеих платформах при записи закрытие и повторный выбор блокируются. В английском камера подписана «Make photo» на Android и «Take photo» на iOS. Различия видны и в описаниях ошибок источника. Android и iOS используют собственные строки для системных и оболочечных элементов.

### Что действительно повторяется

- **Сбор и восстановление снимка.** Android [SettingsSnapshotSource][android-source] опирается на `combine` из [ScreenState.kt][screen-state]. iOS [IosTokensSource][ios-source] повторяет тот же `combine(board, effects, reinforcement)`, первый запуск через conflated channel, сохранение последней эмиссии при ошибке, повтор через compare-and-set и обработку отмены. Обе платформы одинаково проецируют количество, цвет и эффекты для настроек. Android владеет отдельным закрываемым scope в Koin, iOS получает scope приложения. Эту разницу стоит сохранить при объединении источника.
- **Преобразования состояния.** Android-файл [SettingsReducer.kt][android-settings-source] содержит проекцию и адаптер источника, Android-файл [TokensReducer.kt][android-tokens-source] содержит адаптер и тестовые расширения. Обе платформы исполняют [общие SettingsReducer][settings-reducer] и [TokensReducer][tokens-reducer]. Первое успешное чтение заполняет снимок, ошибка оставляет прежние значения, а повтор запускает новое чтение. В Android и iOS отдельно оформлена проекция снимка для настроек. Независимые состояния записи настроек и поля оставляют ошибку одной операции в её экране. Совпадающие имена и поля этих состояний сами по себе не требуют единого редьюсера.
- **Доставка звука.** [TokensLifecycle][android-effects] и [IosTokensEffects][ios-effects] независимо запоминают `celebrationId`, передают сигнал проигрывателю при смене ID и останавливают его, когда флаг звука сброшен. Правило возникновения победы одно. Различаются источники lifecycle и платформенные операции остановки. Обе аудиокопии имеют один Git blob, но Android читает `R.raw`, а iOS — `NSBundle`.

## 10B–10C. Находки и рекомендации

### Блокирующие вопросы

**Для проверенной Debug-миграции блокеры исполнения не подтверждены. Для выпуска iOS есть блокер конфигурации.** В [project.pbxproj][xcode] задача сборки в обоих вариантах SDK вызывает `linkDebugFramework…`, а Release ищет фреймворк в `iosArm64/debugFramework` без пути для Release симулятора. Это подтверждается конфигурацией независимо от запуска. Если ожидается релизный Kotlin-фреймворк, архив в таком виде не соответствует выбранной конфигурации. Перед выпуском согласовать соответствие `CONFIGURATION`, SDK, Gradle-задачи и пути линковки. Риск изменения средний из-за ресурсов Compose и arm64-линковки. Минимальная проверка после отдельного решения — сверить задачи и пути для обеих конфигураций, собрать iOS Debug и запустить холодный старт с локализованными ресурсами. Release проверять только по отдельному разрешению.

На iOS Debug прежний линкер сообщал, что объект `libicu` для симулятора собран с минимумом 18.5 при целевой 15.0. Это открытый вопрос совместимости, а не наблюдавшийся сбой на устройстве. Проверить минимум для приложения и фреймворка и холодный старт на самом старом заявленном рантайме. Не повышать deployment target только по одной диагностике.

### Исправления и необязательная очистка

| Приоритет и доказательство | Влияние и предлагаемое действие | Риск и минимальная проверка |
| --- | --- | --- |
| **Уточнить действие при ошибке фото.** В [iOS-ресурсах][photo-strings] кнопка предлагает «Retry», а `PhotoViewModel.retry()` для одной ошибки источника только сбрасывает `sourceFailure`. После ошибки записи iOS разрешает новый источник, но старый `WRITE` имеет приоритет над новым `SOURCE` в [PhotoSelectionState][photo-state]. | Повторное нажатие не запускает источник, а новое сообщение может остаться скрытым за старым. Предпочтительно предложить явно выбрать источник снова и показывать последнюю ошибку открытия, сохраняя возможность повторить предыдущую запись. | Низкий риск для текста, средний для приоритета ошибок. Платформенным fake проверить недоступную камеру, затем ошибку записи и отказ при выборе другого источника. Проверить, что прежнее фото сохранено и галерея доступна. |
| **Проверить нативное закрытие iOS picker и большие фото.** [IosPhotoPicker][ios-picker] завершает запрос через делегаты; отдельной обработки интерактивного снятия модального представления в адаптере нет. [IosPhotoPreview][ios-preview] читает JPEG целиком и передаёт его Skia без явного ограничения размера; [Android PhotoPreview][android-preview] ограничивает декодирование. | При системном закрытии без callback запрос может остаться ожидающим. При большом снимке возможен пик памяти в предпросмотре. Сначала воспроизвести на устройстве. При подтверждении добавить завершение конкретного запроса при dismiss и ограничить размер декодирования для предпросмотра, сохраняя оригинал и формат ссылки. | Средний риск для callback и качества/ориентации изображения. На iPhone открыть PHPicker, закрыть системным жестом, снова открыть, затем сохранить большое фото с камеры. Проверить оба landscape, память, корректную ориентацию и повторное открытие. |
| **Объединить источник снимка.** [Android-источник][android-source], [iOS-источник][ios-source] и две проекции настроек повторяют правила, перечисленные выше. | Последующие изменения ошибок и повторов легко внести на одной платформе. Вынести наблюдение трёх репозиториев и проекцию `TokensObservation → SettingsObservation` в commonMain, передав scope снаружи. API экранов и поведение DataStore сохраняются. | Средний риск для начальной эмиссии и lifecycle. Проверить задержанное первое чтение, ошибку после успешной эмиссии, сохранение прежнего снимка, одновременный Retry поля и настроек и обновление фото/эффектов после записи. Использовать [SettingsSnapshotSourceTest][snapshot-test] и [IosTokensSourceTest][ios-source-test]. |
| **Свести доставку фанфары к одному переходу ID.** [TokensLifecycle][android-effects] и [IosTokensEffects][ios-effects] дублируют одно решение доставки. | Можно вынести небольшой общий переход от `WinEffectsState` к play/stop, сохранив привязку к записи, сцене и проигрывателю. Объединение двух файлов MP3 отложить до решения о способе упаковки ресурсов. | Средний риск повторной фанфары при возврате или подписке. Проверить один play на победу, stop при уходе, фон, звук и анимацию независимо, возврат к завершённому полю. |
| **Убрать демонстрационный fallback отдельно от темы.** [Spike.kt][spike] содержит `spikeMessage` и значение параметра `TokensSharedApp` по умолчанию. Оба production-хоста всегда передают контент, Swift вызывает `MainViewControllerKt`, а `SpikeTest` проверяет только строку. Имен вызова fallback в Kotlin, Swift и Xcode-конфигурации репозитория нет. | Сделать контент обязательным и удалить демонстрационную строку и её тест. Сохранить `TokensSharedApp` и [SharedTokensTheme][theme], используемые реальными экранами. Пакет с именем `spike` не переименовывать массово. | Низкий риск для приложения, возможное изменение экспортированного API фреймворка. Уточнить внешних потребителей фреймворка, затем проверить Android debug-компиляцию, iOS Debug и холодный старт обеих платформ. |
| **Сократить тестовые и ресурсные остатки.** `snapshotObserved/snapshotLoaded` в [Android TokensReducer][android-tokens-source], `resolvePhotoSelection/PhotoSelectionResult` в [PhotoSelectionState][photo-state], `loadingStarted/readFailed` общих редьюсеров и alias `PhotoUiState` имеют только тестовые вызовы либо объявления. `photo_saving` найден в трёх Android-локалях без ссылок в коде и XML. `settings.png` и `me1.png` в ресурсах impl тоже без найденных прямых ссылок. | Сначала перенести тесты на действующее наблюдение и проверку идентичности запроса. После этого убрать тестовые адаптеры и неиспользуемые строки. Старые картинки считать кандидатами до проверки merged resources, manifest и отсутствия динамических обращений. | Низкий риск для строк, выше для ресурсов с альтернативными конфигурациями. Проверить ссылки в коде, XML, Swift, сборке и сгенерированных ресурсах, затем адресные Reducer/Photo UI-тесты и debug-упаковку. |

**Уточнение от 15 декабря 2026 года, шаг 14C.** В ревизии аудита `8fedeafbb` и в текущей реализации Android [SettingsScreen][android-settings] передаёт `painterResource(R.drawable.me1)` в общий экран настроек. `me1.png` используется как фото автора. На iOS эту роль выполняет отдельный `author.png`. Проверка таблицы ресурсов Debug APK подтвердила, что отдельный `drawable/settings` имел три варианта плотности. Вызовов для него и `photo_saving` в рабочем коде, XML, манифесте и правилах сохранения ресурсов не найдено.

До очистки заголовок `TokensShared.framework` экспортировал `spikeMessage()`. После согласованного удаления в заголовке остались `mainViewController()`, `iosAppOnStart()` и `iosAppOnStop()`, используемые Swift-хостом. Использование демонстрационного символа вне репозитория неизвестно.

### Платформенные различия, которые следует сохранить

- **Навигация, жесты и окна.** У Android остаются вложенный `TokensGraph`, отдельный Mediator фото, оба deep link и ориентация по базовой записи. У iOS остаются четыре перехода, Back и свайп, правила сцены и нативные контроллеры. [Проверка мигания][back-report] показывает риск возврата к стандартному переходу. Проверка после изменения — восстановление обоих deep link на Android и фактический экран после отменённого и завершённого свайпа на iOS.
- **Идентичность и совместимость состояния.** [Android API][tokens-api] и [API фото][photo-api], внутренние и iOS `@Serializable`-маршруты, аргумент `count`, тип [ChangePhotoViewModel][android-photo-vm] и namespace ключей `photo.*`, `tokens_count_*`, `token_color_*` участвуют в восстановлении. Android [navigationViewModel][android-vm-owner] и iOS Koin создают состояние из записи. Android-интерфейс репозитория и общий DI-алиас указывают на один экземпляр, поэтому удаление регистрации без замены сломает разрешение зависимостей. Проверка — обновление и восстановление открытого диалога с прежней связкой ключей и маршрутов.
- **Хранилище и медиа.** Android [JsonStores][android-stores] и [ReinforcementDataStore][android-photo-store] мигрируют SharedPreferences. На iOS [IosRepositories][ios-repos] сохраняет в Application Support, а [CommittedWriteStorage][committed] оборачивает запись для корректного результата при отказе atomic move в DataStore. [IosReinforcementRepository][ios-photo-repo] хранит имя JPEG, Android сохраняет URI FileProvider и поддерживает прежние URI. Не объединять физические файлы, системные разрешения, правила грантов и аудиодрайверы. Проверка — обновление с тестовыми старыми данными, повтор после отказа записи, доступность прежнего фото и работа системных приложений.
- **Платформенный ввод и ресурсы.** Сохранить способы чтения локализованных ресурсов, оболочки закрытия, круг/ползунок и воспроизведение эффектов. Объединять можно смысловые строки и переходы по состоянию после проверки различий. Минимальная проверка — русский, английский и итальянский, крупный шрифт, узкое окно и чёрный/тёмный ARGB до и после поворота.

## Проверки для шага 11

| Приоритет | Что подтвердили раньше | Что проверить следующим |
| --- | --- | --- |
| 1. Фото и совместимость iOS | На `e33cd3f` iPhone SE Simulator прошёл системный PHPicker, отмену с прежним фото, фон, перезапуск и layout. Камера и отказы записи проверены с подменой результата или хранилища в [IosPhotoViewModelTest][ios-photo-test]. | Физический iPhone с камерой. Проверить отказ и повторное разрешение, создание снимка/отмену в обеих landscape-ориентациях, возврат из фона, большое фото и доступность изображения после перезапуска. Проверить минимальный поддерживаемый iOS и предупреждение линковки. |
| 2. Android, восстановление и обновление | На `e33cd3f` системная галерея и внешняя камера Pixel 9 с виртуальным снимком вернули результаты после завершения процесса. Подмены в [PhotoLayoutTest][android-photo-test] проверяли ранний результат, отмену и блокировку закрытия. На `3184de3` прошли оба deep link, вход через Mediator, Activity recreation и ориентация. [Матрица этапа 6][stage6] относится к более старому коду. | Повторить системное восстановление на актуальной сборке после подтверждённого сохранения состояния Activity. Проверить переход с предыдущей debug APK с отмеченными жетонами, фото и настройками, включая подходящий старый URI. На физическом Android проверить камеру производителя и отказ/отмену. На API 28 проверить системный fallback галереи. |
| 3. Навигация, звук и адаптивность | На `3184de3` прошли [тесты навигации][feature-test], [ориентация][orientation-test], [активность iOS][ios-lifecycle-test] и [задержанная победа][board-vm-test]. На iPhone 17 Pro и SE XCUITest подтвердил Back, отменённый и завершённый свайп, возврат к отметке и исходные экраны диалогов. В трёх возвратах после запуска медиана зелёного канала равна 248 на 194 измеренных кадрах. | На физическом устройстве проверить звук отдельно от анимации, прерывание и уход в фон во время победы. Проверить 20 жетонов и вход в фото через меню в тесном окне, iPad/планшет, обе ориентации и доступность действий с крупным шрифтом. |

В шаге 10 проверены исходники, обращения через Koin, Swift, ресурсы и Xcode, история предыдущих проверок и ссылки отчёта. Командная компиляция, тесты, IDE Sync и запуск на устройствах в рамках аудита не повторялись.

[android-app]: ../app/src/main/java/com/cerebus/tokens/app/App.kt
[android-color]: ../feature/tokens_feature/impl/src/main/java/presentation/settings_screen/SelectColorScreen.kt
[android-di]: ../feature/tokens_feature/impl/src/main/java/com/cerebus/tokens/feature/tokens_feature/di/TokensFeatureDi.kt
[android-dialog]: ../core/ui/src/main/java/com/cerebus/tokens/core/ui/NavigationDialog.kt
[android-effects]: ../feature/tokens_feature/impl/src/main/java/presentation/tokens_screen/TokensLifecycle.kt
[android-files]: ../feature/reinforcement_photo/impl/src/main/java/com/cerebus/tokens/reinforcement_photo/PhotoFiles.kt
[android-host]: ../app/src/main/java/com/cerebus/tokens/MainActivity.kt
[android-links]: ../feature/tokens_feature/impl/src/main/java/presentation/settings_screen/SettingsLinks.kt
[android-photo-store]: ../data/reinforcement/src/main/java/com/cerebus/tokens/data/reinforcement/ReinforcementDataStore.kt
[android-photo-test]: ../feature/reinforcement_photo/impl/src/androidTest/java/com/cerebus/tokens/reinforcement_photo/PhotoLayoutTest.kt
[android-photo-vm]: ../feature/reinforcement_photo/impl/src/main/java/com/cerebus/tokens/reinforcement_photo/presentation/ChangePhotoViewModel.kt
[android-picker]: ../feature/reinforcement_photo/impl/src/main/java/com/cerebus/tokens/reinforcement_photo/presentation/PhotoDestinationContent.kt
[android-preview]: ../core/ui/src/main/java/com/cerebus/tokens/core/ui/PhotoPreview.kt
[android-settings]: ../feature/tokens_feature/impl/src/main/java/presentation/settings_screen/SettingsScreen.kt
[android-settings-source]: ../feature/tokens_feature/impl/src/main/java/presentation/settings_screen/SettingsReducer.kt
[android-source]: ../feature/tokens_feature/impl/src/main/java/presentation/state/SettingsSnapshotSource.kt
[android-stores]: ../feature/tokens_feature/impl/src/main/java/data/persistence/JsonStores.kt
[android-tokens-source]: ../feature/tokens_feature/impl/src/main/java/presentation/tokens_screen/TokensReducer.kt
[android-vm-owner]: ../core/ui/src/main/java/com/cerebus/tokens/core/ui/NavigationViewModel.kt
[back-report]: kmp-ios-settings-back.md
[board-repo]: ../shared/src/commonMain/kotlin/data/tokens/DataStoreTokenBoardRepository.kt
[board-ui]: ../shared/src/commonMain/kotlin/presentation/tokens_screen/SharedTokensScreen.kt
[board-vm-test]: ../shared/src/commonTest/kotlin/presentation/tokens_screen/SharedTokensViewModelTest.kt
[color-di]: ../shared/src/commonMain/kotlin/di/ColorDialogModule.kt
[color-route]: ../shared/src/commonMain/kotlin/presentation/settings_screen/ColorDialogRoute.kt
[color-vm]: ../shared/src/commonMain/kotlin/presentation/settings_screen/SelectColorViewModel.kt
[committed]: ../shared/src/iosMain/kotlin/data/persistence/CommittedWriteStorage.kt
[count-di]: ../shared/src/commonMain/kotlin/di/CountDialogModule.kt
[count-route]: ../shared/src/commonMain/kotlin/presentation/tokens_screen/CountDialogRoute.kt
[count-vm]: ../shared/src/commonMain/kotlin/presentation/tokens_screen/SelectTokensNumberViewModel.kt
[destinations]: ../shared/src/commonMain/kotlin/navigation/TokensDestinations.kt
[feature-test]: ../app/src/androidTest/java/com/cerebus/tokens/FeatureNavigationTest.kt
[ios-color]: ../shared/src/iosMain/kotlin/com/cerebus/tokens/kmp/spike/IosColorDialog.kt
[ios-count]: ../shared/src/iosMain/kotlin/com/cerebus/tokens/kmp/spike/IosCountDialog.kt
[ios-di]: ../shared/src/iosMain/kotlin/com/cerebus/tokens/kmp/spike/IosSettingsModule.kt
[ios-effects]: ../shared/src/iosMain/kotlin/com/cerebus/tokens/kmp/spike/IosTokensEffects.kt
[ios-files]: ../shared/src/iosMain/kotlin/com/cerebus/tokens/kmp/spike/IosPhotoFiles.kt
[ios-host]: ../shared/src/iosMain/kotlin/com/cerebus/tokens/kmp/spike/MainViewController.kt
[ios-lifecycle]: ../shared/src/iosMain/kotlin/com/cerebus/tokens/kmp/spike/IosBoardLifecycle.kt
[ios-lifecycle-test]: ../shared/src/iosTest/kotlin/com/cerebus/tokens/kmp/spike/IosBoardLifecycleTest.kt
[ios-photo]: ../shared/src/iosMain/kotlin/com/cerebus/tokens/kmp/spike/IosPhotoDialog.kt
[ios-photo-repo]: ../shared/src/iosMain/kotlin/data/persistence/IosReinforcementRepository.kt
[ios-photo-test]: ../shared/src/iosTest/kotlin/com/cerebus/tokens/kmp/spike/IosPhotoViewModelTest.kt
[ios-picker]: ../shared/src/iosMain/kotlin/com/cerebus/tokens/kmp/spike/IosPhotoPicker.kt
[ios-preview]: ../shared/src/iosMain/kotlin/com/cerebus/tokens/kmp/spike/IosPhotoPreview.kt
[ios-repos]: ../shared/src/iosMain/kotlin/data/persistence/IosRepositories.kt
[ios-settings]: ../shared/src/iosMain/kotlin/com/cerebus/tokens/kmp/spike/IosSettingsScreen.kt
[ios-source]: ../shared/src/iosMain/kotlin/com/cerebus/tokens/kmp/spike/IosTokensSource.kt
[ios-source-test]: ../shared/src/iosTest/kotlin/com/cerebus/tokens/kmp/spike/IosTokensSourceTest.kt
[navigation]: ../shared/src/commonMain/kotlin/navigation/TokensNavigation.kt
[orientation-test]: ../app/src/androidTest/java/com/cerebus/tokens/OrientationNavigationTest.kt
[photo-api]: ../feature/reinforcement_photo/api/src/main/java/com/cerebus/tokens/reinforcement_photo/api/ReinforcementPhotoMediator.kt
[photo-di]: ../shared/src/commonMain/kotlin/di/PhotoDialogModule.kt
[photo-mediator]: ../feature/reinforcement_photo/impl/src/main/java/com/cerebus/tokens/reinforcement_photo/ReinforcementPhotoMediatorImpl.kt
[photo-repo]: ../shared/src/commonMain/kotlin/data/reinforcement/SharedReinforcementRepository.kt
[photo-route]: ../shared/src/commonMain/kotlin/presentation/photo/PhotoRoute.kt
[photo-state]: ../shared/src/commonMain/kotlin/presentation/photo/PhotoSelectionState.kt
[photo-strings]: ../shared/src/commonMain/composeResources/values/strings.xml
[photo-ui]: ../shared/src/commonMain/kotlin/presentation/photo/SharedPhotoDialog.kt
[photo-vm]: ../shared/src/commonMain/kotlin/presentation/photo/PhotoViewModel.kt
[screen-state]: ../feature/tokens_feature/impl/src/main/java/presentation/state/ScreenState.kt
[settings-di]: ../shared/src/commonMain/kotlin/di/SettingsModule.kt
[settings-reducer]: ../shared/src/commonMain/kotlin/presentation/settings_screen/SettingsReducer.kt
[settings-vm]: ../shared/src/commonMain/kotlin/presentation/settings_screen/SettingsViewModel.kt
[settings-write]: ../shared/src/commonMain/kotlin/presentation/settings_screen/SettingsWriteDelegate.kt
[snapshot-test]: ../feature/tokens_feature/impl/src/test/java/presentation/SettingsSnapshotSourceTest.kt
[spike]: ../shared/src/commonMain/kotlin/com/cerebus/tokens/kmp/spike/Spike.kt
[stage6]: stage-6.md
[swift-host]: ../iosApp/iosApp/TokensApp.swift
[theme]: ../shared/src/commonMain/kotlin/com/cerebus/tokens/kmp/spike/SharedTokensTheme.kt
[tokens-api]: ../feature/tokens_feature/api/src/main/java/com/cerebus/tokens/feature/tokens_feature/api/TokensMediator.kt
[tokens-di]: ../shared/src/commonMain/kotlin/di/TokensModule.kt
[tokens-mediator]: ../feature/tokens_feature/impl/src/main/java/com/cerebus/tokens/feature/tokens_feature/TokensMediatorImpl.kt
[tokens-reducer]: ../shared/src/commonMain/kotlin/presentation/tokens_screen/TokensReducer.kt
[tokens-route]: ../shared/src/commonMain/kotlin/presentation/tokens_screen/TokensRoute.kt
[tokens-vm]: ../shared/src/commonMain/kotlin/presentation/tokens_screen/TokensViewModel.kt
[xcode]: ../iosApp/iosApp.xcodeproj/project.pbxproj
