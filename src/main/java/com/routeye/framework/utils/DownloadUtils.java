package com.routeye.framework.utils;

import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.support.ui.FluentWait;

import com.routeye.framework.config.ConfigReader;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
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
 * Helpers for tests that download files (exports).
 *
 * DriverFactory points Chrome's download folder at dir(), so a test can
 * clean() it, trigger a download, then waitForFile(...) and inspect what
 * arrived. Each thread gets its own folder, so parallel tests never see
 * each other's downloads.
 */
public final class DownloadUtils {

    private DownloadUtils() {
    }

    /**
     * The download folder (created if missing). One folder for the whole run: BaseTest starts a
     * single browser for the whole suite, so DriverFactory (which tells Chrome where to save) and
     * the tests (which look for the file) must agree on it whichever thread they run on.
     */
    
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
    
    public static Path dir() {
        Path dir = Paths.get(System.getProperty("user.dir"), "test-output", "downloads").toAbsolutePath();
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new RuntimeException("Unable to create download folder " + dir, e);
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



    /** Deletes what it can in the download folder (a file another program has open stays). */
    public static void clean() {
        try (Stream<Path> files = Files.list(dir())) {
            files.filter(Files::isRegularFile).forEach(path -> path.toFile().delete());
        } catch (IOException e) {
            throw new RuntimeException("Unable to clean download folder", e);
        }
    }

    /** Names of the files in the download folder right now. */
    public static Set<String> snapshot() {
        Set<String> names = new HashSet<>();
        File[] files = dir().toFile().listFiles(File::isFile);
        if (files != null) {
            for (File file : files) {
                names.add(file.getName());
            }
        }
        return names;
    }

    /**
     * Waits for a NEW finished download with one of the given extensions.
     * Files whose names are in alreadyThere are ignored, so an old file that
     * couldn't be deleted (e.g. a PDF still open in Acrobat) is never
     * mistaken for the one just downloaded.
     * "Finished" means the file is non-empty and its size has stopped
     * changing between two checks (so half-written files and Chrome's
     * .crdownload temp files are never returned).
     *
     * @return the downloaded file, or null if none arrived in time
     */
    public static File waitForFile(int timeoutSeconds, Set<String> alreadyThere, String... extensions) {
        long[] lastSize = {-1};
        FluentWait<Path> wait = new FluentWait<>(dir())
                .withTimeout(Duration.ofSeconds(timeoutSeconds))
                .pollingEvery(Duration.ofMillis(500));
        try {
            return wait.until(folder -> {
                File candidate = findFile(folder, alreadyThere, extensions);
                if (candidate == null) {
                    return null;
                }
                long size = candidate.length();
                boolean settled = size > 0 && size == lastSize[0];
                lastSize[0] = size;
                return settled ? candidate : null;
            });
        } catch (TimeoutException e) {
            return null;
        }
    }

    /** True if the file's first bytes are the given text (e.g. "%PDF"). */
    public static boolean startsWith(File file, String text) {
        byte[] expected = text.getBytes(StandardCharsets.ISO_8859_1);
        try (InputStream in = Files.newInputStream(file.toPath())) {
            return java.util.Arrays.equals(in.readNBytes(expected.length), expected);
        } catch (IOException e) {
            return false;
        }
    }

    /** Number of lines in a text file (e.g. a CSV: header + data rows). */
    public static int lineCount(File file) {
        try {
            List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.ISO_8859_1);
            return lines.size();
        } catch (IOException e) {
            return 0;
        }
    }

    /** Lists what is in the download folder (for diagnosing a missing download). */
    public static String describeDir() {
        File[] files = dir().toFile().listFiles(File::isFile);
        if (files == null || files.length == 0) {
            return "(empty)";
        }
        StringBuilder sb = new StringBuilder();
        for (File file : files) {
            sb.append(file.getName()).append(" [").append(file.length()).append(" bytes] ");
        }
        return sb.toString().trim();
    }

    private static File findFile(Path folder, Set<String> ignore, String[] extensions) {
        File[] files = folder.toFile().listFiles(File::isFile);
        if (files == null) {
            return null;
        }
        for (File file : files) {
            if (ignore.contains(file.getName())) {
                continue;
            }
            String name = file.getName().toLowerCase();
            for (String extension : extensions) {
                if (name.endsWith(extension)) {
                    return file;
                }
            }
        }
        return null;
    }
}



