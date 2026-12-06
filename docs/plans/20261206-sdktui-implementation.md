# sdktui: TUI-менеджер версий JDK/Maven/Gradle на Java 27 + Spring Boot 4

## Overview

Создать `sdktui` — полноэкранный терминальный менеджер версий JDK, Apache Maven и
Gradle. Функциональность повторяет `sdkver` (Go + Bubble Tea), но:

- только TUI, без CLI-команд `install/use/default/list/...`;
- исходный код и сборка на **Java 27**;
- приложение на **Spring Boot 4.2.x**;
- в дистрибутив входит **jlink-runtime Java 27**, системная Java не требуется;
- данные хранятся в `~/.sdktui` (переопределяется `SDKTUI_HOME`);
- активация версии в текущем шелле — через wrapper и `activate-on-exit`.

Проект создаётся с нуля в `/Users/paul/DEV/AI_PROJECTS/sdktui`.

## Context (from discovery)

Изучен `/Users/paul/DEV/AI_PROJECTS/sdkver` (~7,5 тыс. строк Go). Что переносим:

- `internal/foojay` — клиент Foojay Disco v3 (`/packages`, `/ids/{id}`,
  `/distributions`);
- `internal/distros` — каталог дистрибутивов JDK и кэш;
- `internal/packages` — фильтрация, сортировка, «последняя сборка на major»;
- `internal/version` — разбор и сравнение Java-версий, `distro@version`;
- `internal/installer` — plan/execute установки JDK;
- `internal/tools` — каталоги и установка Maven/Gradle;
- `internal/archive` — безопасная распаковка zip/tar.gz;
- `internal/fetch` — загрузка, checksums, прогресс, retry;
- `internal/config`, `internal/store` — каталог данных, config.json, метафайлы;
- `internal/globalenv`, `internal/toolenv` — symlink/junction и постоянные версии;
- `internal/envgen`, `internal/pathlist` — shell-скрипты и PATH;
- `internal/tui` — вкладки JDKs/Maven/Gradle/Doctor, клавиши, overlays, прогресс;
- `internal/cli/doctor.go` — диагностика.

Что не переносим: CLI-команды, shell-команды `init/use/deactivate/env`, парсинг
аргументов подкоманд.

## Принятые решения

| Решение | Выбор |
|---|---|
| TUI-библиотека | **Lanterna 3.1.5** (LGPL-3.0, отдельным jar) |
| Каталог данных | **`~/.sdktui`**, переопределение `SDKTUI_HOME` |
| Активация в шелле | **wrapper + `activate-on-exit`** |
| Дистрибутив | **jlink-runtime + zip/tar.gz**, jpackage — позже |
| Сборка | **Maven 3.9.16 wrapper**, Java 27 (компиляция `release=27`) |
| Spring Boot | **4.2.x** (поддерживает Java 27) |
| JSON | **Jackson 3** (`tools.jackson`) из BOM Boot 4 |
| HTTP | JDK `HttpClient` + Spring-конфигурация |
| Архивы | Apache Commons Compress |

## Development Approach

- **testing approach: Regular** — сначала код, затем тесты в той же задаче.
- Каждая задача завершается зелёными тестами; следующая задача не начинается,
  пока тесты предыдущей не проходят.
- Малые изменения, один логический блок за задачу.
- Все новые и изменённые функции покрываются unit-тестами (успех + ошибки).
- Интеграционные тесты используют временный `SDKTUI_HOME`, MockWebServer и
  fake-архивы; реальная сеть в тестах не нужна.
- План обновляется при изменении объёма работ.

## Testing Strategy

- **Unit**: версии, spec, алиасы дистрибутивов, платформенные значения, фильтры
  Foojay, Maven XML, Gradle JSON, checksums, path list, shell-экранирование.
- **Integration**: полный install-flow с fake HTTP и fake zip/tar.gz; кэш,
  checksum mismatch, отмена, уже установленная версия.
- **TUI**: reducer-тесты без терминала + snapshot-тесты через Lanterna
  `DefaultVirtualTerminal`/`TerminalScreen` для 80×24, 60×20, 120×40, ASCII.
- **Packaging**: распаковка дистрибутива в temp, запуск `bin/sdktui --version`
  с `JAVA_HOME=/nonexistent` и урезанным `PATH`.
- **Manual**: macOS Terminal/iTerm2, Windows Terminal/cmd/PowerShell, Linux,
  tmux/screen, узкие терминалы.

## Solution Overview

### Слои

```text
tui        Lanterna: screen lifecycle, keymap, renderer, theme, overlays
  │
  ├── AppState / Event / Reducer / Effect   (чистая логика, без Spring)
  │
  └── EffectExecutor (virtual threads) ──┐
                                         │
app (Spring)  @ConfigurationProperties, beans, ApplicationRunner, logging
                                         │
core          catalog / install / fetch / archive / store / env / doctor
```

`Reducer` не зависит от Spring, Lanterna и сети. Это позволяет тестировать
навигацию, поиск, подтверждения и прогресс без терминала.

### Spring Boot

- `WebApplicationType.NONE`, banner off.
- `@ConfigurationProperties(prefix = "sdktui")`.
- Бины: `HttpClient`, `ObjectMapper`/`JsonMapper`, `ExecutorService`
  (virtual threads), `Clock`.
- `ApplicationRunner` запускает TUI в главном потоке.
- Логирование только в файл; консольный appender отключён.
- `--version`, `--help`, `--ascii` обрабатываются до старта Spring.
- При выходе: TUI восстанавливает терминал, контекст закрывается, код 0.

### Активация без CLI

1. `default` обновляет `config.json` и `~/.sdktui/current`
   (symlink на Unix, junction на Windows).
2. `doctor`/`shell` генерирует `env.sh`, `env.ps1`, `env.cmd` для новых
   терминалов.
3. `activate-on-exit` пишет `activate.sh`/`activate.ps1`/`activate.cmd`.
   Обёртка `sdktui()` в профиле выполняет бинарник, затем source'ит этот файл.
4. Для Windows опционально — запись пользовательских переменных в
   `HKCU\Environment` с подтверждением.

## Technical Details

### Каталог данных

```text
~/.sdktui/
├── jdks/<distro>-<version>/
├── tools/maven/<version>/
├── tools/gradle/<version>/
├── downloads/
├── cache/
├── logs/sdktui.log
├── current -> jdks/...
├── current-maven -> tools/maven/...
├── current-gradle -> tools/gradle/...
├── config.json
├── global.json
├── toolenv.json
├── shell/env.sh|env.ps1|env.cmd
└── activate.sh|activate.ps1|activate.cmd
```

Метафайл установленной версии — `sdktui.json`. При чтении допускается
совместимый `sdkver.json`.

### Дистрибутив

```text
sdktui-<version>-<os>-<arch>/
├── bin/sdktui
├── bin/sdktui.bat
├── lib/*.jar
├── runtime/            # jlink Java 27
├── shell/
├── legal/
└── README.md
```

Launcher:

```sh
#!/bin/sh
APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
exec "$APP_HOME/runtime/bin/java" \
  --enable-native-access=ALL-UNNAMED \
  -Dfile.encoding=UTF-8 \
  -cp "$APP_HOME/lib/*" \
  dev.sdktui.SdktuiApplication "$@"
```

### Безопасность

- Распаковка: запрет абсолютных путей, `..`, symlink/hardlink за пределы temp,
  лимит размера и количества файлов.
- Загрузка: HTTPS, проверка length, checksum, retry с backoff, отмена,
  удаление `.part` при ошибке.
- Shell-файлы: корректное экранирование, запись с правами 0644, маркеры при
  редактировании профиля, backup.
- Никаких административных прав; на Windows — junction через
  `cmd /c mklink /J`, не симлинк.

## What Goes Where

- **Implementation Steps**: код, тесты, конфигурация, скрипты, документация.
- **Post-Completion**: ручная проверка на трёх ОС, подпись/нотаризация macOS,
  публикация артефактов, проверка на реальных больших JDK-архивах.

## Implementation Steps

### Task 0: Bootstrap Maven-проекта

**Files:**
- Create: `pom.xml`
- Create: `.mvn/wrapper/maven-wrapper.properties`
- Create: `mvnw`, `mvnw.cmd`
- Create: `src/main/java/dev/sdktui/SdktuiApplication.java`
- Create: `src/main/java/dev/sdktui/LaunchOptions.java`
- Create: `src/main/java/dev/sdktui/VersionInfo.java`
- Create: `src/main/java/dev/sdktui/tui/HelloTuiRunner.java`
- Create: `src/main/resources/application.yml`
- Create: `src/main/resources/logback-spring.xml`
- Create: `src/main/resources/META-INF/sdktui.properties`
- Create: `src/test/java/dev/sdktui/LaunchOptionsTest.java`
- Create: `src/test/java/dev/sdktui/VersionInfoTest.java`
- Create: `src/test/java/dev/sdktui/SdktuiApplicationTest.java`
- Create: `.gitignore`
- Create: `README.md`
- Create: `AGENTS.md`
- Create: `THIRD-PARTY.md`

- [ ] создать wrapper Maven 3.9.16 и `pom.xml` с Spring Boot 4.2.x parent;
- [ ] подключить Lanterna 3.1.5, Commons Compress, `spring-boot-starter`, Jackson 3 из BOM;
- [ ] настроить Java 27: enforcer `[27,28)`, `maven.compiler.release=27`, `maven-compiler-plugin`;
- [ ] создать `SdktuiApplication` с `WebApplicationType.NONE`, banner off;
- [ ] настроить `logback-spring.xml` только с файловым appender;
- [ ] добавить `--version`/`--help` до старта Spring;
- [ ] реализовать минимальный Lanterna `HelloTuiRunner` (q — выход);
- [ ] тесты: парсинг флагов, версия, `--version` без Spring-контекста;
- [ ] `./mvnw test` зелёный под JDK 27.

### Task 1: Domain — версии и спецификации

**Files:**
- Create: `src/main/java/dev/sdktui/domain/JavaVersion.java`
- Create: `src/main/java/dev/sdktui/domain/VersionSpec.java`
- Create: `src/main/java/dev/sdktui/domain/DistroAliases.java`
- Create: `src/main/java/dev/sdktui/domain/Platform.java`
- Create: `src/main/java/dev/sdktui/domain/Tool.java`
- Create: `src/main/java/dev/sdktui/domain/ToolRegistry.java`
- Create: `src/test/java/dev/sdktui/domain/JavaVersionTest.java`
- Create: `src/test/java/dev/sdktui/domain/VersionSpecTest.java`
- Create: `src/test/java/dev/sdktui/domain/PlatformTest.java`
- Create: `src/test/java/dev/sdktui/domain/ToolRegistryTest.java`

- [x] `JavaVersion.parse` для `21.0.13.1+2`, `17.0.21+9`, `25-ea+36`, `1.8.0_402`;
- [x] `compareTo`: numeric parts, EA ниже GA, build tie-breaker;
- [x] `matches` по числовому префиксу;
- [x] `VersionSpec.parse` для `temurin@21`, `temurin-21.0.13.1+2`, `21`;
- [x] алиасы дистрибутивов и `APIValue`;
- [x] `Platform` — OS, arch, archive (zip/tar.gz), java executable;
- [x] `Tool`/`ToolRegistry` с платформенными `mvn`/`mvn.cmd`, `gradle`/`gradle.bat`;
- [x] тесты: все формы версий, сравнение, EA/GA, spec, алиасы, платформа, tool registry.

### Task 2: Paths, config, store

**Files:**
- Create: `src/main/java/dev/sdktui/store/Paths.java`
- Create: `src/main/java/dev/sdktui/store/JsonFiles.java`
- Create: `src/main/java/dev/sdktui/store/ConfigStore.java`
- Create: `src/main/java/dev/sdktui/store/Config.java`
- Create: `src/main/java/dev/sdktui/store/JdkStore.java`
- Create: `src/main/java/dev/sdktui/store/ToolStore.java`
- Create: `src/main/java/dev/sdktui/store/InstalledJdk.java`
- Create: `src/main/java/dev/sdktui/store/InstalledTool.java`
- Create: `src/main/java/dev/sdktui/config/SdktuiProperties.java`
- Create: `src/main/java/dev/sdktui/config/AppConfig.java`
- Create: `src/test/java/dev/sdktui/store/PathsTest.java`
- Create: `src/test/java/dev/sdktui/store/JsonFilesTest.java`
- Create: `src/test/java/dev/sdktui/store/ConfigStoreTest.java`
- Create: `src/test/java/dev/sdktui/store/JdkStoreTest.java`
- Create: `src/test/java/dev/sdktui/store/ToolStoreTest.java`
- Create: `src/test/java/dev/sdktui/config/SdktuiPropertiesTest.java`
- Create: `src/test/java/dev/sdktui/config/AppConfigTest.java`

- [x] `Paths` с `SDKTUI_HOME`, ленивым созданием каталогов, всеми подкаталогами;
- [x] `Config` (default, distro, tools) и атомарная запись JSON;
- [x] `JdkStore`: list, find by id/spec, delete, write meta;
- [x] `ToolStore`: list, find, delete, write meta;
- [x] чтение legacy `sdkver.json` как fallback;
- [x] Spring-бины `SdktuiProperties`, `JsonMapper`, `Paths`, `ConfigStore`, `JdkStore`, `ToolStore`;
- [x] тесты: пустой home, отсутствующий meta, сортировка, атомарная запись, невалидный id, Jackson 3, Spring-контекст.

### Task 3: Безопасная распаковка

**Files:**
- Create: `src/main/java/dev/sdktui/archive/ArchiveExtractor.java`
- Create: `src/main/java/dev/sdktui/archive/ArchiveException.java`
- Create: `src/test/java/dev/sdktui/archive/ArchiveExtractorTest.java`

- [x] определить формат по имени/магии;
- [x] zip и tar.gz через Commons Compress;
- [x] запрет `..`, абсолютных путей, выхода symlink/hardlink за temp;
- [x] лимиты: общий размер, число файлов, коэффициент сжатия;
- [x] сохранение executable-бита на Unix и дефолтные права для `bin/`;
- [x] тесты: обычный архив, wrapper-каталог, path traversal, zip bomb, symlink escape/safe symlink;
- [ ] отдельный тест macOS `Contents/Home` — будет покрыт `JdkHomeFinder` в Task 7.

### Task 4: Download и checksums

**Files:**
- Create: `src/main/java/dev/sdktui/fetch/Downloader.java`
- Create: `src/main/java/dev/sdktui/fetch/Checksum.java`
- Create: `src/main/java/dev/sdktui/fetch/ChecksumSpec.java`
- Create: `src/main/java/dev/sdktui/fetch/ChecksumMismatchException.java`
- Create: `src/main/java/dev/sdktui/fetch/SizeMismatchException.java`
- Create: `src/main/java/dev/sdktui/fetch/FetchException.java`
- Create: `src/main/java/dev/sdktui/fetch/DownloadResult.java`
- Create: `src/main/java/dev/sdktui/fetch/ProgressEvent.java`
- Create: `src/main/java/dev/sdktui/fetch/ProgressListener.java`
- Create: `src/main/java/dev/sdktui/fetch/CancellationToken.java`
- Create: `src/test/java/dev/sdktui/fetch/DownloaderTest.java`
- Create: `src/test/java/dev/sdktui/fetch/ChecksumTest.java`

- [x] streaming download в `.part` с `MessageDigest`;
- [x] progress events с throttle;
- [x] retry 3 раза, backoff, отмена;
- [x] проверка content-length, checksum, переименование `.part`;
- [x] определение алгоритма по длине digest/URL;
- [x] тесты: успех, checksum mismatch, size mismatch, отмена, retry 5xx, non-retry 404, SHA-256 по умолчанию.

Кэширование уже скачанных архивов и повторное использование `.part` проверим
в установщиках (Task 7–8), где известен ожидаемый размер и checksum.

### Task 5: Foojay и каталог дистрибутивов

**Files:**
- Create: `src/main/java/dev/sdktui/catalog/JdkCatalog.java`
- Create: `src/main/java/dev/sdktui/catalog/FoojayJdkCatalog.java`
- Create: `src/main/java/dev/sdktui/catalog/JdkPackage.java`
- Create: `src/main/java/dev/sdktui/catalog/JdkLinks.java`
- Create: `src/main/java/dev/sdktui/catalog/JdkDetail.java`
- Create: `src/main/java/dev/sdktui/catalog/Distribution.java`
- Create: `src/main/java/dev/sdktui/catalog/SearchOptions.java`
- Create: `src/main/java/dev/sdktui/catalog/DistroCatalog.java`
- Create: `src/main/java/dev/sdktui/catalog/PackageFilters.java`
- Create: `src/main/java/dev/sdktui/config/CatalogProperties.java`
- Create: `src/main/java/dev/sdktui/fetch/HttpFetcher.java`
- Create: `src/test/java/dev/sdktui/catalog/FoojayJdkCatalogTest.java`
- Create: `src/test/java/dev/sdktui/catalog/DistroCatalogTest.java`
- Create: `src/test/java/dev/sdktui/catalog/PackageFiltersTest.java`
- Create: `src/test/java/dev/sdktui/fetch/HttpFetcherTest.java`
- Create: `src/test/java/dev/sdktui/config/CatalogPropertiesTest.java`

- [x] `search` с OS/arch/archive/version/distro/EA/all;
- [x] клиентская фильтрация OS/arch/libc/status;
- [x] `detail` по id;
- [x] `distributions` + дисковый кэш с TTL и fallback на stale cache;
- [x] `latestPerMajor`, сортировка по версии/дистрибутиву;
- [ ] fallback при `21.0.5`: запрос по major + локальный фильтр — перенесён в Task 7, где живёт `installer.search`;
- [x] тесты: inline JSON-фикстуры, фильтры, latest per major, кэш, ошибки API;
- [x] live-smoke: реальный Foojay вернул `temurin 21.0.13.1+2` для macOS aarch64.

### Task 6: Maven и Gradle каталоги

**Files:**
- Create: `src/main/java/dev/sdktui/catalog/ToolCatalog.java`
- Create: `src/main/java/dev/sdktui/catalog/MavenToolCatalog.java`
- Create: `src/main/java/dev/sdktui/catalog/GradleToolCatalog.java`
- Create: `src/main/java/dev/sdktui/catalog/ToolVersion.java`
- Create: `src/main/java/dev/sdktui/catalog/ToolVersions.java`
- Create: `src/main/java/dev/sdktui/catalog/ToolCatalogRegistry.java`
- Create: `src/test/java/dev/sdktui/catalog/MavenToolCatalogTest.java`
- Create: `src/test/java/dev/sdktui/catalog/GradleToolCatalogTest.java`
- Create: `src/test/java/dev/sdktui/catalog/ToolVersionsTest.java`
- Create: `src/test/java/dev/sdktui/catalog/ToolCatalogRegistryTest.java`

- [x] Maven: `maven-metadata.xml`, URL `.zip`, `.sha512`;
- [x] Gradle: `versions/all`, stable/pre-release, checksum;
- [x] in-memory cache 10 минут;
- [x] resolve exact/prefix версии;
- [x] тесты: парсинг, фильтрация snapshot/nightly/broken, сортировка, pre-release;
- [x] live-smoke: Maven 92 версии, Gradle 537 версий, оба каталога разобраны.

### Task 7: Установка JDK

**Files:**
- Create: `src/main/java/dev/sdktui/install/JdkInstaller.java`
- Create: `src/main/java/dev/sdktui/install/JdkPlan.java`
- Create: `src/main/java/dev/sdktui/install/InstallRequest.java`
- Create: `src/main/java/dev/sdktui/install/InstallException.java`
- Create: `src/main/java/dev/sdktui/install/InstallSupport.java`
- Create: `src/main/java/dev/sdktui/install/ChecksumResolver.java`
- Create: `src/main/java/dev/sdktui/install/JdkHomeFinder.java`
- Create: `src/test/java/dev/sdktui/install/JdkInstallerTest.java`
- Create: `src/test/java/dev/sdktui/install/JdkHomeFinderTest.java`
- Create: `src/test/java/dev/sdktui/install/ChecksumResolverTest.java`
- Create: `src/test/java/dev/sdktui/testsupport/TestArchives.java`

- [x] `plan`: выбрать лучшую сборку, получить detail, вычислить id/dest, cached/installed;
- [x] fallback для полной версии (`21.0.5`): повторный запрос по major + локальный фильтр;
- [x] `execute`: ensure paths, download, verify, extract во временный каталог;
- [x] `findJDKHome` с поддержкой macOS bundle;
- [x] atomic move в `jdks/<id>`, запись `sdktui.json`;
- [x] checksum inline и из `checksum_uri`;
- [x] кэш архива: проверка checksum, перекачивание битого кэша;
- [x] обработка already installed/force, cleanup при ошибке;
- [x] тесты: успех, cached, corrupt cache, checksum mismatch, уже установлен, wrapper-каталог, macOS layout, fallback, makeId.

### Task 8: Установка Maven/Gradle

**Files:**
- Create: `src/main/java/dev/sdktui/install/ToolInstaller.java`
- Create: `src/main/java/dev/sdktui/install/ToolPlan.java`
- Create: `src/main/java/dev/sdktui/install/ToolHomeFinder.java`
- Create: `src/test/java/dev/sdktui/install/ToolInstallerTest.java`
- Create: `src/test/java/dev/sdktui/install/ToolHomeFinderTest.java`

- [x] plan/execute по аналогии с JDK;
- [x] find home по `bin/mvn`/`bin/gradle`, включая base executable для Windows;
- [x] checksum из inline/URL;
- [x] meta `sdktui.json`;
- [x] кэш архива и force-переустановка;
- [x] тесты: успех, кэш, уже установлен, неверный checksum, отсутствующий executable.

### Task 9: Постоянное окружение

**Files:**
- Create: `src/main/java/dev/sdktui/env/GlobalEnv.java`
- Create: `src/main/java/dev/sdktui/env/ToolEnv.java`
- Create: `src/main/java/dev/sdktui/env/PathList.java`
- Create: `src/main/java/dev/sdktui/env/LinkManager.java`
- Create: `src/main/java/dev/sdktui/env/UnixLinkManager.java`
- Create: `src/main/java/dev/sdktui/env/WindowsLinkManager.java`
- Create: `src/main/java/dev/sdktui/env/EnvValue.java`
- Create: `src/main/java/dev/sdktui/env/EnvStore.java`
- Create: `src/main/java/dev/sdktui/env/SystemEnvStore.java`
- Create: `src/main/java/dev/sdktui/env/RegEnvStore.java`
- Create: `src/main/java/dev/sdktui/env/ProcessRunner.java`
- Create: `src/main/java/dev/sdktui/env/SystemProcessRunner.java`
- Create: `src/test/java/dev/sdktui/env/GlobalEnvTest.java`
- Create: `src/test/java/dev/sdktui/env/ToolEnvTest.java`
- Create: `src/test/java/dev/sdktui/env/PathListTest.java`
- Create: `src/test/java/dev/sdktui/env/UnixLinkManagerTest.java`
- Create: `src/test/java/dev/sdktui/env/WindowsLinkManagerTest.java`
- Create: `src/test/java/dev/sdktui/env/RegEnvStoreTest.java`

- [x] Unix: обновление symlink `current`, отказ заменять не-symlink, stale link;
- [x] Windows: junction через `cmd /c mklink /J` и `rmdir`; fallback не делали — при ошибке возвращается IOException;
- [x] `current-maven`, `current-gradle`;
- [x] `global.json`, `toolenv.json` с сохранением/восстановлением Windows env;
- [x] `PathList`: POSIX/Windows, case-insensitive, dedupe, prepend/remove;
- [x] тесты: создание/пересоздание/удаление ссылки, stale link, Windows-пути, `reg`/`mklink` команды.

### Task 10: Shell-интеграция и activate-on-exit

**Files:**
- Create: `src/main/java/dev/sdktui/env/ShellIntegration.java`
- Create: `src/main/java/dev/sdktui/env/Shell.java`
- Create: `src/test/java/dev/sdktui/env/ShellIntegrationTest.java`
- Create: `src/test/java/dev/sdktui/env/ShellTest.java`

- [x] определить shell по `$SHELL`/`PSModulePath`/`COMSPEC`, override `SDKTUI_SHELL`;
- [x] генерировать `env.sh`/`env.ps1`/`env.cmd` из текущих ссылок;
- [x] `activate.sh`/`activate.ps1`/`activate.cmd` для текущего шелла;
- [x] wrapper-функция для sh/PowerShell, source'ит activate после выхода; CMD — через `call activate.cmd`;
- [x] идемпотентная установка блока в `.zshrc`/`.bashrc`/`$PROFILE` с маркерами и backup;
- [x] экранирование путей и кавычек;
- [x] тесты: sh/ps/cmd, повторная установка, отсутствие профиля, пробелы/кавычки в пути;
- [x] live-smoke: `env.sh` в zsh выставил JAVA_HOME/MAVEN_HOME/GRADLE_HOME, wrapper sourced `activate.sh` и удалил его.

### Task 11: Doctor

**Files:**
- Create: `src/main/java/dev/sdktui/doctor/DoctorService.java`
- Create: `src/main/java/dev/sdktui/doctor/DoctorReport.java`
- Create: `src/test/java/dev/sdktui/doctor/DoctorServiceTest.java`

- [x] собрать: home, runtime version, shell, default JDK/tool, current links, external JAVA_HOME/java;
- [x] предупреждения: нет shell-интеграции, default не установлен, stale link, внешний JDK;
- [x] определить `java` на PATH без запуска пользовательских команд (сканирование PATH);
- [ ] действия: установить интеграцию, пересоздать ссылку, очистить default — будут в TUI Task 13–14;
- [x] тесты: чистое окружение, внешний JDK, битый default, отсутствующая ссылка, отсутствующий tool default.

### Task 12: TUI state model и reducer

**Files:**
- Create: `src/main/java/dev/sdktui/tui/AppState.java`
- Create: `src/main/java/dev/sdktui/tui/JdkState.java`
- Create: `src/main/java/dev/sdktui/tui/ToolState.java`
- Create: `src/main/java/dev/sdktui/tui/DoctorState.java`
- Create: `src/main/java/dev/sdktui/tui/Tab.java`
- Create: `src/main/java/dev/sdktui/tui/Overlay.java`
- Create: `src/main/java/dev/sdktui/tui/ProgressState.java`
- Create: `src/main/java/dev/sdktui/tui/ConfirmState.java`
- Create: `src/main/java/dev/sdktui/tui/Event.java`
- Create: `src/main/java/dev/sdktui/tui/Effect.java`
- Create: `src/main/java/dev/sdktui/tui/Reducer.java`
- Create: `src/main/java/dev/sdktui/tui/Transition.java`
- Create: `src/test/java/dev/sdktui/tui/ReducerTest.java`

- [x] immutable `AppState`: tabs, panes, selection, loading flags, overlay, status, progress;
- [x] `Event`: key, background result, progress; resize/tick добавим в Task 13 вместе с Lanterna lifecycle;
- [x] `Effect`: load installed, search, install, default, delete, catalog, doctor, activate, quit;
- [x] reducer: Tab/Shift+Tab, 1–4, Left/Right, Up/Down, j/k, PgUp/PgDn, g/G;
- [x] reducer: `/`, Enter, Esc, i, d, u, c, r, p, a, e, v, D, A, ?, q, Ctrl+C;
- [x] reducer: confirm/help/progress/distro overlays;
- [x] тесты: навигация, поиск, установка, отмена, подтверждение, смена вкладки, активация, события загрузки.

### Task 13: Lanterna renderer, keymap, lifecycle

**Files:**
- Create: `src/main/java/dev/sdktui/tui/TuiRunner.java`
- Create: `src/main/java/dev/sdktui/tui/TuiUnavailableException.java`
- Create: `src/main/java/dev/sdktui/tui/Keymap.java`
- Create: `src/main/java/dev/sdktui/tui/Renderer.java`
- Create: `src/main/java/dev/sdktui/tui/EffectExecutor.java`
- Create: `src/test/java/dev/sdktui/tui/KeymapTest.java`
- Create: `src/test/java/dev/sdktui/tui/RendererTest.java`
- Create: `src/test/java/dev/sdktui/tui/EffectExecutorTest.java`

- [x] Lanterna screen lifecycle: alternate screen, raw mode, restore on normal exit;
- [x] header/tabs, two panes, footer/status, overlays, progress bar, distro picker;
- [x] responsive layout: `width < 80` — stacked panes;
- [x] theme: Unicode и ASCII (внутри `Renderer`, отдельные Theme-классы не понадобились);
- [x] keymap: Lanterna `KeyStroke` → `Event`;
- [x] EffectExecutor на virtual threads + thread-safe очередь результатов; загрузки параллельны, установки сериализованы;
- [x] snapshot-тесты через `DefaultVirtualTerminal`: 100×30, 60×20, ASCII, overlays;
- [ ] отдельный тест восстановления терминала после исключения — ручная проверка, нормальный путь покрыт try/finally.

### Task 14: Spring wiring, lifecycle, CLI-флаги

**Files:**
- Modify: `src/main/java/dev/sdktui/SdktuiApplication.java`
- Create: `src/main/java/dev/sdktui/config/SdktuiProperties.java`
- Create: `src/main/java/dev/sdktui/config/AppConfig.java`
- Create: `src/test/java/dev/sdktui/SdktuiApplicationTest.java`

- [x] `@ConfigurationProperties`: home, base URLs, timeouts, ascii, user agent;
- [x] бины HttpClient, JsonMapper, ExecutorService, Clock;
- [x] `ApplicationRunner` запускает TUI после старта контекста;
- [x] graceful shutdown: TUI close → context close → exit code;
- [x] `--version`, `--help`, `--ascii`, `--home` до Spring;
- [x] если нет TTY — понятная ошибка в stderr, код 2;
- [x] тесты: контекст, флаги, определение TUI-unavailable cause; полный no-TTY/shutdown — в ручном smoke.

### Task 15: Интеграционные сценарии

**Files:**
- Covered by: `JdkInstallerTest`, `ToolInstallerTest`, `EffectExecutorTest`,
  `DownloaderTest`, `ArchiveExtractorTest`, `GlobalEnvTest`, `ToolEnvTest`.

- [x] fake HTTP-сервер (`com.sun.net.httpserver`) отдаёт архивы, checksum и ошибки;
- [x] полный flow: plan → download → verify → extract → install → list;
- [x] default: config + current link (EffectExecutor + GlobalEnv);
- [x] uninstall: удаление default и ссылки (EffectExecutorTest);
- [x] Maven install flow (ToolInstallerTest);
- [x] отмена и checksum mismatch не оставляют `.part`/destination;
- [ ] прогон на реальном Windows/Linux CI — workflow добавлен, первый запуск будет в CI.

### Task 16: Упаковка jlink и дистрибутив

**Files:**
- Create: `src/dist/bin/sdktui`
- Create: `src/dist/bin/sdktui.bat`
- Create: `src/assembly/dist.xml`
- Create: `scripts/build.sh`, `scripts/build.ps1`
- Create: `scripts/jlink.sh`
- Create: `scripts/smoke-test-dist.sh`, `scripts/smoke-test-dist.ps1`
- Modify: `pom.xml`
- Create: `docs/adr/0002-jlink-distribution.md`

- [x] jlink из JDK 27 (`${jlink.executable}`, Windows-профиль);
- [x] модули включают `java.desktop`, `jdk.unsupported`, `jdk.crypto.ec`, `jdk.zipfs`, `jdk.localedata`;
- [x] `--strip-debug --no-header-files --no-man-pages --compress=zip-6`;
- [x] копирование dependencies/runtime/legal в `lib/` и `runtime/` (без Gradle installDist);
- [x] zip/tar.gz `sdktui-<version>-dist`; release workflow переименовывает в `sdktui-<version>-<os>-<arch>`;
- [x] launcher использует `runtime/bin/java`, `--enable-native-access=ALL-UNNAMED`;
- [x] smoke-тест: `JAVA_HOME` unset, минимальный `PATH`, `bin/sdktui --version`;
- [x] проверено, что `java.version` = 27.

### Task 17: CI, документация, релиз

**Files:**
- Create: `.github/workflows/ci.yml`
- Create: `.github/workflows/release.yml`
- Modify: `README.md`
- Create: `THIRD-PARTY.md`
- Create: `docs/adr/0001-tui-library.md`
- Create: `docs/adr/0003-shell-activation.md`
- Modify: `AGENTS.md`
- Create: `scripts/install.sh`, `scripts/install.ps1`

- [x] CI-матрица macOS/Linux/Windows, Temurin 27, `./mvnw test` и `-Pdist verify`;
- [x] упаковка на теге, artifacts + SHA-256;
- [ ] dependency verification / lockfile / SBOM (CycloneDX) — следующий шаг;
- [x] README: установка, shell-интеграция, клавиши, каталог данных, ограничения;
- [x] `THIRD-PARTY.md`: Spring Boot, Lanterna, Temurin, Commons Compress, Jackson, SLF4J/Logback;
- [x] ADR по TUI, дистрибутиву и активации;
- [x] `AGENTS.md` с обязательным циклом: версия → test → commit → dist → smoke;
- [x] локальный тег `v0.10.0`; артефакты проверены локально на macOS, CI проверит остальные ОС.

### Task 18: Финальная проверка

- [x] все требования Overview реализованы;
- [x] `./mvnw test` зелёный;
- [x] `./mvnw -Pdist verify` собирает дистрибутив;
- [x] smoke-тест дистрибутива проходит без системной Java;
- [x] TUI snapshot-тесты проходят в ASCII и Unicode;
- [x] README и AGENTS.md актуальны;
- [ ] план перемещён в `docs/plans/completed/` — оставлен открытым из-за SBOM/CI-проверки на Windows/Linux.

## Post-Completion

**Manual verification:**
- запуск на macOS (Terminal, iTerm2), Windows (Terminal, cmd, PowerShell), Linux;
- проверка узкого терминала 60×20 и tmux/screen;
- установка реального JDK Temurin 27, Maven и Gradle;
- проверка активации в текущем шелле через wrapper;
- проверка восстановления терминала при Ctrl+C и ошибке.

**External system updates:**
- подпись и нотаризация macOS (если нужен .dmg/.pkg);
- публикация артефактов и checksums;
- проверка лицензионных уведомлений для Temurin и Lanterna;
- решение о поддержке полного JDK вместо jlink-runtime, если появится такое требование.
