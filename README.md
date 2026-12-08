# sdktui

TUI-менеджер версий **JDK, Apache Maven и Gradle**. Единственный режим работы —
полноэкранный терминальный интерфейс; CLI-команд `install/use/default/list` нет.

Проект написан на **Java 27** и **Spring Boot 4.2**. В этой ветке UI собран на
**Spring Shell Terminal UI 4.0.4** и JLine 3.30.17; это экспериментальный
PoC, основная реализация остаётся в `master` на Lanterna.
В дистрибутив входит **jlink-runtime Java 27**, поэтому системная Java для
запуска не нужна.

Интерфейс работает в **Windows Terminal, PowerShell и cmd.exe** (Windows 10
или новее), а также в терминалах Linux, macOS, Git Bash и MINGW: JLine сам
выбирает подходящий консольный backend. Отдельного кода под конкретную ОС в
проекте нет.

Подробности PoC: [docs/spring-shell-poc.md](docs/spring-shell-poc.md).

![sdktui](screenshot.png)

## Возможности

- вкладки **JDKs / Maven / Gradle / Doctor**;
- JDK напрямую у вендоров: Temurin, Zulu, Amazon Corretto, Microsoft OpenJDK,
  BellSoft Liberica, SAP Machine, IBM Semeru, GraalVM, Alibaba Dragonwell,
  Tencent Kona;
- полный каталог **Foojay Disco v3** как fallback для остальных вендоров;
- установка Maven и Gradle из официальных каталогов;
- проверка SHA-256/SHA-512, безопасная распаковка zip/tar.gz;
- версия по умолчанию: `current`, `current-maven`, `current-gradle`;
- shell-интеграция и activate-on-exit;
- Doctor-диагностика окружения и предупреждений, включая путь до `vendors.json`;
- аккуратный вид: rounded-рамки, RGB-палитра, бейджи `[LTS]`/`[installed]`,
  скроллбары, статус-бар, overlay-диалоги и анимированный спиннер во время
  загрузки; ASCII-режим для узких терминалов;
- данные только в `~/.sdktui` (или `SDKTUI_HOME`).

## Установка

Одной командой (macOS/Linux):

```bash
curl -fsSL https://github.com/zhitloff/sdktui/releases/latest/download/install.sh | bash
```

Windows PowerShell:

```powershell
irm https://github.com/zhitloff/sdktui/releases/latest/download/install.ps1 | iex
```

Если проект опубликован в другом репозитории (форк), замените
`zhitloff/sdktui` в URL и/или задайте `SDKTUI_REPO=<owner>/<repo>`.
Установщик определяет OS и архитектуру, скачивает нужный архив из GitHub
Releases, проверяет SHA-256 и устанавливает приложение. Пока релизов нет, тот
же скрипт можно взять из ветки `master`:
`https://raw.githubusercontent.com/<owner>/sdktui/master/install.sh`.

Параметры установщика:

| Переменная | По умолчанию | Назначение |
| --- | --- | --- |
| `SDKTUI_VERSION` | последний релиз | версия, например `0.16.5` |
| `SDKTUI_PREFIX` | `~/.local/share/sdktui` / `%LOCALAPPDATA%\sdktui` | каталог приложения |
| `SDKTUI_BIN_DIR` | `~/.local/bin` (только Unix) | каталог для launcher’а `sdktui` |
| `SDKTUI_REPO` | `zhitloff/sdktui` | GitHub-репозиторий с релизами |
| `SDKTUI_DOWNLOAD_BASE` | GitHub Releases | база с архивами и `.sha256` |
| `SDKTUI_DIST` | — | локальный `.tar.gz`/`.zip` вместо скачивания |
| `SDKTUI_SHA256` | — | ожидаемая сумма для `SDKTUI_DIST` |

Пример с закреплённой версией:

```bash
curl -fsSL https://github.com/zhitloff/sdktui/releases/latest/download/install.sh \
  | SDKTUI_VERSION=0.16.5 bash
```

Установка из локально собранного дистрибутива:

```bash
./scripts/install.sh                    # из target/, в ~/.local/share/sdktui
SDKTUI_DIST=target/sdktui-<version>-dist.tar.gz bash install.sh
```

Windows:

```powershell
.\scripts\install.ps1
```

### PATH для команды `sdktui`

Установщик кладёт launcher в `~/.local/bin` (Unix) или
`%LOCALAPPDATA%\sdktui\bin` (Windows) и не меняет `PATH`. Чтобы команда
`sdktui` работала в новых терминалах, добавьте этот каталог в профиль один раз.

**macOS / Linux.** Для `zsh` (по умолчанию на macOS):

```bash
echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.zshrc
source ~/.zshrc
```

Для `bash` используйте `~/.bash_profile` (и `~/.bashrc`, если оболочка
запускается как интерактивная non-login):

```bash
echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.bash_profile
source ~/.bash_profile
```

Для `fish`:

```fish
fish_add_path ~/.local/bin
```

**Windows (PowerShell).** Добавьте каталог launcher’а в пользовательский `PATH`
и обновите текущую сессию:

```powershell
$bin = Join-Path $env:LOCALAPPDATA 'sdktui\bin'
$current = [Environment]::GetEnvironmentVariable('Path', 'User')
if (($current -split ';') -notcontains $bin) {
    [Environment]::SetEnvironmentVariable('Path', "$current;$bin", 'User')
}
$env:Path += ";$bin"
```

После этого откройте новый терминал и проверьте:

```bash
sdktui --version
```

Можно не менять `PATH`, а запускать launcher напрямую:
`%LOCALAPPDATA%\sdktui\bin\sdktui.bat` (Windows) или
`~/.local/bin/sdktui` (macOS/Linux). На Unix каталог для launcher’а можно
задать сразу при установке через `SDKTUI_BIN_DIR`.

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
`%USERPROFILE%\.sdktui\shell\env.cmd`:

```cmd
call "%USERPROFILE%\.sdktui\shell\env.cmd"
```

На Windows уже открытый терминал сохраняет старое окружение. После смены
default sdktui обновляет `HKCU\Environment` и рассылает `WM_SETTINGCHANGE`,
поэтому новые процессы подхватывают значения автоматически. Если текущий
`cmd.exe` всё ещё видит старые переменные, выполните `call` выше или откройте
новый терминал.

## Каталоги JDK

Провайдер выбирается переменной `SDKTUI_JDK_PROVIDER` или настройкой
`sdktui.catalog.jdk-provider`:

| Значение | Поведение |
| --- | --- |
| `auto` (по умолчанию) | Temurin сразу; вендор, выбранный в `D`, — напрямую; остальные — Foojay |
| `adoptium` | только Temurin через Adoptium API |
| `foojay` | полный каталог Foojay Disco v3 |

Прямые каталоги (`auto` и выбор вендора через `D`):

| Вендор | Источник | Проверка |
| --- | --- | --- |
| Eclipse Temurin | `api.adoptium.net` | SHA-256 из API |
| Azul Zulu | `api.azul.com/metadata/v1` | SHA-256 из package detail |
| Amazon Corretto | `corretto.aws` permanent URLs | `latest_sha256` |
| Microsoft OpenJDK | `aka.ms/download-jdk` | нет стабильного checksum |
| BellSoft Liberica | `github.com/bell-sw/Liberica` | digest релиза |
| SAP Machine | `github.com/SAP/SapMachine` | digest релиза |
| IBM Semeru | `github.com/ibmruntimes/semeru*-binaries` | digest релиза |
| GraalVM Community | `github.com/graalvm/graalvm-ce-builds` | digest релиза |
| Alibaba Dragonwell | `github.com/dragonwell-project/dragonwell*` | digest релиза |
| Tencent Kona | `github.com/Tencent/TencentKona-*` | digest релиза |

В режиме `auto` стартовый экран загружает Temurin, поэтому работает без
Foojay. Другой вендор можно выбрать через `D` или указать в поиске:
`/` → `corretto-21`, `zulu-21`, `semeru-21`, `graalvm-25`.
Неизвестные вендоры (например, `oracle-21`) уходят в Foojay.

GitHub отдаёт неавторизованным клиентам 60 запросов в час. Для активной
работы с GitHub-вендорами задайте токен:

```bash
export GITHUB_TOKEN=ghp_...
# или
export SDKTUI_GITHUB_TOKEN=ghp_...
```

### Файл vendors.json

При первом запуске создаётся `~/.sdktui/vendors.json` — список вендоров,
источников и алиасов. Файл можно править вручную; после изменения
перезапустите `sdktui`. Если JSON повреждён, приложение использует встроенные
defaults и пишет предупреждение в лог, не перезаписывая ваш файл.

Поля записи:

| Поле | Назначение |
| --- | --- |
| `type` | `adoptium`, `zulu`, `corretto`, `microsoft`, `github` |
| `distribution` | внутренний id вендора |
| `display_name` | имя в списке `D` |
| `owner` | владелец/вендор |
| `aliases` | дополнительные имена для поиска |
| `base_url` | API или alias-база для не-GitHub вендора |
| `repo` | GitHub-репозиторий для одного репозитория |
| `repo_pattern` | шаблон с `{major}` для per-major репозиториев |
| `feature_majors` | majors для `repo_pattern`, Corretto и Microsoft |
| `version_mode` | `tag`, `first`, `dragonwell` или `kona` |
| `tag_prefix` | префикс тега, например `sapmachine-` |
| `asset_version_regex` | regex версии по имени asset (GraalVM) |

Пример:

```json
{
  "github_api_base_url": "https://api.github.com",
  "default_distribution": "temurin",
  "vendors": [
    {
      "type": "github",
      "distribution": "sap_machine",
      "display_name": "SAP Machine",
      "owner": "SAP",
      "aliases": ["sap_machine", "sapmachine", "sap"],
      "repo": "SAP/SapMachine",
      "feature_majors": [],
      "version_mode": "tag",
      "tag_prefix": "sapmachine-"
    },
    {
      "type": "github",
      "distribution": "semeru",
      "display_name": "IBM Semeru",
      "owner": "ibmruntimes",
      "aliases": ["semeru", "ibm"],
      "repo_pattern": "ibmruntimes/semeru{major}-binaries",
      "feature_majors": [8, 11, 17, 21, 25],
      "version_mode": "tag",
      "tag_prefix": "jdk-"
    }
  ]
}
```

### Новые версии

- Temurin, Zulu, Corretto и Microsoft запрашиваются у вендора при каждом
  поиске; чтобы увидеть новый релиз, нажмите `r` или выберите вендора заново.
- GitHub-релизы кешируются на 30 минут для защиты от лимита API, но `r`,
  выбор вендора через `D` и повторный поиск очищают этот кеш.
- После установки, смены default или удаления версии список тоже обновляется.
- Правка `vendors.json` применяется после перезапуска приложения.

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
├── vendors.json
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
- GitHub-вендоры используют официальные release feeds; без `GITHUB_TOKEN`
  действует лимит 60 запросов в час на IP.
- Microsoft OpenJDK не публикует стабильный checksum по постоянному URL,
  поэтому для него проверка архива пропускается; остальные вендоры
  проверяются по SHA-256.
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
