package dev.sdktui.tui;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.shell.jline.tui.component.message.ShellMessageBuilder;
import org.springframework.shell.jline.tui.component.view.TerminalUI;
import org.springframework.shell.jline.tui.component.view.TerminalUIBuilder;
import org.springframework.shell.jline.tui.component.view.control.AppView;
import org.springframework.shell.jline.tui.component.view.control.BoxView;
import org.springframework.shell.jline.tui.component.view.control.GridView;
import org.springframework.shell.jline.tui.component.view.control.ListView;
import org.springframework.shell.jline.tui.component.view.control.StatusBarView;
import org.springframework.shell.jline.tui.component.view.control.StatusBarView.StatusItem;
import org.springframework.shell.jline.tui.component.view.event.KeyEvent.Key;

import dev.sdktui.VersionInfo;
import dev.sdktui.catalog.JdkCatalog;
import dev.sdktui.catalog.JdkPackage;
import dev.sdktui.catalog.PackageFilters;
import dev.sdktui.catalog.SearchOptions;
import dev.sdktui.store.Config;
import dev.sdktui.store.ConfigStore;
import dev.sdktui.store.InstalledJdk;
import dev.sdktui.store.JdkStore;

/** Simple Spring Shell Terminal UI proof of concept. */
public final class TuiRunner implements ApplicationRunner {

    private final ObjectProvider<TerminalUIBuilder> builders;
    private final JdkStore jdks;
    private final ConfigStore configs;
    private final JdkCatalog catalog;

    public TuiRunner(
            ObjectProvider<TerminalUIBuilder> builders,
            JdkStore jdks,
            ConfigStore configs,
            JdkCatalog catalog) {
        this.builders = builders;
        this.jdks = jdks;
        this.configs = configs;
        this.catalog = catalog;
    }

    @Override
    public void run(ApplicationArguments args) {
        TerminalUIBuilder builder = builders.getIfAvailable();
        if (builder == null) {
            throw new TuiUnavailableException("Spring Shell TUI is not available", null);
        }

        List<InstalledJdk> installed = jdks.list();
        Config config = configs.load();
        List<String> installedItems = installed.stream()
                .map(jdk -> label(jdk, config.defaultJdk()))
                .toList();
        List<String> availableItems = loadAvailable();

        ListView<String> installedView = new ListView<>();
        installedView.setShowBorder(true);
        installedView.setTitle("Installed " + installed.size());
        installedView.setBorderPadding(0, 0, 1, 1);
        installedView.setItems(installedItems);

        ListView<String> availableView = new ListView<>();
        availableView.setShowBorder(true);
        availableView.setTitle("Available " + availableItems.size());
        availableView.setBorderPadding(0, 0, 1, 1);
        availableView.setItems(availableItems);

        GridView main = new GridView();
        main.setColumnSize(0, 0);
        main.setRowSize(0);
        main.addItem(installedView, 0, 0, 1, 1, 0, 0);
        main.addItem(availableView, 0, 1, 1, 1, 0, 0);

        BoxView menu = new BoxView();
        menu.setDrawFunction((screen, rect) -> {
            screen.writerBuilder().build().text(
                    " sdktui " + VersionInfo.version() + "    JDKs    Maven    Gradle    Doctor",
                    rect.x(), rect.y());
            return rect;
        });

        StatusBarView status = new StatusBarView(List.of(
                StatusItem.of(installed.size() + " installed"),
                StatusItem.of(availableItems.size() + " available"),
                new StatusItem("Tab focus   Up/Down move   q quit", null, null, false, 0)));

        AppView app = new AppView(main, menu, status);
        TerminalUI ui = builder.build();
        ui.configure(app);
        ui.setRoot(app, true);
        ui.setFocus(installedView);
        ui.getEventLoop().keyEvents().subscribe(event -> {
            if (event.getPlainKey() == Key.q) {
                ui.getEventLoop().dispatch(ShellMessageBuilder.ofInterrupt());
            }
        });
        ui.run();
    }

    private List<String> loadAvailable() {
        try {
            List<JdkPackage> packages = PackageFilters.latestPerMajor(
                    catalog.search(SearchOptions.defaults()));
            return packages.stream()
                    .sorted(Comparator.comparingInt(JdkPackage::major).reversed())
                    .limit(30)
                    .map(TuiRunner::packageLabel)
                    .toList();
        } catch (Exception e) {
            String message = e.getMessage() == null || e.getMessage().isBlank()
                    ? e.getClass().getSimpleName()
                    : e.getMessage();
            return List.of("Catalog unavailable: " + message);
        }
    }

    private static String label(InstalledJdk jdk, String defaultJdk) {
        String label = jdk.distro() + " " + jdk.javaVersion();
        if (jdk.id().equals(defaultJdk)) {
            label += " [default]";
        }
        return label;
    }

    private static String packageLabel(JdkPackage pkg) {
        String label = pkg.distribution() + " " + pkg.javaVersion();
        long size = pkg.sizeOrZero();
        if (size > 0) {
            label += String.format(Locale.ROOT, "  %.1f MiB", size / 1024.0 / 1024.0);
        }
        return label;
    }
}
