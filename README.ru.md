# AndroVanta

[English](README.md)

<p align="center">
  <a href="https://github.com/D1spell-tech/androvanta/releases/latest"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/latest-release.svg" alt="Latest release" /></a>
  <a href="https://github.com/D1spell-tech/androvanta/actions/workflows/android.yml"><img src="https://github.com/D1spell-tech/androvanta/actions/workflows/android.yml/badge.svg?branch=main" alt="Android CI" /></a>
  <a href="https://github.com/D1spell-tech/androvanta/actions/workflows/ci.yml"><img src="https://github.com/D1spell-tech/androvanta/actions/workflows/ci.yml/badge.svg?branch=main" alt="CLI CI" /></a>
  <a href="https://github.com/D1spell-tech/androvanta/releases"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/downloads.svg" alt="Downloads" /></a>
  <a href="LICENSE"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/license.svg" alt="License" /></a>
  <a href="https://developer.android.com/about/versions/oreo"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/minimum-android.svg" alt="Minimum Android" /></a>
  <a href="https://developer.android.com/about/versions/16"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/target-android.svg" alt="Target Android" /></a>
  <br />
  <a href="https://developer.android.com/guide/topics/manifest/uses-sdk-element"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/target-sdk.svg" alt="Target SDK" /></a>
  <a href="https://developer.android.com/studio/releases/platforms"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/compile-sdk.svg" alt="Compile SDK" /></a>
  <a href="https://github.com/D1spell-tech/androvanta#android-compatibility"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/abi.svg" alt="ABI" /></a>
  <a href="https://kotlinlang.org/"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/kotlin.svg" alt="Kotlin" /></a>
  <a href="https://developer.android.com/compose"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/jetpack-compose.svg" alt="Jetpack Compose" /></a>
  <a href="https://www.gnu.org/software/bash/"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/bash.svg" alt="Bash" /></a>
  <a href="https://learn.microsoft.com/windows-server/administration/windows-commands/windows-commands"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/windows.svg" alt="Windows" /></a>
</p>

AndroVanta — проект для диагностики Android, debloat и настройки системы. Сейчас архитектура переводится на единый движок операций с проверкой возможностей устройства и двумя интерфейсами: Android-приложением и CLI для Termux, Linux, macOS и Windows. Существующие Bash- и Windows CMD-точки входа сохраняются; CLI использует ADB, Shizuku (rish) или root-shell.

> **Текущий профиль:** Xiaomi 14T (degas), HyperOS 3, Android 16. Каталог пакетов не проверен как универсальный список debloat для всех устройств Xiaomi / Redmi / POCO.

## Что уже реализовано

- Диагностика только для чтения: состояние батареи и оценка расхода, RAM и memory pressure, загрузка CPU и активные процессы, wakelock, job quota, thermal status и доступные термодатчики, заполненность хранилища и доступные показатели здоровья eMMC / UFS.
- Рекомендации по пакетам на основе каталога TSV.
- Действия над пакетами (safe_to_remove, disable_only, critical) с дополнительной жёсткой защитой критически важных пакетов.
- Локальные снимки состояния пакетов, исходных режимов AppOps и отдельных настроек перед изменениями.
- Восстановление из выбранного снимка.
- Проверка фактического состояния через повторное чтение после изменений пакетов, AppOps и системных настроек; неподтверждённые операции считаются ошибками.
- Restore проверяет итоговое состояние пакетов, AppOps и настроек и возвращает ненулевой код, если откат выполнен не полностью.
- Режим предварительного просмотра (dry-run) и отдельные обратимые настройки, включая необязательные Private DNS и управление mobile_data_always_on.

Android-приложение показывает список пакетов и проверяет root-доступ без изменения пакетов. Кроме того, в нём работает ограниченный движок твиков с root-доступом: профили «Баланс», «Батарея» и «Производительность» меняют три глобальных масштаба анимации Android и штатное энергосбережение. Исходные значения сохраняются перед первым изменением, после записи выполняется повторное чтение, а кнопка восстановления возвращает сохранённые значения. Переключение энергосбережения блокируется, если настроен автоматический порог или Dynamic Power Savings: ручное переключение способно приостановить автоматическую политику. Приложение не меняет пакеты, параметры ядра, частоты CPU/GPU, напряжения и температурные лимиты. CLI сохранён; его профиль изменения пакетов по-прежнему ограничен Xiaomi 14T / HyperOS 3 / Android 16.

Проект **не** прошивает устройство, не разблокирует загрузчик, не изменяет разделы и не использует Fastboot.

## Android-приложение (фундамент версии 0.1.0)

В Android-приложении пять разделов с оригинальным интерфейсом:

- **Обзор:** маркетинговое название устройства, если оно доступно в прошивке, модель, кодовое имя, версия Android и уровень SDK; проверка root-доступа.
- **Пакеты:** список установленных приложений, поиск и фильтры пользовательских, системных и защищённых компонентов.
- **Твики:** рабочие профили «Баланс», «Батарея» и «Производительность», отдельное управление масштабом анимации и энергосбережением, применение с root, проверка записанных значений и восстановление исходных параметров.
- **История:** активный профиль и наличие локальной точки восстановления.
- **Настройки:** русский / английский / системный язык, системная / светлая / тёмная / AMOLED-тема и палитры AndroVanta / «Цветная» / Material You.

Выбор языка и оформления сохраняется локально на устройстве. Material You использует динамические цвета обоев Android 12 (API 31) и новее; на более ранних версиях применяется фирменная палитра AndroVanta. Иконка приложения — адаптивный векторный знак с угловой буквой «A» и акцентом в виде стрелки вверх.

Список пакетов и проверка root остаются операциями только на чтение. Раздел «Твики» намеренно ограничен фиксированным списком настроек Android: три глобальных масштаба анимации и штатный режим энергосбережения. Исходное значение каждой изменяемой настройки сохраняется локально до первой записи, а результат проверяется повторным чтением. Приложение не предоставляет произвольное выполнение shell-команд и не записывает неподтверждённые kernel-параметры.

Инструкция по сборке и выпуску находится в [docs/RELEASING.md](docs/RELEASING.md). Каждый успешный push в `main` (а также ручной запуск workflow для `main`) публикует новый стабильный GitHub Release после успешных lint, JVM-тестов и сборки универсального APK. Workflow подписывает APK постоянным ключом проекта, проверяет подпись и прикладывает SHA-256. Для первого релиза необходимо добавить четыре секрета подписи, перечисленные ниже.

## Совместимость Android-приложения

- Минимальная версия ОС: **Android 8.0 Oreo (API 26)** (`minSdk = 26`).
- Целевая версия Android: **Android 16 (API 36)** (`targetSdk = 36`).
- Compile SDK: **36** (`compileSdk = 36`).
- Application ID: `com.d1spell.androvanta`.
- Формат распространения: **один универсальный APK** `AndroVanta.apk`; CI не создаёт отдельные APK для каждой ABI.
- APK содержит нативные библиотеки для всех четырёх Android ABI: `arm64-v8a`, `armeabi-v7a`, `x86` и `x86_64`. Перед публикацией CI проверяет наличие полного набора. Поэтому достаточно одного APK без отдельных загрузок под разные архитектуры. Это свойство упаковки, а не утверждение, что приложение физически проверено на каждой модели устройства.

## Автоматические релизы

[Скачать последнюю версию AndroVanta](https://github.com/D1spell-tech/androvanta/releases/latest/download/AndroVanta.apk) · [История релизов](https://github.com/D1spell-tech/androvanta/releases)

- Каждый успешный build ветки `main` создаёт один стабильный релиз. Отдельных nightly- или beta-каналов нет.
- Тег релиза имеет формат `v0.1.0+BUILD`, где `BUILD` — монотонно растущий номер запуска GitHub Actions. Это же число используется как Android `versionCode`; `versionName` APK — `0.1.0+BUILD`.
- В каждом релизе один и тот же универсальный APK `AndroVanta.apk` и файл контрольной суммы `AndroVanta.apk.sha256`. Предыдущие релизы сохраняются.
- Pull request и остальные ветки проходят проверки и загружают неподписанный APK-артефакт для тестирования, но не публикуют публичный релиз.
- Для подписи добавь четыре секрета репозитория в Actions: `ANDROVANTA_KEYSTORE_BASE64`, `ANDROVANTA_KEYSTORE_PASSWORD`, `ANDROVANTA_KEY_ALIAS` и `ANDROVANTA_KEY_PASSWORD`. Точная инструкция — в [docs/RELEASING.md](docs/RELEASING.md). Без этих секретов job релиза остановится, а не опубликует неподписанный APK или APK с отладочной подписью.
- После добавления секретов каждый push в `main` будет публиковать релиз автоматически. Также можно открыть **Actions → Android CI and Release → Run workflow**, выбрать `main` и запустить публикацию вручную — пустой commit не нужен.

## Совместимость

| Среда | Точка входа | Доступ |
|---|---|---|
| Android-приложение | AndroVanta APK | Список пакетов только на чтение; обратимые твики анимации и энергосбережения с root и восстановлением |
| Android / Termux | optimize.sh / androvanta | Shizuku (rish) или root |
| Linux / macOS | optimize.sh | ADB |
| Windows | windows/androvanta.cmd / windows/optimize.cmd | ADB |

Перед реальным apply скрипт проверяет Xiaomi 14T (degas), Android 16 и HyperOS 3 с маркерами production-прошивки: бренд и fingerprint Xiaomi, build type user, release-keys и зелёный Verified Boot. Название HyperOS выводится только при прохождении этих проверок. Это локальные признаки совместимости, а не удалённая криптографическая аттестация от Xiaomi. Другие модели Xiaomi / Redmi / POCO не считаются автоматически совместимыми с каталогом пакетов. Флаг --allow-unsupported-device отключает защиту; использовать его следует только после проверки каждого действия для конкретной модели и прошивки. Команда diagnose остаётся доступной на неизвестных устройствах и не меняет настройки.

## Быстрый запуск

Брендированные `androvanta` и `windows\androvanta.cmd` запускают сохранённые реализации `optimize.sh` и `windows\optimize.cmd`. Старые команды остаются рабочими для совместимости.

Сначала клонируйте репозиторий и перейдите в его каталог:

```sh
git clone https://github.com/D1spell-tech/androvanta.git
cd androvanta
```

### Termux + Shizuku

1. Установите необходимые консольные инструменты:

   ```sh
   pkg update && pkg install -y git bash coreutils grep sed gawk
   ```

2. Включите «Отладку по Wi-Fi», запустите Shizuku и выдайте Termux доступ.
3. Выполните диагностику и предварительный просмотр:

   ```sh
   chmod +x optimize.sh androvanta
   ./androvanta diagnose
   ./androvanta apply --dry-run
   ```

4. Изучите отчёт и список действий. Реальный apply запускайте только после проверки:

   ```sh
   ./androvanta apply
   ```

Скрипт ищет rish в PATH, ~/rish, ~/bin/rish и $PREFIX/bin/rish. При необходимости используйте официальный [каталог rish проекта Shizuku](https://github.com/RikkaApps/Shizuku/tree/master/rish), а не сторонние зеркала.

### Root

```sh
chmod +x optimize.sh androvanta
./androvanta diagnose
./androvanta apply --dry-run
./androvanta apply
```

### Linux / macOS с ADB

Установите Android Platform Tools, включите USB-отладку и подтвердите RSA-отпечаток устройства:

```sh
./androvanta diagnose
./androvanta apply --dry-run
./androvanta apply --serial=DEVICE_SERIAL
```

Вместо --serial можно задать переменную ADB_SERIAL. Проверка подключения использует тот же serial.

### Windows с ADB

Добавьте adb.exe в PATH либо поместите его в platform-tools в корне репозитория:

```bat
windows\androvanta.cmd diagnose
windows\androvanta.cmd apply --dry-run
windows\androvanta.cmd apply
windows\androvanta.cmd restore snapshots\SNAPSHOT_ID
```

Для выбора устройства задайте ADB_SERIAL. В Windows доступны ADB-режим, --dry-run, --dns HOST, --trim-caches, --disable-mobile-data-always-on и --allow-unsupported-device. Bash-опции --compile и --force-overlay-disable в CMD-версии не реализованы. Состояние app freezer только проверяется; автоматически оно не включается.

## Команды и опции

| Команда / опция | Назначение |
|---|---|
| diagnose | Диагностика только для чтения и рекомендации по пакетам; команда по умолчанию. |
| apply | Создать снимок, выполнить действия над пакетами, применить выбранные AppOps и изменить настройки. |
| restore SNAPSHOT_DIR | Восстановить записанные состояния пакетов, AppOps и настроек. |
| --dry-run | Предварительный просмотр без изменений на устройстве. Локальные файлы диагностики и снимка могут создаваться. |
| --mode | Принудительно выбрать транспорт Bash-версии: adb, shizuku или root. |
| --serial=SERIAL | Выбрать ADB-устройство. |
| --dns | Установить Android Private DNS (Bash: --dns=HOST; Windows: --dns HOST). По умолчанию DNS не меняется. |
| --disable-mobile-data-always-on | Установить `global mobile_data_always_on=0`. Не отключает мобильный интернет, но может замедлить переключение с Wi-Fi на мобильную сеть; по умолчанию не применяется. |
| --allow-unsupported-device | Обойти текущую проверку совместимости с Xiaomi 14T. Это не делает список пакетов универсальным: на другом OEM всё равно останется тот же профиль, и его нужно проверять вручную. |
| --compile | Выполнить cmd package compile -m speed-profile -a (только Bash; может занять время и повысить температуру устройства). |
| --force-overlay-disable | Установить disable_hw_overlay=1 (только Bash; необязательная настройка). |
| --trim-caches | Явно запустить pm trim-caches; по умолчанию отключено, поскольку кэш пересоздаётся и первые запуски могут стать медленнее. |
| NO_COLOR=1 | Отключить цветной вывод. |

## Диагностические отчёты

Обе версии записывают исходные показатели без изменения устройства в каталог `diagnostics/`. Windows выводит короткую цветную сводку; полный отчёт и история остаются в `assessment.txt`, `history_summary.txt` и `history.csv`. Сырые сведения о процессах и CPU сохраняются в отдельных файлах и не загромождают консоль. Сначала откройте `assessment.txt`, затем при необходимости изучите исходные файлы:

- `battery.txt`, `battery_sysfs.txt`, `battery_drain.txt` — заряд, температура, состояние батареи со стороны Android, доступные поля циклов / полной ёмкости и системную оценку расхода энергии.
- `meminfo.txt`, `pressure_memory.txt` — общий объём и доступная RAM, а также давление памяти PSI, если оно предоставляется прошивкой.
- `cpu_summary.txt`, `cpuinfo.txt`, `top.txt`, `processes.txt` — load average, число логических ядер, потребление CPU процессами и снимок процессов.
- `thermalservice.txt`, `thermal_zones.txt` — системный thermal status Android и датчики, доступные через thermal service / kernel.
- `storage.txt`, `storage_health.txt` — заполненность раздела данных и доступные показатели ресурса eMMC / UFS.
- Дополнительные отчёты фоновой активности: `wakelocks.txt`, `jobscheduler_quota.txt`, `activity_processes.txt`.
- `history.csv` и `history_summary.txt` сохраняют повторные снимки и показывают число наблюдений, среднее, минимум и максимум.

Сводная оценка в `assessment.txt` — прозрачная эвристика только по реально прочитанным показателям. Важна строка покрытия данными: недоступные датчики и sysfs-поля исключаются из расчёта, а не считаются нулём. Это не процент «оптимизированности» телефона, не сертификат здоровья железа и не бенчмарк до/после. Количество процессов и занятая RAM сами по себе не считаются проблемой. Подробности и ограничения — в [docs/ASSESSMENT.md](docs/ASSESSMENT.md).

ADB / Shizuku не всегда имеют право читать полную ёмкость батареи, счётчик циклов, термодатчики или показатели ресурса накопителя. Такие значения будут отмечены как недоступные; root может открыть часть дополнительных данных, но это зависит от устройства и ядра. Команда диагностики не меняет настройки и не завершает процессы.

## Важные ограничения

- registry/packages.tsv — рабочий каталог пакетов, который читают Bash- и CMD-версии. Совпадение имени пакета не означает, что действие безопасно на любой прошивке.
- registry/xiaomi14t_hyperos3.json хранит описательные метаданные профиля; скрипты читают TSV, а не JSON. См. [docs/REGISTRY.md](docs/REGISTRY.md).
- Снимок не является полной резервной копией и не восстанавливает пользовательские данные.
- pm trim-caches запускается только по явной опции --trim-caches: он очищает пересоздаваемые кэши приложений, которые снимок не восстанавливает.
- Текущий packages.tsv для CMD/Bash всё ещё рассчитан на Xiaomi 14T. --allow-unsupported-device обходит проверку, но не выбирает безопасный профиль для другого производителя.
- Частоты CPU/GPU, governor, scheduler и температурные лимиты не меняются. Состояние app freezer только диагностируется и автоматически не переключается.
- Необязательная компиляция пакетов меняет создаваемые Android оптимизационные артефакты и не отменяется командой restore.
- Сводная диагностическая оценка — только эвристика текущего состояния, а не доказательство оптимизации и не тест до/после. Успешная команда не доказывает улучшение производительности или автономности.
- После применения перезагрузите устройство и проверьте звонки, SMS, мобильную сеть, Wi-Fi, Bluetooth, NFC, уведомления, камеру, банковские приложения и нужные функции Xiaomi.

При сомнениях запустите diagnose, изучите diagnostics/recommendations.txt, затем apply --dry-run. Не применяйте настройки только потому, что пакет присутствует в каталоге.

## Структура репозитория

```text
.github/workflows/ci.yml   Проверки CLI
.github/workflows/android.yml CI Android-приложения и автоматические релизы
docs/                     Архитектура, каталог пакетов и методика оценки
diagnostics/              Локальные отчёты (игнорируются Git)
lib/                      Bash-модули и оценка состояния
registry/                 Рабочий TSV-каталог и метаданные профиля
snapshots/                Локальные снимки для отката (игнорируются Git)
tests/                    Автономные регрессионные тесты
windows/                  ADB для Windows и diagnostics.ps1
optimize.sh               Существующий Bash CLI
androvanta                Брендированный алиас Bash CLI
app/                      Android-приложение
README.md / README.ru.md  Документация проекта
```

## Разработка

Для автономных проверок нужны Bash и jq:

```sh
bash -n optimize.sh lib/*.sh tests/run.sh
bash tests/run.sh
```

При наличии ShellCheck дополнительно выполните:

```sh
shellcheck --severity=error optimize.sh lib/*.sh tests/run.sh
```

См. [CONTRIBUTING.md](CONTRIBUTING.md), [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/REGISTRY.md](docs/REGISTRY.md), [docs/ASSESSMENT.md](docs/ASSESSMENT.md) и [SUPPORT.md](SUPPORT.md).

## План развития

Целевая архитектура общего движка описана в [docs/ENGINE_DESIGN.md](docs/ENGINE_DESIGN.md), а границы уже реализованного и запланированного — в [engine/README.md](engine/README.md). Документы отдельно обозначают функции, которые ещё не реализованы.

Это направления дальнейшей разработки, а не уже реализованные функции:

- Общий реестр операций, используемый Android-приложением и CLI.
- Root-твики на основе обнаруженных возможностей с защитой от конфликтов с Power HAL, thermal-лимитами и неподдерживаемыми kernel-узлами.
- Экран проверки точных изменений, рисков, требований, постоянства и способов отката до применения.
- Журнал транзакций с проверкой каждого действия, undo и проверкой состояния после перезагрузки.
- Повторяемые замеры «до/после» при одинаковых условиях.

## Поддержать разработку

Адреса для криптовалютных переводов и информация о них находятся в [FUNDING.md](FUNDING.md).

## Благодарности

AndroVanta разрабатывается независимо. На направление проекта повлияли идеи, описанные в [docs/INSPIRATION.md](docs/INSPIRATION.md), включая [Universal Android Tune-Up](https://github.com/t8ja/universal-android-tuneup), [Prune](https://github.com/cyb3rl00m/prune-debloater) и [D-bloater](https://github.com/zennnez/D-bloater). Мы изучаем их подходы к обнаружению возможностей, планированию изменений, проверяемому откату и UX управления пакетами. Код и ресурсы D-bloater не копируются; сведения о лицензиях и атрибуции приведены отдельно.

При составлении каталога пакетов мы сверяли идентификаторы с базой [Universal Android Debloater Next Generation (UAD-ng)](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation), а именно с файлом [`resources/assets/uad_lists.json`](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/blob/61fda8ba7b07aff0fb1351e705455ae3961fb868/resources/assets/uad_lists.json) из зафиксированного коммита [`61fda8b`](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/commit/61fda8ba7b07aff0fb1351e705455ae3961fb868) от 21.11.2026. В той версии базы присутствуют 21 из 28 идентификаторов текущего `packages.tsv`; остальные позиции — дополнительные записи и алиасы профиля, которых в этом снимке UAD-ng нет. UAD-ng служит источником для сверки, но не является runtime-зависимостью; приложение UAD-ng в AndroVanta не включено.

**Важно различать уровни риска:** категории UAD-ng (`Recommended`, `Advanced`, `Expert`, `Unsafe`) не равны действиям AndroVanta (`safe_to_remove`, `disable_only`, `critical`). Последние и защита критических пакетов — собственная политика AndroVanta. Категория UAD-ng сама по себе не означает, что пакет можно удалять на этом устройстве. В upstream-репозитории указана лицензия GPL-3.0; её текст сохранён в [`licenses/UAD-NG-GPL-3.0.txt`](licenses/UAD-NG-GPL-3.0.txt).

## Лицензия

Собственный код AndroVanta распространяется по GNU General Public License версии 3.0 (`GPL-3.0-only`). См. [LICENSE](LICENSE). Набор данных UAD-ng также распространяется по GPL-3.0; оригинальный текст лицензии источника сохранён отдельно в [licenses/UAD-NG-GPL-3.0.txt](licenses/UAD-NG-GPL-3.0.txt).

## Отказ от ответственности

Поведение устройства зависит от модели, региона, оператора и версии прошивки. Изменения могут отключить нужные функции. Предварительно сохраните важные данные и запускайте только те действия, последствия которых понятны. Проект предоставляется без гарантий.
