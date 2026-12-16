package com.routeye.framework.utils;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Reads the text out of a downloaded export (PDF, Excel .xlsx or CSV) so a
 * test can check that the data shown on the list page is really in the file.
 * If a file can't be opened as the format its extension claims, read()
 * throws - which also means the export itself is broken.
 */
public final class FileContent {

    private FileContent() {
    }

    /** All the text in the file. */
    public static String read(File file) throws IOException {
        String name = file.getName().toLowerCase();
        if (name.endsWith(".pdf")) {
            return readPdf(file);
        }
        if (name.endsWith(".xlsx")) {
            return readXlsx(file);
        }
        if (name.endsWith(".xls")) {
            throw new IOException("Old .xls files can't be read; the export should be .xlsx");
        }
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    /**
     * Returns the expected values that are NOT in the text (empty list = all found).
     * Whitespace is ignored, and a value counts as found if the whole value
     * is there or - because PDF cells can wrap onto several lines - if every
     * word of it is there.
     */
    public static List<String> missingValues(String text, String... expected) {
        String normalized = text.replaceAll("\\s+", " ");
        List<String> missing = new ArrayList<>();
        for (String value : expected) {
            if (!containsValue(normalized, value)) {
                missing.add(value);
            }
        }
        return missing;
    }

    private static boolean containsValue(String normalized, String value) {
        if (normalized.contains(value)) {
            return true;
        }
        for (String word : value.trim().split("\\s+")) {
            if (!normalized.contains(word)) {
                return false;
            }
        }
        return true;
    }

    private static String readPdf(File file) throws IOException {
        try (PDDocument document = PDDocument.load(file)) {
            return new PDFTextStripper().getText(document);
        }
    }

    /** An .xlsx is a zip of XML files; the cell text lives in sharedStrings.xml and the sheets. */
    private static String readXlsx(File file) throws IOException {
        StringBuilder text = new StringBuilder();
        try (ZipFile zip = new ZipFile(file)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                boolean holdsCellText = name.equals("xl/sharedStrings.xml")
                        || (name.startsWith("xl/worksheets/") && name.endsWith(".xml"));
                if (holdsCellText) {
                    try (InputStream in = zip.getInputStream(entry)) {
                        String xml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                        text.append(xml.replaceAll("<[^>]+>", "\n")).append('\n');
                    }
                }
            }
        }
        return text.toString()
                .replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&apos;", "'")
                .replace("&amp;", "&");
    }
}