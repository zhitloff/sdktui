package dev.sdktui.tui;

import java.util.List;

import dev.sdktui.catalog.Distribution;
import dev.sdktui.catalog.JdkPackage;
import dev.sdktui.store.InstalledJdk;

public record JdkState(
        List<InstalledJdk> installed,
        List<JdkPackage> remote,
        int selectedInstalled,
        int selectedRemote,
        boolean loadingInstalled,
        boolean loadingRemote,
        boolean loadedInstalled,
        boolean loadedRemote,
        boolean showAll,
        boolean showEa,
        String query,
        String input,
        boolean editing,
        String distro,
        List<Distribution> distributions,
        int distroCursor,
        boolean distroLoading,
        boolean distroLoaded) {

    public JdkState {
        installed = installed == null ? List.of() : List.copyOf(installed);
        remote = remote == null ? List.of() : List.copyOf(remote);
        query = query == null ? "" : query;
        input = input == null ? "" : input;
        distro = distro == null ? "" : distro;
        distributions = distributions == null ? List.of() : List.copyOf(distributions);
    }

    public static JdkState empty() {
        return new JdkState(
                List.of(), List.of(), 0, 0,
                false, false, false, false,
                false, false, "", "", false,
                "", List.of(), 0, false, false);
    }

    public JdkState withInstalled(List<InstalledJdk> value) {
        return new JdkState(value, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showAll, showEa, query, input, editing, distro, distributions,
                distroCursor, distroLoading, distroLoaded);
    }

    public JdkState withRemote(List<JdkPackage> value) {
        return new JdkState(installed, value, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showAll, showEa, query, input, editing, distro, distributions,
                distroCursor, distroLoading, distroLoaded);
    }

    public JdkState withSelection(int installedIndex, int remoteIndex) {
        return new JdkState(installed, remote, installedIndex, remoteIndex,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showAll, showEa, query, input, editing, distro, distributions,
                distroCursor, distroLoading, distroLoaded);
    }

    public JdkState withLoadingInstalled(boolean value) {
        return new JdkState(installed, remote, selectedInstalled, selectedRemote,
                value, loadingRemote, loadedInstalled, loadedRemote,
                showAll, showEa, query, input, editing, distro, distributions,
                distroCursor, distroLoading, distroLoaded);
    }

    public JdkState withLoadingRemote(boolean value) {
        return new JdkState(installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, value, loadedInstalled, loadedRemote,
                showAll, showEa, query, input, editing, distro, distributions,
                distroCursor, distroLoading, distroLoaded);
    }

    public JdkState withLoadedInstalled(boolean value) {
        return new JdkState(installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, value, loadedRemote,
                showAll, showEa, query, input, editing, distro, distributions,
                distroCursor, distroLoading, distroLoaded);
    }

    public JdkState withLoadedRemote(boolean value) {
        return new JdkState(installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, value,
                showAll, showEa, query, input, editing, distro, distributions,
                distroCursor, distroLoading, distroLoaded);
    }

    public JdkState withShowAll(boolean value) {
        return new JdkState(installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                value, showEa, query, input, editing, distro, distributions,
                distroCursor, distroLoading, distroLoaded);
    }

    public JdkState withShowEa(boolean value) {
        return new JdkState(installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showAll, value, query, input, editing, distro, distributions,
                distroCursor, distroLoading, distroLoaded);
    }

    public JdkState withQuery(String value) {
        return new JdkState(installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showAll, showEa, value, input, editing, distro, distributions,
                distroCursor, distroLoading, distroLoaded);
    }

    public JdkState withInput(String value) {
        return new JdkState(installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showAll, showEa, query, value, editing, distro, distributions,
                distroCursor, distroLoading, distroLoaded);
    }

    public JdkState withEditing(boolean value) {
        return new JdkState(installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showAll, showEa, query, input, value, distro, distributions,
                distroCursor, distroLoading, distroLoaded);
    }

    public JdkState withDistro(String value) {
        return new JdkState(installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showAll, showEa, query, input, editing, value, distributions,
                distroCursor, distroLoading, distroLoaded);
    }

    public JdkState withDistributions(List<Distribution> value) {
        return new JdkState(installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showAll, showEa, query, input, editing, distro, value,
                distroCursor, distroLoading, distroLoaded);
    }

    public JdkState withDistroCursor(int value) {
        return new JdkState(installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showAll, showEa, query, input, editing, distro, distributions,
                value, distroLoading, distroLoaded);
    }

    public JdkState withDistroLoading(boolean value) {
        return new JdkState(installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showAll, showEa, query, input, editing, distro, distributions,
                distroCursor, value, distroLoaded);
    }

    public JdkState withDistroLoaded(boolean value) {
        return new JdkState(installed, remote, selectedInstalled, selectedRemote,
                loadingInstalled, loadingRemote, loadedInstalled, loadedRemote,
                showAll, showEa, query, input, editing, distro, distributions,
                distroCursor, distroLoading, value);
    }
}
