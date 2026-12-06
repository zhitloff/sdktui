package dev.sdktui.fetch;

/** Digest and size of a completed download. */
public record DownloadResult(String algorithm, String checksum, long bytes) {
}
