package com.routeye.framework.utils;

import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.support.ui.FluentWait;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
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
    public static Path dir() {
        Path dir = Paths.get(System.getProperty("user.dir"), "test-output", "downloads").toAbsolutePath();
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new RuntimeException("Unable to create download folder " + dir, e);
        }
        return dir;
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



