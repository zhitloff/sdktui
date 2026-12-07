package dev.sdktui;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import dev.sdktui.tui.TuiUnavailableException;

@SpringBootApplication
public class SdktuiApplication {

    public static void main(String[] args) {
        int code = run(args, System.out, System.err);
        if (code != 0) {
            System.exit(code);
        }
    }

    public static int run(String[] args, PrintStream out, PrintStream err) {
        LaunchOptions options;
        try {
            options = LaunchOptions.parse(args);
        } catch (IllegalArgumentException e) {
            err.println("sdktui: " + e.getMessage());
            err.println("Try 'sdktui --help'.");
            return 2;
        }

        if (options.help()) {
            out.print(LaunchOptions.helpText());
            return 0;
        }
        if (options.version()) {
            out.println(VersionInfo.versionLine());
            return 0;
        }

        List<String> springArgs = new ArrayList<>();
        if (options.ascii()) {
            springArgs.add("--sdktui.ascii=true");
        }
        if (options.home() != null) {
            springArgs.add("--sdktui.home=" + options.home());
        }

        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(SdktuiApplication.class)
                .web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF)
                .run(springArgs.toArray(String[]::new))) {
            return 0;
        } catch (Exception e) {
            Throwable unavailable = findCause(e, TuiUnavailableException.class);
            if (unavailable != null) {
                err.println("sdktui: sdktui requires an interactive terminal");
                Throwable cause = unavailable.getCause();
                if (cause != null && cause.getMessage() != null && !cause.getMessage().isBlank()) {
                    err.println("sdktui: " + cause.getMessage());
                }
                return 2;
            }
            err.println("sdktui: failed to start: " + e.getMessage());
            return 1;
        }
    }

    static boolean hasCause(Throwable error, Class<? extends Throwable> type) {
        return findCause(error, type) != null;
    }

    static Throwable findCause(Throwable error, Class<? extends Throwable> type) {
        Throwable current = error;
        while (current != null) {
            if (type.isInstance(current)) {
                return current;
            }
            current = current.getCause();
        }
        return null;
    }
}
