package dev.sdktui.tui;

/** Raised when sdktui cannot open an interactive terminal. */
public class TuiUnavailableException extends RuntimeException {

    public TuiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
