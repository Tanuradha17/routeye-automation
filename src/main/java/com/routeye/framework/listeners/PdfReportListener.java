package com.routeye.framework.listeners;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.testng.IReporter;
import org.testng.ISuite;
import org.testng.ISuiteResult;
import org.testng.ITestNGListener;
import org.testng.ITestResult;
import org.testng.Reporter;
import org.testng.xml.XmlSuite;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes a PDF with every test case of the run and its result, when the run finishes.
 *
 * The PDF has a summary (totals, date, time taken), a line per class, and then every test case with its
 * result (PASS / FAIL / SKIP), its time, the reason for a failure or skip, and the lines the test printed
 * with Reporter.log. It is saved as  test-output/Test-Report-yyyyMMdd-HHmmss.pdf  and also as
 * test-output/Test-Report-latest.pdf (the newest run).
 *
 * It is registered through META-INF/services/org.testng.ITestNGListener, so it runs for every TestNG run
 * (a single class, a suite file, the whole project) without any change to the tests or the suite files.
 */
public class PdfReportListener implements IReporter, ITestNGListener {

    private static final int[] GREEN = {0, 128, 0};
    private static final int[] RED = {200, 0, 0};
    private static final int[] ORANGE = {220, 120, 0};
    private static final int[] GREY = {90, 90, 90};
    private static final int[] BLACK = {0, 0, 0};
    private static final int[] BLUE = {31, 58, 138};

    @Override
    public void generateReport(List<XmlSuite> xmlSuites, List<ISuite> suites, String outputDirectory) {
        try {
            List<ITestResult> all = new ArrayList<>();
            for (ISuite suite : suites) {
                for (ISuiteResult suiteResult : suite.getResults().values()) {
                    all.addAll(suiteResult.getTestContext().getPassedTests().getAllResults());
                    all.addAll(suiteResult.getTestContext().getFailedTests().getAllResults());
                    all.addAll(suiteResult.getTestContext().getSkippedTests().getAllResults());
                }
            }
            if (all.isEmpty()) {
                return;
            }
            all.sort(Comparator.comparingLong(ITestResult::getStartMillis));

            File dir = new File(outputDirectory);
            dir.mkdirs();
            String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
            Path file = new File(dir, "Test-Report-" + stamp + ".pdf").toPath();
            write(all, file.toFile());
            Files.copy(file, new File(dir, "Test-Report-latest.pdf").toPath(), StandardCopyOption.REPLACE_EXISTING);
            System.out.println("[pdf report] saved: " + file.toAbsolutePath());
        } catch (Exception | LinkageError e) {
            System.out.println("[pdf report] could not create the PDF: " + e);
        }
    }

    // ------------------------------------------------------------------ content

    private void write(List<ITestResult> results, File target) throws IOException {
        int passed = 0;
        int failed = 0;
        int skipped = 0;
        long first = Long.MAX_VALUE;
        long last = 0;
        Map<String, int[]> perClass = new LinkedHashMap<>();
        for (ITestResult r : results) {
            String cls = simpleClass(r);
            int[] counts = perClass.computeIfAbsent(cls, k -> new int[3]);
            switch (r.getStatus()) {
                case ITestResult.SUCCESS:
                    passed++;
                    counts[0]++;
                    break;
                case ITestResult.FAILURE:
                    failed++;
                    counts[1]++;
                    break;
                default:
                    skipped++;
                    counts[2]++;
            }
            first = Math.min(first, r.getStartMillis());
            last = Math.max(last, r.getEndMillis());
        }

        try (PDDocument doc = new PDDocument()) {
            Pdf pdf = new Pdf(doc);
            pdf.text("Routeye Automation - Test Report", PDType1Font.HELVETICA_BOLD, 18, BLUE, 0);
            pdf.gap(4);
            pdf.text("Run: " + new SimpleDateFormat("dd MMM yyyy, HH:mm:ss").format(new Date(first))
                    + "     Time taken: " + seconds(last - first), PDType1Font.HELVETICA, 10, GREY, 0);
            pdf.gap(8);
            pdf.text("Total " + results.size() + "     Passed " + passed + "     Failed " + failed
                    + "     Skipped " + skipped, PDType1Font.HELVETICA_BOLD, 12,
                    failed > 0 ? RED : GREEN, 0);
            pdf.gap(10);

            pdf.text("Results by class", PDType1Font.HELVETICA_BOLD, 12, BLACK, 0);
            pdf.gap(3);
            for (Map.Entry<String, int[]> e : perClass.entrySet()) {
                int[] c = e.getValue();
                pdf.text(e.getKey() + "  -  passed " + c[0] + ", failed " + c[1] + ", skipped " + c[2],
                        PDType1Font.HELVETICA, 10, c[1] > 0 ? RED : BLACK, 10);
            }
            pdf.gap(12);

            String currentClass = "";
            int number = 0;
            for (ITestResult r : results) {
                String cls = simpleClass(r);
                if (!cls.equals(currentClass)) {
                    currentClass = cls;
                    pdf.gap(8);
                    pdf.text(cls, PDType1Font.HELVETICA_BOLD, 13, BLUE, 0);
                    pdf.gap(4);
                }
                number++;
                String status = r.getStatus() == ITestResult.SUCCESS ? "PASS"
                        : r.getStatus() == ITestResult.FAILURE ? "FAIL" : "SKIP";
                int[] color = r.getStatus() == ITestResult.SUCCESS ? GREEN
                        : r.getStatus() == ITestResult.FAILURE ? RED : ORANGE;
                String description = r.getMethod().getDescription();
                String title = (description == null || description.isEmpty()) ? r.getName() : description;
                pdf.text(status + "   " + number + ". " + title + "   (" + seconds(r.getEndMillis() - r.getStartMillis()) + ")",
                        PDType1Font.HELVETICA_BOLD, 10, color, 0);

                if (r.getStatus() != ITestResult.SUCCESS && r.getThrowable() != null) {
                    String message = String.valueOf(r.getThrowable().getMessage());
                    if (message.equals("null") || message.isEmpty()) {
                        message = r.getThrowable().toString();
                    }
                    pdf.block(message, PDType1Font.HELVETICA, 9, color, 18, 14);
                }
                List<String> output = Reporter.getOutput(r);
                if (output != null && !output.isEmpty()) {
                    pdf.block(String.join("\n", output), PDType1Font.HELVETICA, 8, GREY, 18, 10);
                }
                pdf.gap(5);
            }
            pdf.finish();
            doc.save(target);
        }
    }

    private static String simpleClass(ITestResult r) {
        String name = r.getTestClass().getName();
        return name.substring(name.lastIndexOf('.') + 1);
    }

    private static String seconds(long millis) {
        return String.format("%.1f s", Math.max(0, millis) / 1000.0);
    }

    // ------------------------------------------------------------------ PDF writing

    /** Writes wrapped text down the pages (A4, portrait), starting a new page when one is full. */
    private static final class Pdf {
        private static final float MARGIN = 40;
        private final PDDocument doc;
        private PDPage page;
        private PDPageContentStream out;
        private float y;
        private int pageNumber = 0;

        Pdf(PDDocument doc) throws IOException {
            this.doc = doc;
            newPage();
        }

        private void newPage() throws IOException {
            if (out != null) {
                footer();
                out.close();
            }
            page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            pageNumber++;
            out = new PDPageContentStream(doc, page);
            y = page.getMediaBox().getHeight() - MARGIN;
        }

        private void footer() throws IOException {
            out.beginText();
            out.setFont(PDType1Font.HELVETICA, 8);
            out.setNonStrokingColor(GREY[0], GREY[1], GREY[2]);
            out.newLineAtOffset(page.getMediaBox().getWidth() / 2 - 15, 22);
            out.showText("Page " + pageNumber);
            out.endText();
        }

        void gap(float points) throws IOException {
            y -= points;
            if (y < MARGIN) {
                newPage();
            }
        }

        void text(String text, PDFont font, float size, int[] color, float indent) throws IOException {
            for (String line : wrap(clean(text), font, size, page.getMediaBox().getWidth() - 2 * MARGIN - indent)) {
                put(line, font, size, color, indent);
            }
        }

        /** A multi-line block (a failure message or logged lines), at most {@code maxLines} lines. */
        void block(String text, PDFont font, float size, int[] color, float indent, int maxLines) throws IOException {
            List<String> lines = new ArrayList<>();
            for (String part : clean(text).split("\n")) {
                lines.addAll(wrap(part, font, size, page.getMediaBox().getWidth() - 2 * MARGIN - indent));
            }
            int shown = Math.min(lines.size(), maxLines);
            for (int i = 0; i < shown; i++) {
                put(lines.get(i), font, size, color, indent);
            }
            if (lines.size() > shown) {
                put("... (" + (lines.size() - shown) + " more lines not shown)", font, size, color, indent);
            }
        }

        private void put(String line, PDFont font, float size, int[] color, float indent) throws IOException {
            float lead = size + 3;
            if (y - lead < MARGIN) {
                newPage();
            }
            y -= lead;
            out.beginText();
            out.setFont(font, size);
            out.setNonStrokingColor(color[0], color[1], color[2]);
            out.newLineAtOffset(MARGIN + indent, y);
            out.showText(line);
            out.endText();
        }

        void finish() throws IOException {
            footer();
            out.close();
            out = null;
        }

        /** Keeps only characters the standard PDF font can draw. */
        private static String clean(String s) {
            StringBuilder b = new StringBuilder();
            for (char c : s.replace("\t", "    ").replace("\r", "").toCharArray()) {
                if (c == '\n' || (c >= 32 && c < 127)) {
                    b.append(c);
                } else if (c >= 160 && c <= 255) {
                    b.append(c);
                } else {
                    b.append('?');
                }
            }
            return b.toString();
        }

        private static List<String> wrap(String text, PDFont font, float size, float width) throws IOException {
            List<String> lines = new ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (String word : text.split(" ")) {
                String candidate = line.length() == 0 ? word : line + " " + word;
                if (font.getStringWidth(candidate) / 1000 * size <= width) {
                    line = new StringBuilder(candidate);
                    continue;
                }
                if (line.length() > 0) {
                    lines.add(line.toString());
                    line = new StringBuilder();
                }
                // a word longer than the line is cut into pieces
                String rest = word;
                while (font.getStringWidth(rest) / 1000 * size > width && rest.length() > 1) {
                    int cut = rest.length() - 1;
                    while (cut > 1 && font.getStringWidth(rest.substring(0, cut)) / 1000 * size > width) {
                        cut--;
                    }
                    lines.add(rest.substring(0, cut));
                    rest = rest.substring(cut);
                }
                line = new StringBuilder(rest);
            }
            lines.add(line.toString());
            return lines;
        }
    }
}
