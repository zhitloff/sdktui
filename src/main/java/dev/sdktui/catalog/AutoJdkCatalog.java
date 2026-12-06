package dev.sdktui.catalog;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

import dev.sdktui.domain.DistroAliases;

/**
 * Routes Temurin requests to the Adoptium API and every other vendor to
 * Foojay. This keeps the common case working on networks where Foojay is only
 * reachable through a proxy, while still allowing the full Foojay matrix when
 * the user explicitly asks for another distribution.
 */
public final class AutoJdkCatalog implements JdkCatalog {

    private final JdkCatalog adoptium;
    private final JdkCatalog foojay;

    public AutoJdkCatalog(JdkCatalog adoptium, JdkCatalog foojay) {
        this.adoptium = Objects.requireNonNull(adoptium, "adoptium");
        this.foojay = Objects.requireNonNull(foojay, "foojay");
    }

    @Override
    public List<JdkPackage> search(SearchOptions options) throws IOException {
        SearchOptions filters = options == null ? SearchOptions.defaults() : options;
        return isTemurin(filters.distro())
                ? adoptium.search(filters)
                : foojay.search(filters);
    }

    @Override
    public JdkDetail detail(String id) throws IOException {
        return isAdoptiumId(id) ? adoptium.detail(id) : foojay.detail(id);
    }

    @Override
    public List<Distribution> distributions() throws IOException {
        return adoptium.distributions();
    }

    static boolean isTemurin(String distro) {
        String value = DistroAliases.apiValue(distro);
        return value.isEmpty() || AdoptiumJdkCatalog.DISTRIBUTION.equals(value);
    }

    static boolean isAdoptiumId(String id) {
        return id != null && id.startsWith("adoptium:");
    }
}
