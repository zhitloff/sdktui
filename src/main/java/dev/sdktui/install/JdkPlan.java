package dev.sdktui.install;

import java.nio.file.Path;

import dev.sdktui.catalog.JdkDetail;
import dev.sdktui.catalog.JdkPackage;

/** A resolved JDK install that has not downloaded the archive yet. */
public record JdkPlan(
        JdkPackage pkg,
        JdkDetail detail,
        String id,
        Path destination,
        Path archive,
        String filename,
        long expectedSize,
        boolean cached,
        boolean installed) {
}
