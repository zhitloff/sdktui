# sdktui

TUI-менеджер версий **JDK, Apache Maven и Gradle**. Единственный режим работы —
полноэкранный терминальный интерфейс; CLI-команд `install/use/default/list` нет.

Проект написан на **Java 27** и **Spring Boot 4.2**, TUI — на Lanterna 3.1.5.
В дистрибутив входит **jlink-runtime Java 27**, поэтому системная Java для
запуска не нужна.

## Возможности

- вкладки **JDKs / Maven / Gradle / Doctor**;
- поиск и установка JDK через **Adoptium API** (Temurin) без прокси;
- при необходимости — полный каталог **Foojay Disco v3** для остальных вендоров;
- установка Maven и Gradle из официальных каталогов;
- проверка SHA-256/SHA-512, безопасная распаковка zip/tar.gz;
- версия по умолчанию: `current`, `current-maven`, `current-gradle`;
- shell-интеграция и activate-on-exit;
- Doctor-диагностика окружения и предупреждений;
- аккуратный вид: rounded-рамки, RGB-палитра, бейджи `[LTS]`/`[installed]`,
  скроллбары, статус-бар и overlay-диалоги; ASCII-режим для узких терминалов;
- данные только в `~/.sdktui` (или `SDKTUI_HOME`).

## Требования для сборки

- **JDK 27** (Temurin 27 или другой JDK 27).
- Maven Wrapper входит в проект; отдельная установка Maven не нужна.

`scripts/build.sh` (macOS/Linux) и `scripts/build.ps1` (Windows) ищут JDK 27 в
`JAVA_HOME`, `~/.sdkman` и стандартных каталогах.

## Сборка

```bash
./scripts/build.sh test           # unit/integration tests
./scripts/build.sh -Pdist verify  # тесты + jlink runtime + zip/tar.gz
```

Windows PowerShell:

```powershell
.\scripts\build.ps1 test
.\scripts\build.ps1 -Pdist verify
```

Дистрибутив появится в `target/sdktui-<version>-dist.zip` и
`target/sdktui-<version>-dist.tar.gz`.

Smoke-тест без системной Java:

```bash
./scripts/smoke-test-dist.sh target/sdktui-<version>-dist.zip
```

## Запуск

```bash
./scripts/build.sh -q spring-boot:run
```

или из дистрибутива:

```bash
unzip target/sdktui-<version>-dist.zip -d /tmp/sdktui
/tmp/sdktui/sdktui-<version>/bin/sdktui
```

Глобальные флаги: `--version`, `--help`, `--ascii`, `--home <dir>`.
Флаг `--ascii` включает ASCII-рамки для узких терминалов.

Установка:

```bash
./scripts/install.sh                    # в ~/.local/share/sdktui + ~/.local/bin/sdktui
```

## Горячие клавиши

| Клавиша | Действие |
| --- | --- |
| `Tab` / `Shift+Tab` | переключение вкладок |
| `1`–`4` | JDKs, Maven, Gradle, Doctor |
| `Left` / `Right` | переключение панели |
| `Up` / `Down`, `j` / `k` | перемещение |
| `g` / `G` | начало / конец списка |
| `/` | поиск JDK или фильтр версий |
| `Enter` | применить поиск, установить или сделать default |
| `i` | установить выбранную версию |
| `d` | сделать выбранную установленную версию default |
| `u` | удалить выбранную установленную версию |
| `c` | очистить default |
| `r` | обновить данные |
| `p` | показать/скрыть pre-release версии Maven/Gradle |
| `a` | показать все сборки JDK |
| `e` | включить early-access JDK |
| `D` | выбрать дистрибутив JDK |
| `A` | активировать default в текущем шелле после выхода |
| `v` | показать внешние пути в Doctor |
| `?` | помощь |
| `q` | выход |

## Default и активация в шелле

TUI не может изменить окружение родительского шелла. Поэтому:

1. `d` обновляет `config.json` и ссылку `~/.sdktui/current` (symlink на Unix,
   junction на Windows).
2. Для новых терминалов добавьте в профиль:

   ```bash
   # ~/.zshrc или ~/.bashrc
   [ -f "$HOME/.sdktui/shell/env.sh" ] && . "$HOME/.sdktui/shell/env.sh"
   ```

   ```powershell
   # $PROFILE
   if (Test-Path "$HOME\.sdktui\shell\env.ps1") { . "$HOME\.sdktui\shell\env.ps1" }
   ```

3. Для текущего шелла: нажмите `A` в TUI перед выходом. Файл
   `~/.sdktui/activate.sh` (или `.ps1`) будет создан, а wrapper `sdktui()`,
   установленный из `env.sh`/`env.ps1`, применит его после выхода.

`env.sh`/`env.ps1` выставляют `JAVA_HOME`, `MAVEN_HOME`, `M2_HOME`,
`GRADLE_HOME` и добавляют их `bin` в `PATH`. Для `cmd.exe` используйте
`%USERPROFILE%\.sdktui\shell\env.cmd` и `call activate.cmd` вручную.

## Каталоги JDK

Провайдер выбирается переменной `SDKTUI_JDK_PROVIDER` или настройкой
`sdktui.catalog.jdk-provider`:

| Значение | Поведение |
| --- | --- |
| `auto` (по умолчанию) | Temurin через `api.adoptium.net`; остальные вендоры — через Foojay |
| `adoptium` | только Temurin через Adoptium API |
| `foojay` | полный каталог Foojay Disco v3 (Zulu, Corretto, Liberica и др.) |

В режиме `auto` вкладка JDK сразу загружает Temurin с Adoptium API, поэтому
работает и без доступа к Foojay. Если нужен другой вендор, его можно указать
в поиске: `/` → `corretto-21` или `zulu-21`; такой запрос уйдёт в Foojay.

Адреса каталогов можно переопределить в `application.yml`:

```yaml
sdktui:
  catalog:
    jdk-provider: auto
    adoptium-base-url: https://api.adoptium.net
    foojay-base-url: https://api.foojay.io
```

## Каталог данных

```text
~/.sdktui/
├── jdks/
├── tools/maven/
├── tools/gradle/
├── downloads/
├── cache/
├── logs/sdktui.log
├── shell/env.sh|env.ps1|env.cmd
├── current
├── current-maven
├── current-gradle
├── config.json
├── global.json
└── toolenv.json
```

Переменные:

| Переменная | Назначение |
| --- | --- |
| `SDKTUI_HOME` | переопределить каталог данных |
| `SDKTUI_JDK_PROVIDER` | каталог JDK: `auto`, `adoptium` или `foojay` |
| `SDKTUI_SHELL` | выбранный shell (`sh`, `powershell`, `cmd`) |
| `SDKTUI_JAVA_HOME` | JDK, активный в текущем шелле |

## Дистрибутив

```text
sdktui-<version>/
├── bin/sdktui
├── bin/sdktui.bat
├── lib/*.jar
├── runtime/        # jlink Java 27
└── legal/          # лицензии Temurin
```

Launcher всегда использует `runtime/bin/java` и не зависит от системной
`JAVA_HOME`.

## Ограничения

- CLI-подкоманд нет; только TUI и глобальные флаги.
- В режиме `auto` другие вендоры (кроме Temurin) запрашиваются у Foojay;
  если Foojay доступен только через прокси, используйте `SDKTUI_JDK_PROVIDER=adoptium`
  или настройте прокси для JVM.
- Doctor показывает диагностику; установка shell-интеграции пока выполняется
  добавлением строки в профиль (автоматическое действие — в следующем релизе).
- Для `cmd.exe` wrapper не создаётся; используйте `call activate.cmd`.
- На Windows junction создаётся через `cmd /c mklink /J`; права администратора
  не нужны.
- macOS `.app`/`.dmg` не входят в текущий zip-дистрибутив; при необходимости
  добавьте подпись и notarization.

## Разработка

План и история этапов: `docs/plans/20261206-sdktui-implementation.md`.
Архитектурные решения: `docs/adr/`.

## Лицензии

См. `THIRD-PARTY.md`. Lanterna распространяется по LGPL-3.0 и поставляется
отдельным jar в `lib/`.
