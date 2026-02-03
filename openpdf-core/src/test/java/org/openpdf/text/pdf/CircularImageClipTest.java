package org.openpdf.text.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.openpdf.text.Document;
import org.openpdf.text.Image;

/**
 * TDD test suite for the native circular-image-clip feature.
 *
 * <p>Tests are ordered by intent:
 * <ol>
 *   <li>Core clip-operator presence (CIRCLE, ELLIPSE) — these fail first.</li>
 *   <li>Regression guard: plain images must not acquire a clip operator.</li>
 *   <li>Integration: clip inside a {@link PdfPCell} (the real profile-icon use case).</li>
 * </ol>
 */
class CircularImageClipTest {

    private static final String TEST_IMAGE = "src/test/resources/imageTest/ImageTest.png";

    // ── core TDD assertions ──────────────────────────────────────────────

    /**
     * A CIRCLE-clipped image must cause the PDF clip operator {@code W}
     * followed by the end-path operator {@code n} to appear in the page
     * content stream.
     * <p>Without the implementation in {@code PdfContentByte.addImage} this
     * assertion fails because a plain {@code q / cm / Do / Q} is emitted.</p>
     */
    @Test
    void circleClipInjectsClipOperatorIntoContentStream() throws Exception {
        byte[] pdfBytes = generateSingleImagePdf(Image.ClipShape.CIRCLE);
        String content = extractPageContentStream(pdfBytes);

        List<String> ops = tokenize(content);

        assertThat(ops)
                .as("clip operator W must appear in the content stream for a CIRCLE clip")
                .contains("W");

        int wIdx = ops.indexOf("W");
        assertThat(ops.get(wIdx + 1))
                .as("W must be immediately followed by n (end-path)")
                .isEqualTo("n");
    }

    /**
     * An ELLIPSE-clipped image must likewise produce {@code W n}.
     */
    @Test
    void ellipseClipInjectsClipOperatorIntoContentStream() throws Exception {
        byte[] pdfBytes = generateSingleImagePdf(Image.ClipShape.ELLIPSE);
        String content = extractPageContentStream(pdfBytes);

        List<String> ops = tokenize(content);

        assertThat(ops)
                .as("clip operator W must appear in the content stream for an ELLIPSE clip")
                .contains("W");

        int wIdx = ops.indexOf("W");
        assertThat(ops.get(wIdx + 1))
                .as("W must be immediately followed by n (end-path)")
                .isEqualTo("n");
    }

    // ── regression guard ─────────────────────────────────────────────────

    /**
     * A plain image (no clip shape set) must NOT emit a {@code W} operator.
     * If this fails after the feature ships, something is emitting spurious clips.
     */
    @Test
    void plainImageHasNoClipOperator() throws Exception {
        byte[] pdfBytes = generateSingleImagePdf(null);
        String content = extractPageContentStream(pdfBytes);

        assertThat(tokenize(content))
                .as("a plain image must not produce a clip operator")
                .doesNotContain("W");
    }

    // ── integration: clip inside a table cell ────────────────────────────

    /**
     * A circle-clipped image placed inside a {@link PdfPCell} (the canonical
     * profile-icon-in-table scenario) must:
     * <ol>
     *   <li>Produce a structurally valid PDF (PdfReader parses without error).</li>
     *   <li>Carry the {@code W} clip operator in the rendered content stream.</li>
     * </ol>
     */
    @Test
    void circleClipInsidePdfPCellProducesValidPdfWithClip() throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document();
        PdfWriter.getInstance(doc, baos);
        doc.open();

        Image img = Image.getInstance(TEST_IMAGE);
        img.setClipShape(Image.ClipShape.CIRCLE);
        img.scaleAbsolute(100, 100);

        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(50);
        table.addCell(new PdfPCell(img, true));
        doc.add(table);
        doc.close();

        byte[] pdfBytes = baos.toByteArray();

        try (PdfReader reader = new PdfReader(new ByteArrayInputStream(pdfBytes))) {
            assertThat(reader.getNumberOfPages()).isEqualTo(1);

            String content = new String(reader.getPageContent(1), StandardCharsets.ISO_8859_1);
            assertThat(tokenize(content))
                    .as("clip operator must survive the PdfPCell -> PdfPRow render path")
                    .contains("W");
        }
    }

    // ── stress + performance ─────────────────────────────────────────────

    /**
     * Generates a 100-image, 3-column table with CIRCLE clip and verifies
     * that every page of the resulting multi-page PDF carries at least one
     * {@code W} clip operator.  The PDF is also written to {@code target/}
     * for manual visual inspection.
     */
    @Test
    void stressTest100CircularImagesEveryPageHasClipOperator() throws Exception {
        Image source = Image.getInstance(TEST_IMAGE);
        byte[] pdfBytes = generateTablePdf(source, Image.ClipShape.CIRCLE, 100);

        Path out = Path.of("target", "circular-clip-perf");
        Files.createDirectories(out);
        Files.write(out.resolve("100-circle-clip.pdf"), pdfBytes);

        try (PdfReader reader = new PdfReader(new ByteArrayInputStream(pdfBytes))) {
            int pages = reader.getNumberOfPages();
            assertThat(pages).isGreaterThan(1);

            for (int p = 1; p <= pages; p++) {
                String content = new String(reader.getPageContent(p), StandardCharsets.ISO_8859_1);
                assertThat(tokenize(content))
                        .as("page %d must contain clip operator W", p)
                        .contains("W");
            }
        }
    }

    /**
     * Timing comparison: plain vs CIRCLE vs ELLIPSE, each generating 100
     * images.  No timing assertion is made (avoids CI flakiness); the logged
     * numbers feed the Performance Baseline section of CHANGES_REPORT.
     * All three PDFs are written to {@code target/} for side-by-side comparison.
     */
    @Test
    void performanceNativeClipOverheadMeasurement() throws Exception {
        Image source = Image.getInstance(TEST_IMAGE);
        int count = 100;

        // warm up class-loading / JIT
        generateTablePdf(source, null, count);

        long plainMs  = time(() -> generateTablePdf(source, null,                   count));
        long circleMs = time(() -> generateTablePdf(source, Image.ClipShape.CIRCLE,  count));
        long ellipseMs= time(() -> generateTablePdf(source, Image.ClipShape.ELLIPSE, count));

        System.out.printf("[PerfTest] %d images — plain: %d ms | circle: %d ms | ellipse: %d ms%n",
                count, plainMs, circleMs, ellipseMs);

        Path out = Path.of("target", "circular-clip-perf");
        Files.createDirectories(out);
        Files.write(out.resolve("100-plain.pdf"),         generateTablePdf(source, null,                   count));
        Files.write(out.resolve("100-ellipse-clip.pdf"),  generateTablePdf(source, Image.ClipShape.ELLIPSE, count));
    }

    // ── helpers ──────────────────────────────────────────────────────────

    /**
     * Generates a single-page PDF containing one image (optionally clipped)
     * placed in a one-column {@link PdfPTable}.  {@code clipShape == null}
     * means no clip is applied.
     */
    private static byte[] generateSingleImagePdf(Image.ClipShape clipShape) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document();
        PdfWriter.getInstance(doc, baos);
        doc.open();

        Image img = Image.getInstance(TEST_IMAGE);
        if (clipShape != null) {
            img.setClipShape(clipShape);
        }
        img.scaleAbsolute(100, 100);

        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(50);
        table.addCell(new PdfPCell(img, true));
        doc.add(table);
        doc.close();

        return baos.toByteArray();
    }

    /**
     * Reads the decompressed page-1 content stream from raw PDF bytes.
     */
    private static String extractPageContentStream(byte[] pdfBytes) throws Exception {
        try (PdfReader reader = new PdfReader(new ByteArrayInputStream(pdfBytes))) {
            return new String(reader.getPageContent(1), StandardCharsets.ISO_8859_1);
        }
    }

    /**
     * Splits a PDF content stream into whitespace-delimited tokens.
     * Sufficient for operator-level assertions; intentionally ignores
     * PDF string/array literals that do not appear in our simple test pages.
     */
    private static List<String> tokenize(String contentStream) {
        return Arrays.asList(contentStream.trim().split("\\s+"));
    }

    /**
     * Generates a multi-image PDF: {@code count} copies of {@code source}
     * arranged in a 3-column {@link PdfPTable}.  {@code clipShape == null}
     * means no clip is applied.
     */
    private static byte[] generateTablePdf(Image source, Image.ClipShape clipShape, int count) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document();
        PdfWriter.getInstance(doc, baos);
        doc.open();

        PdfPTable table = new PdfPTable(3);
        table.setWidthPercentage(100);

        for (int i = 0; i < count; i++) {
            Image img = Image.getInstance(source);
            if (clipShape != null) {
                img.setClipShape(clipShape);
            }
            img.scaleAbsolute(80, 80);
            table.addCell(new PdfPCell(img, true));
        }

        doc.add(table);
        doc.close();
        return baos.toByteArray();
    }

    /** Runs {@code task}, returns elapsed wall-clock milliseconds. */
    private static long time(PdfGeneratorTask task) throws Exception {
        long start = System.nanoTime();
        task.run();
        return (System.nanoTime() - start) / 1_000_000;
    }

    @FunctionalInterface
    private interface PdfGeneratorTask {
        void run() throws Exception;
    }
}
