package dev.sdktui.tui;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;

import dev.sdktui.catalog.DistroCatalog;
import dev.sdktui.catalog.JdkCatalog;
import dev.sdktui.catalog.JdkPackage;
import dev.sdktui.catalog.PackageFilters;
import dev.sdktui.catalog.SearchOptions;
import dev.sdktui.catalog.ToolCatalogRegistry;
import dev.sdktui.domain.DistroAliases;
import dev.sdktui.domain.Platform;
import dev.sdktui.domain.VersionSpec;
import dev.sdktui.doctor.DoctorService;
import dev.sdktui.env.GlobalEnv;
import dev.sdktui.env.PathList;
import dev.sdktui.env.Shell;
import dev.sdktui.env.ShellIntegration;
import dev.sdktui.env.ToolEnv;
import dev.sdktui.fetch.CancellationToken;
import dev.sdktui.install.InstallException;
import dev.sdktui.install.InstallRequest;
import dev.sdktui.install.JdkInstaller;
import dev.sdktui.install.JdkPlan;
import dev.sdktui.install.ToolInstaller;
import dev.sdktui.install.ToolPlan;
import dev.sdktui.store.Config;
import dev.sdktui.store.ConfigStore;
import dev.sdktui.store.InstalledJdk;
import dev.sdktui.store.InstalledTool;
import dev.sdktui.store.JdkStore;
import dev.sdktui.store.Paths;
import dev.sdktui.store.ToolStore;

/** Executes reducer effects on a virtual thread and posts reducer events. */
public final class EffectExecutor implements AutoCloseable {

    private final ConfigStore configs;
    private final JdkStore jdks;
    private final ToolStore tools;
    private final JdkCatalog jdkCatalog;
    private final ToolCatalogRegistry toolCatalogs;
    private final JdkInstaller jdkInstaller;
    private final ToolInstaller toolInstaller;
    private final GlobalEnv globalEnv;
    private final ToolEnv toolEnv;
    private final DoctorService doctorService;
    private final DistroCatalog distroCatalog;
    private final ShellIntegration shells;
    private final PathList pathList;
    private final Platform platform;
    private final BlockingQueue<Event> events = new LinkedBlockingQueue<>();
    private final AtomicReference<CancellationToken> activeCancel = new AtomicReference<>();
    private final ReentrantLock installLock = new ReentrantLock();
    private final ExecutorService worker;

    public EffectExecutor(
            Paths paths,
            ConfigStore configs,
            JdkStore jdks,
            ToolStore tools,
            JdkCatalog jdkCatalog,
            ToolCatalogRegistry toolCatalogs,
            JdkInstaller jdkInstaller,
            ToolInstaller toolInstaller,
            GlobalEnv globalEnv,
            ToolEnv toolEnv,
            DoctorService doctorService,
            DistroCatalog distroCatalog,
            ShellIntegration shells,
            PathList pathList,
            Platform platform) {
        Objects.requireNonNull(paths, "paths");
        this.configs = Objects.requireNonNull(configs, "configs");
        this.jdks = Objects.requireNonNull(jdks, "jdks");
        this.tools = Objects.requireNonNull(tools, "tools");
        this.jdkCatalog = Objects.requireNonNull(jdkCatalog, "jdkCatalog");
        this.toolCatalogs = Objects.requireNonNull(toolCatalogs, "toolCatalogs");
        this.jdkInstaller = Objects.requireNonNull(jdkInstaller, "jdkInstaller");
        this.toolInstaller = Objects.requireNonNull(toolInstaller, "toolInstaller");
        this.globalEnv = Objects.requireNonNull(globalEnv, "globalEnv");
        this.toolEnv = Objects.requireNonNull(toolEnv, "toolEnv");
        this.doctorService = Objects.requireNonNull(doctorService, "doctorService");
        this.distroCatalog = Objects.requireNonNull(distroCatalog, "distroCatalog");
        this.shells = Objects.requireNonNull(shells, "shells");
        this.pathList = Objects.requireNonNull(pathList, "pathList");
        this.platform = Objects.requireNonNull(platform, "platform");
        this.worker = Executors.newVirtualThreadPerTaskExecutor();
    }

    public void dispatch(Effect effect) {
        if (effect instanceof Effect.CancelInstall) {
            CancellationToken token = activeCancel.getAndSet(null);
            if (token != null) {
                token.cancel();
            }
            return;
        }
        if (effect instanceof Effect.Quit) {
            return;
        }
        worker.submit(() -> {
            try {
                execute(effect);
            } catch (Throwable error) {
                post(errorEvent(effect, error));
            }
        });
    }

    public Event poll(Duration timeout) {
        try {
            return events.poll(Math.max(1, timeout.toMillis()), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    @Override
    public void close() {
        CancellationToken token = activeCancel.getAndSet(null);
        if (token != null) {
            token.cancel();
        }
        worker.shutdownNow();
    }

    private void execute(Effect effect) throws Exception {
        switch (effect) {
            case Effect.LoadJdks ignored -> loadJdks();
            case Effect.SearchJdks search -> searchJdks(search);
            case Effect.LoadTools load -> loadTools(load.tab());
            case Effect.LoadToolCatalog load -> loadToolCatalog(load.tab());
            case Effect.LoadDoctor ignored -> loadDoctor();
            case Effect.LoadDistros load -> loadDistros(load.refresh());
            case Effect.InstallJdk install -> installJdk(install.pkg(), install.ea());
            case Effect.InstallTool install -> installTool(install.tab(), install.version());
            case Effect.SetJdkDefault set -> setJdkDefault(set.id());
            case Effect.SetToolDefault set -> setToolDefault(set.tab(), set.version());
            case Effect.UninstallJdk remove -> uninstallJdk(remove.id());
            case Effect.UninstallTool remove -> uninstallTool(remove.tab(), remove.version());
            case Effect.ClearJdkDefault ignored -> clearJdkDefault();
            case Effect.ClearToolDefault clear -> clearToolDefault(clear.tab());
            case Effect.ActivateOnExit ignored -> activateOnExit();
            case Effect.CancelInstall ignored -> {
                // Handled synchronously by dispatch().
            }
            case Effect.Quit ignored -> {
                // Handled by the runner.
            }
        }
    }

    private void loadJdks() {
        post(new Event.JdksLoaded(jdks.list(), configs.load().defaultJdk(), null));
    }

    private void searchJdks(Effect.SearchJdks search) throws Exception {
        if (search.refresh()) {
            jdkCatalog.invalidate();
        }
        VersionSpec spec = VersionSpec.parse(search.query());
        String selected = spec.hasDistro() ? spec.distro() : search.distro();
        SearchOptions options = new SearchOptions(
                selected,
                spec.version(),
                search.ea(),
                platform.arch(),
                null,
                null,
                null,
                search.all());
        List<JdkPackage> packages = jdkCatalog.search(options);
        if (!search.all()) {
            packages = PackageFilters.latestPerMajor(packages);
        }
        packages = DistroAliases.apiValue(selected).isEmpty()
                ? PackageFilters.sortByDistribution(packages)
                : PackageFilters.sort(packages);
        post(new Event.JdkSearchFinished(packages, search.query(), null));
    }

    private void loadTools(Tab tab) {
        String toolId = tab.toolId();
        Config config = configs.load();
        post(new Event.ToolsLoaded(tab, tools.list(toolId), config.tools(), null));
    }

    private void loadToolCatalog(Tab tab) throws IOException {
        post(new Event.ToolCatalogFinished(tab, toolCatalogs.catalog(tab.toolId()), null));
    }

    private void loadDoctor() throws IOException {
        post(new Event.DoctorFinished(doctorService.report(), null));
    }

    private void loadDistros(boolean refresh) throws IOException {
        post(new Event.DistrosFinished(distroCatalog.list(refresh), null));
    }

    private void installJdk(JdkPackage pkg, boolean ea) throws Exception {
        if (pkg == null) {
            throw new InstallException("no JDK package selected");
        }
        installLock.lock();
        try {
            CancellationToken token = new CancellationToken();
            activeCancel.set(token);
            try {
                JdkPlan plan = jdkInstaller.plan(new InstallRequest(
                        pkg.distribution(), pkg.javaVersion(), ea, platform.arch()));
                InstalledJdk installed = jdkInstaller.execute(plan, false, token, progressListener());
                post(new Event.InstallFinished(Tab.JDK, installed.id(), null));
            } catch (CancellationException e) {
                post(new Event.InstallFinished(Tab.JDK, "", new InstallException("install cancelled", e)));
            } finally {
                activeCancel.compareAndSet(token, null);
            }
        } finally {
            installLock.unlock();
        }
    }

    private void installTool(Tab tab, String version) throws Exception {
        installLock.lock();
        try {
            CancellationToken token = new CancellationToken();
            activeCancel.set(token);
            try {
                ToolPlan plan = toolInstaller.plan(tab.toolId(), version);
                InstalledTool installed = toolInstaller.execute(plan, false, token, progressListener());
                post(new Event.InstallFinished(tab, installed.version(), null));
            } catch (CancellationException e) {
                post(new Event.InstallFinished(tab, "", new InstallException("install cancelled", e)));
            } finally {
                activeCancel.compareAndSet(token, null);
            }
        } finally {
            installLock.unlock();
        }
    }

    private void setJdkDefault(String id) throws Exception {
        InstalledJdk jdk = jdks.byId(id)
                .orElseThrow(() -> new InstallException("JDK " + id + " is not installed"));
        Config config = configs.load().withDefault(id);
        configs.save(config);
        globalEnv.enable(jdk);
        post(new Event.DefaultFinished(Tab.JDK, id, null));
    }

    private void setToolDefault(Tab tab, String version) throws Exception {
        InstalledTool tool = tools.find(tab.toolId(), version)
                .orElseThrow(() -> new InstallException(tab.title() + " " + version + " is not installed"));
        Config config = configs.load().withTool(tab.toolId(), tool.version());
        configs.save(config);
        toolEnv.enable(tab.toolId(), tool.version(), tool.path());
        post(new Event.DefaultFinished(tab, tool.version(), null));
    }

    private void uninstallJdk(String id) throws Exception {
        InstalledJdk jdk = jdks.byId(id)
                .orElseThrow(() -> new InstallException("JDK " + id + " is not installed"));
        Config config = configs.load();
        if (id.equalsIgnoreCase(config.defaultJdk())) {
            configs.save(config.withoutDefault());
        }
        GlobalEnv.Status status = globalEnv.inspect();
        if (status.linkExists()
                && pathList.samePath(status.linkTarget(), jdk.path().toString())) {
            globalEnv.disable();
        }
        jdks.delete(id);
        post(new Event.RemovedFinished(Tab.JDK, id, null));
    }

    private void uninstallTool(Tab tab, String version) throws Exception {
        InstalledTool tool = tools.find(tab.toolId(), version)
                .orElseThrow(() -> new InstallException(tab.title() + " " + version + " is not installed"));
        Config config = configs.load();
        if (version.equalsIgnoreCase(config.tools().get(tab.toolId()))) {
            configs.save(config.withoutTool(tab.toolId()));
        }
        ToolEnv.ToolStatus status = toolEnv.inspect(tab.toolId());
        if (status.linkExists()
                && pathList.samePath(status.linkTarget(), tool.path().toString())) {
            toolEnv.disable(tab.toolId());
        }
        tools.delete(tab.toolId(), version);
        post(new Event.RemovedFinished(tab, version, null));
    }

    private void clearJdkDefault() throws Exception {
        globalEnv.disable();
        Config config = configs.load();
        configs.save(config.withoutDefault());
        post(new Event.DefaultFinished(Tab.JDK, "", null));
    }

    private void clearToolDefault(Tab tab) throws Exception {
        toolEnv.disable(tab.toolId());
        Config config = configs.load();
        configs.save(config.withoutTool(tab.toolId()));
        post(new Event.DefaultFinished(tab, "", null));
    }

    private void activateOnExit() throws IOException {
        Shell shell = shells.detect();
        shells.writeActivate(shell);
        post(new Event.ActivationFinished(shells.activateFile(shell).toString(), null));
    }

    private dev.sdktui.fetch.ProgressListener progressListener() {
        return progress -> post(new Event.Progress(
                progress.phase(), progress.done(), progress.total(), progress.message()));
    }

    private void post(Event event) {
        if (event != null) {
            events.add(event);
        }
    }

    private Event errorEvent(Effect effect, Throwable error) {
        return switch (effect) {
            case Effect.LoadJdks ignored -> new Event.JdksLoaded(List.of(), null, error);
            case Effect.SearchJdks search ->
                    new Event.JdkSearchFinished(List.of(), search.query(), error);
            case Effect.LoadTools load ->
                    new Event.ToolsLoaded(load.tab(), List.of(), Map.of(), error);
            case Effect.LoadToolCatalog load ->
                    new Event.ToolCatalogFinished(load.tab(), List.of(), error);
            case Effect.LoadDoctor ignored -> new Event.DoctorFinished(null, error);
            case Effect.LoadDistros ignored -> new Event.DistrosFinished(List.of(), error);
            case Effect.InstallJdk install ->
                    new Event.InstallFinished(Tab.JDK, install.pkg() == null ? "" : install.pkg().id(), error);
            case Effect.InstallTool install ->
                    new Event.InstallFinished(install.tab(), "", error);
            case Effect.SetJdkDefault set -> new Event.DefaultFinished(Tab.JDK, set.id(), error);
            case Effect.SetToolDefault set -> new Event.DefaultFinished(set.tab(), set.version(), error);
            case Effect.UninstallJdk remove -> new Event.RemovedFinished(Tab.JDK, remove.id(), error);
            case Effect.UninstallTool remove -> new Event.RemovedFinished(remove.tab(), remove.version(), error);
            case Effect.ClearJdkDefault ignored -> new Event.DefaultFinished(Tab.JDK, "", error);
            case Effect.ClearToolDefault clear -> new Event.DefaultFinished(clear.tab(), "", error);
            case Effect.ActivateOnExit ignored -> new Event.ActivationFinished("", error);
            case Effect.CancelInstall ignored -> null;
            case Effect.Quit ignored -> null;
        };
    }
}
