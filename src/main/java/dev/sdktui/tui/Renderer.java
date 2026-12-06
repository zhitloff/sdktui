package dev.sdktui.tui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.googlecode.lanterna.SGR;
import com.googlecode.lanterna.TerminalPosition;
import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.TextColor;
import com.googlecode.lanterna.graphics.TextGraphics;
import com.googlecode.lanterna.screen.Screen;

import dev.sdktui.catalog.Distribution;
import dev.sdktui.catalog.JdkPackage;
import dev.sdktui.catalog.ToolVersion;
import dev.sdktui.store.InstalledJdk;
import dev.sdktui.store.InstalledTool;

/** Draws an {@link AppState} on a Lanterna screen. */
public final class Renderer {

    private final boolean ascii;

    public Renderer(boolean ascii) {
        this.ascii = ascii;
    }

    public void render(Screen screen, AppState state) throws IOException {
        TerminalSize size = screen.getTerminalSize();
        int width = Math.max(20, size.getColumns());
        int height = Math.max(8, size.getRows());
        TextGraphics graphics = screen.newTextGraphics();
        graphics.setBackgroundColor(TextColor.ANSI.DEFAULT);
        graphics.setForegroundColor(TextColor.ANSI.DEFAULT);
        graphics.fill(' ');

        drawHeader(graphics, state, width);
        if (state.overlay() == Overlay.NONE) {
            drawBody(graphics, state, width, height);
        } else {
            drawBody(graphics, state, width, height);
            drawOverlay(graphics, state, width, height);
        }
        drawFooter(graphics, state, width, height);
        screen.refresh();
    }

    private void drawHeader(TextGraphics graphics, AppState state, int width) {
        graphics.setForegroundColor(TextColor.ANSI.CYAN);
        graphics.putString(0, 0, truncate("sdktui " + dev.sdktui.VersionInfo.version(), width), SGR.BOLD);
        int x = Math.min(width, 18);
        for (Tab tab : Tab.values()) {
            if (x >= width) {
                break;
            }
            String label = " " + tab.title() + " ";
            if (tab == state.tab()) {
                graphics.setForegroundColor(TextColor.ANSI.BLACK);
                graphics.setBackgroundColor(TextColor.ANSI.CYAN);
                graphics.putString(x, 0, truncate(label, width - x), SGR.BOLD);
                graphics.setBackgroundColor(TextColor.ANSI.DEFAULT);
                graphics.setForegroundColor(TextColor.ANSI.CYAN);
            } else {
                graphics.setForegroundColor(TextColor.ANSI.DEFAULT);
                graphics.putString(x, 0, truncate(label, width - x));
            }
            x += label.length();
        }
        graphics.setForegroundColor(TextColor.ANSI.DEFAULT);
    }

    private void drawBody(TextGraphics graphics, AppState state, int width, int height) {
        int top = 2;
        int bodyHeight = Math.max(4, height - 4);
        switch (state.tab()) {
            case JDK -> drawJdk(graphics, state, width, top, bodyHeight);
            case MAVEN, GRADLE -> drawTool(graphics, state, width, top, bodyHeight);
            case DOCTOR -> drawDoctor(graphics, state, width, top, bodyHeight);
        }
    }

    private void drawJdk(TextGraphics graphics, AppState state, int width, int top, int height) {
        JdkState jdk = state.jdk();
        String installedTitle = "Installed (" + jdk.installed().size() + ")"
                + (jdk.loadingInstalled() ? " loading..." : "");
        String remoteTitle = "Available (" + jdk.remote().size() + ")"
                + (jdk.distro().isBlank() ? "" : " [" + jdk.distro() + "]")
                + (jdk.showAll() ? " [all]" : "")
                + (jdk.showEa() ? " [EA]" : "")
                + (jdk.loadingRemote() ? " loading..." : "");

        List<String> installed = jdkInstalledRows(state);
        List<String> remote = jdkRemoteRows(state);
        drawPanes(graphics, state, width, top, height,
                installedTitle, installed, jdk.selectedInstalled(),
                remoteTitle, remote, jdk.selectedRemote(),
                "No JDKs installed.", "No builds loaded. Press / to search.");
    }

    private void drawTool(TextGraphics graphics, AppState state, int width, int top, int height) {
        ToolState tool = state.tool(state.tab());
        String installedTitle = "Installed " + state.tab().title() + " (" + tool.installed().size() + ")"
                + (tool.loadingInstalled() ? " loading..." : "");
        String remoteTitle = "Available " + state.tab().title() + " (" + tool.visibleRemote().size() + ")"
                + (tool.showPre() ? " [pre]" : "")
                + (tool.loadingRemote() ? " loading..." : "");

        drawPanes(graphics, state, width, top, height,
                installedTitle, toolInstalledRows(state),
                tool.selectedInstalled(),
                remoteTitle, toolRemoteRows(state),
                tool.selectedRemote(),
                "No versions installed.", "No versions loaded. Press r to refresh.");
    }

    private void drawDoctor(TextGraphics graphics, AppState state, int width, int top, int height) {
        List<String> rows = state.doctor().rows();
        String title = "Diagnostics" + (state.doctor().loading() ? " loading..." : "");
        drawPane(graphics, 0, top, width, height, title, rows,
                state.doctor().selected(), true,
                "No diagnostics available. Press r to refresh.");
    }

    private void drawPanes(
            TextGraphics graphics,
            AppState state,
            int width,
            int top,
            int height,
            String leftTitle,
            List<String> leftRows,
            int leftSelected,
            String rightTitle,
            List<String> rightRows,
            int rightSelected,
            String leftEmpty,
            String rightEmpty) {
        boolean stacked = width < 80;
        if (stacked) {
            int leftHeight = Math.max(4, height / 2);
            int rightHeight = Math.max(4, height - leftHeight - 1);
            drawPane(graphics, 0, top, width, leftHeight, leftTitle, leftRows,
                    leftSelected, state.focus() == 0, leftEmpty);
            drawPane(graphics, 0, top + leftHeight + 1, width, rightHeight, rightTitle, rightRows,
                    rightSelected, state.focus() == 1, rightEmpty);
        } else {
            int leftWidth = width / 2;
            int rightWidth = width - leftWidth;
            drawPane(graphics, 0, top, leftWidth, height, leftTitle, leftRows,
                    leftSelected, state.focus() == 0, leftEmpty);
            drawPane(graphics, leftWidth, top, rightWidth, height, rightTitle, rightRows,
                    rightSelected, state.focus() == 1, rightEmpty);
        }
    }

    private void drawPane(
            TextGraphics graphics,
            int x,
            int y,
            int width,
            int height,
            String title,
            List<String> rows,
            int selected,
            boolean focused,
            String empty) {
        if (width < 4 || height < 4) {
            return;
        }
        graphics.setBackgroundColor(TextColor.ANSI.DEFAULT);
        graphics.setForegroundColor(focused ? TextColor.ANSI.CYAN : TextColor.ANSI.BLUE);
        graphics.fillRectangle(new TerminalPosition(x, y), new TerminalSize(width, height), ' ');
        graphics.drawRectangle(new TerminalPosition(x, y), new TerminalSize(width, height),
                ascii ? '+' : '─');
        graphics.setForegroundColor(focused ? TextColor.ANSI.CYAN : TextColor.ANSI.DEFAULT);
        graphics.putString(x + 2, y, truncate(title, Math.max(1, width - 4)), SGR.BOLD);

        int visible = height - 2;
        int start = scrollStart(selected, rows.size(), visible);
        if (rows.isEmpty()) {
            graphics.setForegroundColor(TextColor.ANSI.DEFAULT);
            graphics.putString(x + 1, y + 1, padRight(truncate(empty, width - 2), width - 2));
        } else {
            int end = Math.min(rows.size(), start + visible);
            for (int i = start; i < end; i++) {
                String text = padRight(truncate(rows.get(i), width - 2), width - 2);
                int line = y + 1 + (i - start);
                if (i == selected) {
                    graphics.setBackgroundColor(TextColor.ANSI.CYAN);
                    graphics.setForegroundColor(TextColor.ANSI.BLACK);
                    graphics.putString(x + 1, line, text, SGR.BOLD);
                    graphics.setBackgroundColor(TextColor.ANSI.DEFAULT);
                } else {
                    graphics.setForegroundColor(TextColor.ANSI.DEFAULT);
                    graphics.putString(x + 1, line, text);
                }
            }
        }
        graphics.setForegroundColor(TextColor.ANSI.DEFAULT);
    }

    private static int scrollStart(int selected, int size, int visible) {
        if (size <= 0 || visible <= 0) {
            return 0;
        }
        int start = 0;
        if (selected >= visible) {
            start = selected - visible + 1;
        }
        return Math.max(0, Math.min(start, size - visible));
    }

    private List<String> jdkInstalledRows(AppState state) {
        List<String> rows = new ArrayList<>();
        for (InstalledJdk jdk : state.jdk().installed()) {
            List<String> tags = new ArrayList<>();
            if (state.defaultJdk() != null && state.defaultJdk().equalsIgnoreCase(jdk.id())) {
                tags.add("default");
            }
            rows.add(jdk.id() + tagSuffix(tags));
        }
        return rows;
    }

    private List<String> jdkRemoteRows(AppState state) {
        Set<String> installed = new HashSet<>();
        for (InstalledJdk jdk : state.jdk().installed()) {
            installed.add(jdk.id().toLowerCase(Locale.ROOT));
        }
        List<String> rows = new ArrayList<>();
        for (JdkPackage pkg : state.jdk().remote()) {
            List<String> tags = new ArrayList<>();
            if ("lts".equalsIgnoreCase(pkg.termOfSupport())) {
                tags.add("LTS");
            }
            if (pkg.releaseStatus() != null && !pkg.releaseStatus().equalsIgnoreCase("ga")) {
                tags.add(pkg.releaseStatus().toUpperCase(Locale.ROOT));
            }
            if (installed.contains(dev.sdktui.install.JdkInstaller.makeId(
                    pkg.distribution(), pkg.javaVersion()).toLowerCase(Locale.ROOT))) {
                tags.add("installed");
            }
            String row = pkg.distribution() + " " + pkg.javaVersion() + tagSuffix(tags);
            if (pkg.sizeOrZero() > 0) {
                row += " " + formatBytes(pkg.sizeOrZero());
            }
            rows.add(row);
        }
        return rows;
    }

    private List<String> toolInstalledRows(AppState state) {
        List<String> rows = new ArrayList<>();
        String defaultVersion = state.defaultTools().get(state.tab().toolId());
        for (InstalledTool tool : state.tool(state.tab()).installed()) {
            List<String> tags = new ArrayList<>();
            if (defaultVersion != null && defaultVersion.equalsIgnoreCase(tool.version())) {
                tags.add("default");
            }
            rows.add(tool.version() + tagSuffix(tags));
        }
        return rows;
    }

    private List<String> toolRemoteRows(AppState state) {
        ToolState tool = state.tool(state.tab());
        Set<String> installed = new HashSet<>();
        for (InstalledTool item : tool.installed()) {
            installed.add(item.version().toLowerCase(Locale.ROOT));
        }
        List<String> rows = new ArrayList<>();
        for (ToolVersion version : tool.visibleRemote()) {
            List<String> tags = new ArrayList<>();
            if (!version.stable()) {
                tags.add(version.channel());
            }
            if (installed.contains(String.valueOf(version.version()).toLowerCase(Locale.ROOT))) {
                tags.add("installed");
            }
            rows.add(version.version() + tagSuffix(tags));
        }
        return rows;
    }

    private static String tagSuffix(List<String> tags) {
        return tags.isEmpty() ? "" : "  [" + String.join(", ", tags) + "]";
    }

    private void drawFooter(TextGraphics graphics, AppState state, int width, int height) {
        String status = state.status() == null || state.status().isBlank()
                ? "Ready"
                : state.status();
        graphics.setForegroundColor(state.statusError()
                ? TextColor.ANSI.RED
                : TextColor.ANSI.DEFAULT);
        graphics.putString(0, Math.max(0, height - 2), truncate(status, width));

        graphics.setForegroundColor(TextColor.ANSI.DEFAULT);
        String hint = editing(state)
                ? "Search: " + editValue(state) + "_   Enter apply   Esc cancel   Ctrl+U clear"
                : keyHints(state);
        graphics.putString(0, Math.max(0, height - 1), truncate(hint, width));
    }

    private String keyHints(AppState state) {
        return switch (state.tab()) {
            case JDK -> "Tab section  Left/Right pane  Up/Down move  / search  D distro  i install  d default  u uninstall  c clear  r refresh  ? help  q quit";
            case MAVEN, GRADLE -> "Tab section  Left/Right pane  Up/Down move  / filter  p pre-release  i install  d default  u uninstall  c clear  r refresh  ? help  q quit";
            case DOCTOR -> "Tab section  r refresh  v external paths  ? help  q quit";
        };
    }

    private static boolean editing(AppState state) {
        return switch (state.tab()) {
            case JDK -> state.jdk().editing();
            case MAVEN -> state.maven().editing();
            case GRADLE -> state.gradle().editing();
            case DOCTOR -> false;
        };
    }

    private static String editValue(AppState state) {
        return switch (state.tab()) {
            case JDK -> state.jdk().input();
            case MAVEN -> state.maven().input();
            case GRADLE -> state.gradle().input();
            case DOCTOR -> "";
        };
    }

    private void drawOverlay(TextGraphics graphics, AppState state, int width, int height) {
        List<String> lines;
        String title;
        boolean danger = false;
        switch (state.overlay()) {
            case HELP -> {
                title = "sdktui TUI";
                lines = helpLines();
            }
            case CONFIRM -> {
                ConfirmState confirm = state.confirm();
                title = confirm == null ? "Confirm" : confirm.title();
                lines = confirm == null ? List.of() : confirmLines(confirm);
                danger = confirm != null && confirm.danger();
            }
            case PROGRESS -> {
                ProgressState progress = state.progress();
                title = progress == null ? "Working" : progress.title();
                lines = progressLines(progress);
            }
            case DISTRO -> {
                title = "JDK distribution";
                lines = distroLines(state);
            }
            default -> {
                return;
            }
        }
        drawBox(graphics, width, height, title, lines, danger);
    }

    private List<String> helpLines() {
        return List.of(
                "Tab / Shift+Tab   switch section",
                "1 2 3 4           JDKs, Maven, Gradle, Doctor",
                "Left/Right        switch pane",
                "Up/Down           move selection",
                "g / G             first / last",
                "/                 search or filter",
                "Enter             apply search, install or default",
                "i                 install selected build",
                "d                 set selected version as default",
                "u                 uninstall selected version",
                "c                 clear default",
                "r                 refresh",
                "p                 show/hide pre-releases",
                "D                 choose JDK distribution",
                "a                 show all JDK builds",
                "e                 include JDK early-access builds",
                "A                 activate in shell after exit",
                "v                 show external paths in Doctor",
                "?                 close help",
                "q                 quit");
    }

    private List<String> confirmLines(ConfirmState confirm) {
        List<String> lines = new ArrayList<>();
        lines.add(confirm.body());
        lines.add("");
        lines.add("[y] confirm    [n] cancel");
        return lines;
    }

    private List<String> progressLines(ProgressState progress) {
        if (progress == null) {
            return List.of();
        }
        List<String> lines = new ArrayList<>();
        if (progress.message() != null && !progress.message().isBlank()) {
            lines.add(progress.message());
        }
        if (progress.total() > 0) {
            double percent = Math.min(100.0, progress.done() * 100.0 / progress.total());
            lines.add(progressBar(progress.done(), progress.total(), 32)
                    + String.format(Locale.ROOT, " %5.1f%%  %s / %s",
                    percent,
                    formatBytes(progress.done()),
                    formatBytes(progress.total())));
        } else {
            lines.add(progressBar(0, 0, 32));
        }
        if (progress.phase() != null && !progress.phase().isBlank()) {
            lines.add("Phase: " + progress.phase());
        }
        if (progress.cancellable()) {
            lines.add("");
            lines.add("Esc cancel");
        }
        return lines;
    }

    private List<String> distroLines(AppState state) {
        JdkState jdk = state.jdk();
        if (jdk.distributions().isEmpty()) {
            return List.of(jdk.distroLoading() ? "Loading distributions..." : "No distributions loaded.");
        }
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < jdk.distributions().size(); i++) {
            Distribution distribution = jdk.distributions().get(i);
            String prefix = i == jdk.distroCursor() ? "> " : "  ";
            lines.add(prefix + distribution.name() + " (" + distribution.apiParameter() + ")");
        }
        lines.add("");
        lines.add("Enter select   Esc cancel");
        return lines;
    }

    private void drawBox(
            TextGraphics graphics,
            int width,
            int height,
            String title,
            List<String> lines,
            boolean danger) {
        int maxLine = lines.stream().mapToInt(String::length).max().orElse(0);
        int boxWidth = Math.min(Math.max(30, maxLine + 4), Math.max(20, width - 4));
        int boxHeight = Math.min(lines.size() + 3, Math.max(6, height - 4));
        int x = Math.max(0, (width - boxWidth) / 2);
        int y = Math.max(0, (height - boxHeight) / 2);

        graphics.setBackgroundColor(TextColor.ANSI.DEFAULT);
        graphics.setForegroundColor(danger ? TextColor.ANSI.RED : TextColor.ANSI.CYAN);
        graphics.fillRectangle(new TerminalPosition(x, y), new TerminalSize(boxWidth, boxHeight), ' ');
        graphics.drawRectangle(new TerminalPosition(x, y), new TerminalSize(boxWidth, boxHeight),
                ascii ? '+' : '─');
        graphics.putString(x + 2, y, truncate(title, Math.max(1, boxWidth - 4)), SGR.BOLD);
        graphics.setForegroundColor(TextColor.ANSI.DEFAULT);
        int maxLines = boxHeight - 2;
        for (int i = 0; i < Math.min(lines.size(), maxLines); i++) {
            graphics.putString(x + 2, y + 1 + i,
                    truncate(lines.get(i), Math.max(1, boxWidth - 4)));
        }
    }

    private String progressBar(long done, long total, int width) {
        if (total <= 0) {
            return (ascii ? "-" : "░").repeat(width);
        }
        double ratio = Math.max(0, Math.min(1, (double) done / total));
        int filled = (int) (ratio * width);
        return (ascii ? "#" : "█").repeat(filled)
                + (ascii ? "-" : "░").repeat(width - filled);
    }

    private static String formatBytes(long value) {
        if (value < 1024) {
            return value + " B";
        }
        String[] units = {"KiB", "MiB", "GiB", "TiB"};
        double size = value;
        int unit = -1;
        do {
            size /= 1024;
            unit++;
        } while (size >= 1024 && unit < units.length - 1);
        return String.format(Locale.ROOT, "%.1f %s", size, units[unit]);
    }

    private static String truncate(String value, int width) {
        if (width <= 0) {
            return "";
        }
        if (value == null) {
            return "";
        }
        if (value.length() <= width) {
            return value;
        }
        if (width == 1) {
            return "…";
        }
        return value.substring(0, width - 1) + "…";
    }

    private static String padRight(String value, int width) {
        if (value.length() >= width) {
            return value;
        }
        return value + " ".repeat(width - value.length());
    }
}
