package dev.sdktui;

import java.nio.file.Path;

/**
 * Options accepted by the sdktui launcher. There are deliberately no
 * subcommands: the application always starts the TUI unless --version or
 * --help is requested.
 */
public record LaunchOptions(boolean help, boolean version, boolean ascii, Path home) {

    public static LaunchOptions parse(String[] args) {
        boolean help = false;
        boolean version = false;
        boolean ascii = false;
        Path home = null;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--help", "-h" -> help = true;
                case "--version", "-V" -> version = true;
                case "--ascii" -> ascii = true;
                case "--home" -> {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("--home requires a directory");
                    }
                    home = Path.of(args[++i]);
                }
                default -> {
                    if (arg.startsWith("--home=")) {
                        String value = arg.substring("--home=".length());
                        if (value.isEmpty()) {
                            throw new IllegalArgumentException("--home requires a directory");
                        }
                        home = Path.of(value);
                    } else {
                        throw new IllegalArgumentException("unknown option: " + arg);
                    }
                }
            }
        }

        return new LaunchOptions(help, version, ascii, home);
    }

    public static String helpText() {
        return """
                sdktui - TUI manager for JDK, Maven and Gradle versions.

                Usage:
                  sdktui [--version] [--help] [--ascii] [--home <dir>]

                Options:
                  --version   print the sdktui version and bundled Java runtime
                  --help      show this help
                  --ascii     use ASCII borders instead of Unicode
                  --home      override the data directory (default: ~/.sdktui)
                """;
    }
}
