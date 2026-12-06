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

    private final Theme theme;
    private final Spinner spinner;

    public Renderer(boolean ascii) {
        this.theme = Theme.of(ascii);
        this.spinner = new Spinner(ascii);
    }

    public void render(Screen screen, AppState state) throws IOException {
        TerminalSize size = screen.getTerminalSize();
        int width = Math.max(24, size.getColumns());
        int height = Math.max(8, size.getRows());
        TextGraphics graphics = screen.newTextGraphics();
        graphics.setBackgroundColor(TextColor.ANSI.DEFAULT);
        graphics.setForegroundColor(theme.text);
        graphics.fill(' ');

        drawHeader(graphics, state, width);
        drawSeparator(graphics, width);
        drawBody(graphics, state, width, height);
        if (state.overlay() != Overlay.NONE) {
            drawOverlay(graphics, state, width, height);
        }
        drawFooter(graphics, state, width, height);
        screen.refresh();
    }

    private void drawHeader(TextGraphics graphics, AppState state, int width) {
        graphics.setForegroundColor(theme.accent);
        String title = "sdktui " + dev.sdktui.VersionInfo.version();
        graphics.putString(1, 0, truncate(title, width - 1), SGR.BOLD);
        graphics.disableModifiers(SGR.BOLD);

        int x = Math.min(width, Math.max(18, title.length() + 3));
        for (Tab tab : Tab.values()) {
            if (x >= width - 1) {
                break;
            }
            String label = " " + tab.title() + " ";
            if (tab == state.tab()) {
                graphics.setBackgroundColor(theme.accent);
                graphics.setForegroundColor(TextColor.ANSI.BLACK);
                graphics.putString(x, 0, truncate(label, width - x - 1), SGR.BOLD);
                graphics.disableModifiers(SGR.BOLD);
                graphics.setBackgroundColor(TextColor.ANSI.DEFAULT);
            } else {
                graphics.setForegroundColor(theme.muted);
                graphics.putString(x, 0, truncate(label, width - x - 1));
            }
            x += label.length();
        }

        String runtime = "Java " + Runtime.version().feature();
        if (width - runtime.length() - 2 > x) {
            graphics.setForegroundColor(theme.muted);
            graphics.putString(width - runtime.length() - 2, 0, runtime);
        }
        graphics.setForegroundColor(theme.text);
    }

    private void drawSeparator(TextGraphics graphics, int width) {
        graphics.setForegroundColor(theme.border);
        graphics.putString(0, 1, theme.horizontal.repeat(Math.max(0, width)));
        graphics.setForegroundColor(theme.text);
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
        String installedTitle = "Installed " + count(jdk.installed().size())
                + (jdk.loadingInstalled() ? "  " + spinner.frame() : "");
        String remoteTitle = "Available " + count(jdk.remote().size())
                + (jdk.distro().isBlank() ? "" : " · " + jdk.distro())
                + (jdk.showAll() ? " · all" : "")
                + (jdk.showEa() ? " · EA" : "")
                + (jdk.loadingRemote() ? "  " + spinner.frame() : "");

        String installedEmpty = jdk.loadingInstalled()
                ? spinner.frame() + " Loading installed JDKs…"
                : "No JDKs installed. Install one from Available.";
        String remoteEmpty = jdk.loadingRemote()
                ? spinner.frame() + " Loading builds…"
                : "No builds loaded. Press / to search.";

        drawPanes(graphics, state, width, top, height,
                installedTitle, jdkInstalledRows(state), jdk.selectedInstalled(),
                remoteTitle, jdkRemoteRows(state), jdk.selectedRemote(),
                installedEmpty, remoteEmpty);
    }

    private void drawTool(TextGraphics graphics, AppState state, int width, int top, int height) {
        ToolState tool = state.tool(state.tab());
        String installedTitle = "Installed " + state.tab().title() + " " + count(tool.installed().size())
                + (tool.loadingInstalled() ? "  " + spinner.frame() : "");
        String remoteTitle = "Available " + state.tab().title() + " " + count(tool.visibleRemote().size())
                + (tool.showPre() ? " · pre" : "")
                + (tool.loadingRemote() ? "  " + spinner.frame() : "");

        drawPanes(graphics, state, width, top, height,
                installedTitle, toolInstalledRows(state), tool.selectedInstalled(),
                remoteTitle, toolRemoteRows(state), tool.selectedRemote(),
                tool.loadingInstalled() ? spinner.frame() + " Loading installed versions…"
                        : "No versions installed.",
                tool.loadingRemote() ? spinner.frame() + " Loading versions…"
                        : "No versions loaded. Press r to refresh.");
    }

    private void drawDoctor(TextGraphics graphics, AppState state, int width, int top, int height) {
        String title = "Diagnostics" + (state.doctor().loading() ? "  " + spinner.frame() : "");
        drawPane(graphics, 0, top, width, height, title, state.doctor().rows(),
                state.doctor().selected(), true,
                state.doctor().loading()
                        ? spinner.frame() + " Loading diagnostics…"
                        : "No diagnostics available. Press r to refresh.");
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
        if (width < 80) {
            int leftHeight = Math.max(4, height / 2);
            int rightHeight = Math.max(4, height - leftHeight - 1);
            drawPane(graphics, 0, top, width, leftHeight, leftTitle, leftRows,
                    leftSelected, state.focus() == 0, leftEmpty);
            drawPane(graphics, 0, top + leftHeight + 1, width, rightHeight, rightTitle, rightRows,
                    rightSelected, state.focus() == 1, rightEmpty);
        } else {
            int leftWidth = Math.max(20, (width - 1) / 2);
            int rightWidth = Math.max(20, width - leftWidth - 1);
            drawPane(graphics, 0, top, leftWidth, height, leftTitle, leftRows,
                    leftSelected, state.focus() == 0, leftEmpty);
            drawPane(graphics, leftWidth + 1, top, rightWidth, height, rightTitle, rightRows,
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
        if (width < 6 || height < 4) {
            return;
        }
        graphics.setBackgroundColor(TextColor.ANSI.DEFAULT);
        graphics.setForegroundColor(theme.text);
        graphics.fillRectangle(new TerminalPosition(x + 1, y + 1),
                new TerminalSize(width - 2, height - 2), ' ');

        graphics.setForegroundColor(focused ? theme.borderFocused : theme.border);
        graphics.putString(x, y, theme.topLeft);
        graphics.putString(x + width - 1, y, theme.topRight);
        graphics.putString(x, y + height - 1, theme.bottomLeft);
        graphics.putString(x + width - 1, y + height - 1, theme.bottomRight);
        graphics.putString(x + 1, y, theme.horizontal.repeat(width - 2));
        graphics.putString(x + 1, y + height - 1, theme.horizontal.repeat(width - 2));
        for (int line = y + 1; line < y + height - 1; line++) {
            graphics.putString(x, line, theme.vertical);
            graphics.putString(x + width - 1, line, theme.vertical);
        }

        String marker = focused ? theme.focusDot + " " : "";
        String header = " " + marker + title + " ";
        graphics.setForegroundColor(focused ? theme.accent : theme.muted);
        if (focused) {
            graphics.putString(x + 2, y, truncate(header, width - 4), SGR.BOLD);
            graphics.disableModifiers(SGR.BOLD);
        } else {
            graphics.putString(x + 2, y, truncate(header, width - 4));
        }

        int innerWidth = width - 4;
        int visible = height - 2;
        int start = scrollStart(selected, rows.size(), visible);
        if (rows.isEmpty()) {
            graphics.setForegroundColor(theme.muted);
            graphics.putString(x + 2, y + 1, truncate(empty, innerWidth));
        } else {
            int end = Math.min(rows.size(), start + visible);
            for (int i = start; i < end; i++) {
                drawRow(graphics, x + 1, y + 1 + (i - start), innerWidth + 2,
                        rows.get(i), i == selected);
            }
        }
        drawScrollbar(graphics, x, y, width, height, start, visible, rows.size());
        graphics.setForegroundColor(theme.text);
        graphics.setBackgroundColor(TextColor.ANSI.DEFAULT);
    }

    private void drawRow(
            TextGraphics graphics,
            int x,
            int y,
            int width,
            String text,
            boolean selected) {
        if (selected) {
            graphics.setBackgroundColor(theme.selectedBg);
            graphics.fillRectangle(new TerminalPosition(x, y), new TerminalSize(width, 1), ' ');
            graphics.setForegroundColor(theme.selectedFg);
        } else {
            graphics.setBackgroundColor(TextColor.ANSI.DEFAULT);
            graphics.setForegroundColor(theme.text);
        }

        int tagIndex = text.indexOf("  [");
        String main = tagIndex >= 0 ? text.substring(0, tagIndex) : text;
        String tags = tagIndex >= 0 ? text.substring(tagIndex + 2) : "";
        int used = 0;
        String mainText = truncate(main, Math.max(0, width - 2));
        graphics.putString(x + 1, y, mainText);
        used += mainText.length();
        if (!tags.isEmpty() && used < width - 2) {
            int tagX = x + 1 + used + 1;
            for (String tag : tags.split(" ")) {
                if (tag.isBlank()) {
                    continue;
                }
                if (tagX + tag.length() >= x + width) {
                    break;
                }
                graphics.setForegroundColor(selected ? theme.selectedFg : tagColor(tag));
                graphics.putString(tagX, y, tag);
                tagX += tag.length() + 1;
            }
        }
        graphics.setBackgroundColor(TextColor.ANSI.DEFAULT);
        graphics.setForegroundColor(theme.text);
    }

    private TextColor tagColor(String tag) {
        String value = tag.toLowerCase(Locale.ROOT);
        if (value.contains("default")) {
            return theme.warning;
        }
        if (value.contains("installed")) {
            return theme.success;
        }
        if (value.contains("lts")) {
            return theme.accent;
        }
        if (value.contains("ea") || value.contains("pre")) {
            return theme.danger;
        }
        return theme.muted;
    }

    private void drawScrollbar(
            TextGraphics graphics,
            int x,
            int y,
            int width,
            int height,
            int start,
            int visible,
            int total) {
        if (total <= visible || height < 5) {
            return;
        }
        graphics.setForegroundColor(theme.muted);
        graphics.putString(x + width - 1, y + 1, theme.scrollUp);
        graphics.putString(x + width - 1, y + height - 2, theme.scrollDown);
        int track = height - 4;
        if (track > 0) {
            int thumb = Math.min(track - 1, start * track / Math.max(1, total - visible));
            graphics.putString(x + width - 1, y + 2 + thumb, theme.scrollThumb);
        }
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
                tags.add("[default]");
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
                tags.add("[LTS]");
            }
            if (pkg.releaseStatus() != null && !pkg.releaseStatus().equalsIgnoreCase("ga")) {
                tags.add("[" + pkg.releaseStatus().toUpperCase(Locale.ROOT) + "]");
            }
            if (installed.contains(dev.sdktui.install.JdkInstaller.makeId(
                    pkg.distribution(), pkg.javaVersion()).toLowerCase(Locale.ROOT))) {
                tags.add("[installed]");
            }
            String row = pkg.distribution() + " " + pkg.javaVersion() + tagSuffix(tags);
            if (pkg.sizeOrZero() > 0) {
                row += "  " + formatBytes(pkg.sizeOrZero());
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
                tags.add("[default]");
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
                tags.add("[" + version.channel() + "]");
            }
            if (installed.contains(String.valueOf(version.version()).toLowerCase(Locale.ROOT))) {
                tags.add("[installed]");
            }
            rows.add(version.version() + tagSuffix(tags));
        }
        return rows;
    }

    private static String tagSuffix(List<String> tags) {
        return tags.isEmpty() ? "" : "  " + String.join(" ", tags);
    }

    private static String count(int value) {
        return "(" + value + ")";
    }

    private void drawFooter(TextGraphics graphics, AppState state, int width, int height) {
        String status = state.status() == null || state.status().isBlank()
                ? "Ready"
                : state.status();
        graphics.setBackgroundColor(theme.statusBg);
        graphics.setForegroundColor(state.statusError() ? theme.danger : theme.statusFg);
        graphics.fillRectangle(new TerminalPosition(0, Math.max(0, height - 2)),
                new TerminalSize(width, 1), ' ');
        String prefix;
        if (state.statusError()) {
            prefix = " ! ";
        } else if (loading(state)) {
            prefix = " " + spinner.frame() + " ";
        } else {
            prefix = " ● ";
        }
        graphics.putString(0, Math.max(0, height - 2), truncate(prefix + status, width));

        graphics.setBackgroundColor(TextColor.ANSI.DEFAULT);
        graphics.setForegroundColor(theme.muted);
        String hint = editing(state)
                ? " Search: " + editValue(state) + "_    Enter apply   Esc cancel   Ctrl+U clear"
                : " " + keyHints(state);
        graphics.putString(0, Math.max(0, height - 1), truncate(hint, width));
        graphics.setForegroundColor(theme.text);
    }

    private String keyHints(AppState state) {
        return switch (state.tab()) {
            case JDK -> "Tab section   ←/→ pane   ↑/↓ move   / search   D distro   i install   d default   u uninstall   c clear   r refresh   ? help   q quit";
            case MAVEN, GRADLE -> "Tab section   ←/→ pane   ↑/↓ move   / filter   p pre   i install   d default   u uninstall   c clear   r refresh   ? help   q quit";
            case DOCTOR -> "Tab section   r refresh   v external paths   ? help   q quit";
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

    private static boolean loading(AppState state) {
        return switch (state.tab()) {
            case JDK -> state.jdk().loadingInstalled()
                    || state.jdk().loadingRemote()
                    || state.jdk().distroLoading();
            case MAVEN -> state.maven().loadingInstalled() || state.maven().loadingRemote();
            case GRADLE -> state.gradle().loadingInstalled() || state.gradle().loadingRemote();
            case DOCTOR -> state.doctor().loading();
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
                title = "sdktui · help";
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
                title = "Select JDK distribution";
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
        for (String line : confirm.body().split("\\n")) {
            lines.add(line);
        }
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
            lines.add(progressBar(progress.done(), progress.total(), 34)
                    + String.format(Locale.ROOT, "  %5.1f%%   %s / %s",
                    percent,
                    formatBytes(progress.done()),
                    formatBytes(progress.total())));
        } else {
            lines.add(progressBar(0, 0, 34));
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
            return List.of(jdk.distroLoading()
                    ? spinner.frame() + " Loading distributions…"
                    : "No distributions loaded.");
        }
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < jdk.distributions().size(); i++) {
            Distribution distribution = jdk.distributions().get(i);
            String prefix = i == jdk.distroCursor() ? "> " : "  ";
            String suffix = distribution.vendor() == null || distribution.vendor().isBlank()
                    ? ""
                    : "  · " + distribution.vendor();
            lines.add(prefix + distribution.name() + suffix);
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
        int boxWidth = Math.min(Math.max(34, maxLine + 6), Math.max(24, width - 4));
        int boxHeight = Math.min(lines.size() + 4, Math.max(8, height - 4));
        int x = Math.max(0, (width - boxWidth) / 2);
        int y = Math.max(0, (height - boxHeight) / 2);

        graphics.setBackgroundColor(TextColor.ANSI.BLACK);
        graphics.setForegroundColor(TextColor.ANSI.BLACK);
        graphics.fillRectangle(new TerminalPosition(x + 2, y + 1),
                new TerminalSize(Math.min(boxWidth, width - x - 2), Math.min(boxHeight, height - y - 1)), ' ');
        graphics.setBackgroundColor(TextColor.ANSI.DEFAULT);
        graphics.setForegroundColor(theme.text);
        graphics.fillRectangle(new TerminalPosition(x, y), new TerminalSize(boxWidth, boxHeight), ' ');

        TextColor border = danger ? theme.danger : theme.accent;
        graphics.setForegroundColor(border);
        graphics.putString(x, y, theme.topLeft);
        graphics.putString(x + boxWidth - 1, y, theme.topRight);
        graphics.putString(x, y + boxHeight - 1, theme.bottomLeft);
        graphics.putString(x + boxWidth - 1, y + boxHeight - 1, theme.bottomRight);
        graphics.putString(x + 1, y, theme.horizontal.repeat(boxWidth - 2));
        graphics.putString(x + 1, y + boxHeight - 1, theme.horizontal.repeat(boxWidth - 2));
        for (int line = y + 1; line < y + boxHeight - 1; line++) {
            graphics.putString(x, line, theme.vertical);
            graphics.putString(x + boxWidth - 1, line, theme.vertical);
        }

        graphics.setForegroundColor(border);
        graphics.putString(x + 3, y, truncate(" " + title + " ", boxWidth - 5), SGR.BOLD);
        graphics.disableModifiers(SGR.BOLD);
        int maxLines = boxHeight - 2;
        for (int i = 0; i < Math.min(lines.size(), maxLines); i++) {
            String line = lines.get(i);
            if (line.startsWith("> ")) {
                graphics.setForegroundColor(theme.accent);
            } else if (line.startsWith("[y]")) {
                graphics.setForegroundColor(theme.warning);
            } else {
                graphics.setForegroundColor(theme.text);
            }
            graphics.putString(x + 2, y + 1 + i, truncate(line, boxWidth - 4));
        }
        graphics.setForegroundColor(theme.text);
    }

    private String progressBar(long done, long total, int width) {
        if (total <= 0) {
            return theme.barEmpty.repeat(width);
        }
        double ratio = Math.max(0, Math.min(1, (double) done / total));
        int filled = (int) (ratio * width);
        return theme.barFilled.repeat(filled) + theme.barEmpty.repeat(width - filled);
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

    private String truncate(String value, int width) {
        if (width <= 0 || value == null) {
            return "";
        }
        if (value.length() <= width) {
            return value;
        }
        if (width == 1) {
            return theme.ascii ? "." : "…";
        }
        return value.substring(0, width - 1) + (theme.ascii ? "." : "…");
    }
}
