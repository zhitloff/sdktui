package dev.sdktui.env;

import java.io.IOException;

/** Persistent per-user environment variables. */
public interface EnvStore {

    EnvValue read(String name) throws IOException;

    void write(String name, String value, int kind) throws IOException;

    void delete(String name) throws IOException;

    /**
     * Notifies the operating system that persistent variables have changed, so
     * newly started processes pick up the new values. Implementations should
     * treat this as best effort.
     */
    default void commit() throws IOException {
    }

    /** True when write/delete persist beyond the current process. */
    boolean persistent();
}
