package com.routeye.framework.utils;

import com.routeye.framework.config.ConfigReader;
import org.openqa.selenium.support.ui.FluentWait;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Helpers for verifying files downloaded by the browser (Export -> CSV / PDF).
 * DriverFactory points Chrome's download folder at {@link #downloadDir()}.
 */
public final class DownloadUtils {

    private DownloadUtils() {
    }

    /** Absolute download folder (config key download.path, default test-output/downloads). */
    public static Path downloadDir() {
        Path dir = Paths.get(ConfigReader.get("download.path", "test-output/downloads")).toAbsolutePath();
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create download dir " + dir, e);
        }
        return dir;
    }

    /** Deletes everything in the download folder so a test only sees its own file. */
    public static void cleanDownloadDir() {
        try (Stream<Path> files = Files.list(downloadDir())) {
            files.filter(Files::isRegularFile).forEach(f -> {
                try {
                    Files.deleteIfExists(f);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static Set<String> listFileNames() {
        Set<String> names = new HashSet<>();
        try (Stream<Path> files = Files.list(downloadDir())) {
            files.filter(Files::isRegularFile).forEach(f -> names.add(f.getFileName().toString()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return names;
    }

    /**
     * Waits for a NEW, fully-downloaded file with the given extension (e.g. ".csv").
     * Chrome's in-progress files (.crdownload / .tmp) are ignored.
     *
     * @return the file, or null if nothing arrived within the timeout
     */
    public static Path waitForDownload(Set<String> namesBefore, String extension, int timeoutSeconds) {
        try {
            return new FluentWait<>(downloadDir())
                    .withTimeout(Duration.ofSeconds(timeoutSeconds))
                    .pollingEvery(Duration.ofMillis(500))
                    .until(dir -> {
                        try (Stream<Path> files = Files.list(dir)) {
                            return files
                                    .filter(Files::isRegularFile)
                                    .filter(f -> !namesBefore.contains(f.getFileName().toString()))
                                    .filter(f -> {
                                        String n = f.getFileName().toString().toLowerCase();
                                        return n.endsWith(extension.toLowerCase())
                                                && !n.endsWith(".crdownload") && !n.endsWith(".tmp");
                                    })
                                    .filter(f -> f.toFile().length() > 0)
                                    .findFirst()
                                    .orElse(null);
                        } catch (IOException e) {
                            return null;
                        }
                    });
        } catch (org.openqa.selenium.TimeoutException e) {
            return null;
        }
    }

    /** True if the file starts with the %PDF magic bytes. */
    public static boolean isPdf(Path file) {
        try {
            byte[] head = new byte[5];
            try (var in = Files.newInputStream(file)) {
                int read = in.read(head);
                return read == 5 && new String(head, StandardCharsets.US_ASCII).startsWith("%PDF-");
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Minimal RFC-4180 CSV reader (quoted fields, escaped quotes, commas/newlines in quotes). */
    public static List<List<String>> readCsv(Path file) {
        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1); // strip BOM
        }

        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                row.add(field.toString().trim());
                field.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                row.add(field.toString().trim());
                field.setLength(0);
                if (!(row.size() == 1 && row.get(0).isEmpty())) { // skip blank lines
                    rows.add(row);
                }
                row = new ArrayList<>();
            } else {
                field.append(c);
            }
        }
        if (field.length() > 0 || !row.isEmpty()) {
            row.add(field.toString().trim());
            rows.add(row);
        }
        return rows;
    }
}
