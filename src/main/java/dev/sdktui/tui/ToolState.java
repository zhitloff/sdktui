package dev.sdktui.tui;

import java.util.List;
import java.util.Locale;

import dev.sdktui.catalog.ToolVersion;
import dev.sdktui.store.InstalledTool;

public record ToolState(
        String toolId,
        List<InstalledTool> installed,
        List<ToolVersion> remote,
        int selectedInstalled,
        int selectedRemote,
        boolean loadingInstalled,
        boolean loadingRemote,
        boolean loadedInstalled,
        boolean loadedRemote,
        boolean showPre,
        String query,
        String input,
        boolean editing) {

    public ToolState {
        toolId = toolId == null ? "" : toolId;
        installed = installed == null ? List.of() : List.copyOf(installed);
        remote = remote == null ? List.of() : List.copyOf(remote);
        query = query == null ? "" : query;
        input = input == null ? "" : input;
    }

    public static ToolState empty(String toolId) {
        return new ToolState(toolId, List.of(), List.of(), 0, 0,
                false, false, false, false, false, "", "", false);
    }

    public List<ToolVersion> visibleRemote() {
        String wanted = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return remote.stream()
                .filter(item -> showPre || item.stable())
                .filter(item -> wanted.isEmpty()
                        || String.valueOf(item.version()).toLowerCase(Locale.ROOT).contains(wanted))
                .toList();
    }

    public ToolState withInstalled(List<InstalledTool> value) {
        return new ToolState(toolId, value, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showPre, query, input, editing);
    }

    public ToolState withRemote(List<ToolVersion> value) {
        return new ToolState(toolId, installed, value, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showPre, query, input, editing);
    }

    public ToolState withSelection(int installedIndex, int remoteIndex) {
        return new ToolState(toolId, installed, remote, installedIndex, remoteIndex,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showPre, query, input, editing);
    }

    public ToolState withLoadingInstalled(boolean value) {
        return new ToolState(toolId, installed, remote, selectedInstalled, selectedRemote,
                value, loadingRemote, loadedInstalled, loadedRemote,
                showPre, query, input, editing);
    }

    public ToolState withLoadingRemote(boolean value) {
        return new ToolState(toolId, installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, value, loadedInstalled, loadedRemote,
                showPre, query, input, editing);
    }

    public ToolState withLoadedInstalled(boolean value) {
        return new ToolState(toolId, installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, value, loadedRemote,
                showPre, query, input, editing);
    }

    public ToolState withLoadedRemote(boolean value) {
        return new ToolState(toolId, installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, value,
                showPre, query, input, editing);
    }

    public ToolState withShowPre(boolean value) {
        return new ToolState(toolId, installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                value, query, input, editing);
    }

    public ToolState withQuery(String value) {
        return new ToolState(toolId, installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showPre, value, input, editing);
    }

    public ToolState withInput(String value) {
        return new ToolState(toolId, installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showPre, query, value, editing);
    }

    public ToolState withEditing(boolean value) {
        return new ToolState(toolId, installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showPre, query, input, value);
    }
}
