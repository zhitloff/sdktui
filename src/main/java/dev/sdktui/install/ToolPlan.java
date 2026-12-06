package dev.sdktui.install;

import java.nio.file.Path;

import dev.sdktui.catalog.ToolVersion;
import dev.sdktui.domain.Tool;

/** A resolved Maven/Gradle install that has not downloaded the archive yet. */
public record ToolPlan(
        Tool tool,
        ToolVersion version,
        Path destination,
        Path archive,
        String filename,
        boolean cached,
        boolean installed) {
}
