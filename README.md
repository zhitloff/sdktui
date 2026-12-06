# sdktui

TUI-менеджер версий **JDK, Apache Maven и Gradle**. Единственный режим работы —
полноэкранный терминальный интерфейс; CLI-команд установки и переключения версий
нет.

Проект находится в стадии M0: собран каркас на Java 27 + Spring Boot 4.2 и
проверена работа Lanterna и jlink-runtime.

## Требования для сборки

- JDK 27 (Temurin 27 или другой JDK 27).
- Maven Wrapper входит в проект; отдельная установка Maven не нужна.

`scripts/build.sh` попробует найти JDK 27 в `JAVA_HOME`, `~/.sdkman` или
`/Library/Java/JavaVirtualMachines`.

## Сборка

```bash
./scripts/build.sh test
./scripts/build.sh -Pdist verify
```

Дистрибутив появится в `target/sdktui-<version>-dist.zip` и
`target/sdktui-<version>-dist.tar.gz`.

## Запуск

```bash
./scripts/build.sh -q spring-boot:run
```

или из собранного дистрибутива:

```bash
unzip target/sdktui-<version>-dist.zip -d /tmp/sdktui
/tmp/sdktui/sdktui-<version>/bin/sdktui
```

`--version` и `--help` работают без запуска TUI. В M0 экран приветствия
закрывается по `q` или `Esc`.

## Лицензии

См. `THIRD-PARTY.md`. Lanterna распространяется по LGPL-3.0 и поставляется
отдельным jar.
