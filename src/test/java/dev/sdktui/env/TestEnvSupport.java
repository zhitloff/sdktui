package dev.sdktui.env;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** In-memory LinkManager/EnvStore used by environment tests. */
final class TestEnvSupport {

    private TestEnvSupport() {
    }

    static final class FakeLinkManager implements LinkManager {
        final Map<Path, Path> links = new HashMap<>();

        @Override
        public void ensure(Path link, Path target) throws IOException {
            if (!Files.isDirectory(target)) {
                throw new IOException("target is not a directory: " + target);
            }
            links.put(key(link), target.toAbsolutePath().normalize());
        }

        @Override
        public void remove(Path link) {
            links.remove(key(link));
        }

        @Override
        public Optional<Path> target(Path link) {
            return Optional.ofNullable(links.get(key(link)));
        }

        @Override
        public boolean isLink(Path link) {
            return links.containsKey(key(link));
        }

        private static Path key(Path link) {
            return link.toAbsolutePath().normalize();
        }
    }

    static final class MemoryEnvStore implements EnvStore {
        final Map<String, EnvValue> values = new HashMap<>();
        final boolean persistent;

        MemoryEnvStore(boolean persistent) {
            this.persistent = persistent;
        }

        @Override
        public EnvValue read(String name) {
            return values.getOrDefault(name, EnvValue.absent());
        }

        @Override
        public void write(String name, String value, int kind) {
            values.put(name, EnvValue.present(value, kind));
        }

        @Override
        public void delete(String name) {
            values.remove(name);
        }

        @Override
        public boolean persistent() {
            return persistent;
        }

        void put(String name, String value, int kind) {
            values.put(name, EnvValue.present(value, kind));
        }
    }

    static void writeJava(Path home) throws IOException {
        Files.createDirectories(home.resolve("bin"));
        Files.writeString(home.resolve("bin/java"), "x");
    }

    static void writeExecutable(Path home, String name) throws IOException {
        Files.createDirectories(home.resolve("bin"));
        Files.writeString(home.resolve("bin").resolve(name), "x");
    }

    static boolean existsNoFollow(Path path) {
        return Files.exists(path, LinkOption.NOFOLLOW_LINKS);
    }
}
