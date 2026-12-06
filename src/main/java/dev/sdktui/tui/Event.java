package dev.sdktui.tui;

import java.util.List;
import java.util.Map;

import dev.sdktui.catalog.Distribution;
import dev.sdktui.catalog.JdkPackage;
import dev.sdktui.catalog.ToolVersion;
import dev.sdktui.doctor.DoctorReport;
import dev.sdktui.store.InstalledJdk;
import dev.sdktui.store.InstalledTool;

public sealed interface Event permits
        Event.Key,
        Event.JdksLoaded,
        Event.JdkSearchFinished,
        Event.ToolsLoaded,
        Event.ToolCatalogFinished,
        Event.DoctorFinished,
        Event.DistrosFinished,
        Event.Progress,
        Event.InstallFinished,
        Event.DefaultFinished,
        Event.RemovedFinished,
        Event.ActivationFinished {

    record Key(String key) implements Event {
    }

    record JdksLoaded(List<InstalledJdk> jdks, String defaultJdk, Throwable error) implements Event {
    }

    record JdkSearchFinished(List<JdkPackage> packages, String query, Throwable error) implements Event {
    }

    record ToolsLoaded(
            Tab tab,
            List<InstalledTool> installed,
            Map<String, String> defaultTools,
            Throwable error) implements Event {
    }

    record ToolCatalogFinished(Tab tab, List<ToolVersion> versions, Throwable error) implements Event {
    }

    record DoctorFinished(DoctorReport report, Throwable error) implements Event {
    }

    record DistrosFinished(List<Distribution> distributions, Throwable error) implements Event {
    }

    record Progress(String phase, long done, long total, String message) implements Event {
    }

    record InstallFinished(Tab tab, String id, Throwable error) implements Event {
    }

    record DefaultFinished(Tab tab, String id, Throwable error) implements Event {
    }

    record RemovedFinished(Tab tab, String id, Throwable error) implements Event {
    }

    record ActivationFinished(String path, Throwable error) implements Event {
    }
}
