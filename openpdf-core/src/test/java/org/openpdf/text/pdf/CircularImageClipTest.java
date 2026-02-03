package org.openpdf.text.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import javax.imageio.ImageIO;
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

    /**
     * A SQUARE-clipped image must emit a {@code re} (rectangle path) operator
     * immediately before {@code W}.  This distinguishes the clip rectangle from
     * table-border rectangles in the same stream, which are followed by {@code S}
     * (stroke), not {@code W}.
     */
    @Test
    void squareClipInjectsSquarePathAndClipOperator() throws Exception {
        byte[] pdfBytes = generateSingleImagePdf(Image.ClipShape.SQUARE);
        String content = extractPageContentStream(pdfBytes);

        List<String> ops = tokenize(content);

        assertThat(ops)
                .as("clip operator W must appear in the content stream for a SQUARE clip")
                .contains("W");

        int wIdx = ops.indexOf("W");

        assertThat(ops.get(wIdx - 1))
                .as("the path operator immediately before W must be 're' (rectangle) for a SQUARE clip")
                .isEqualTo("re");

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

    /**
     * A square-clipped image inside a {@link PdfPCell} must produce a valid
     * PDF that carries the clip operator through the table render path.
     */
    @Test
    void squareClipInsidePdfPCellProducesValidPdfWithClip() throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document();
        PdfWriter.getInstance(doc, baos);
        doc.open();

        Image img = Image.getInstance(TEST_IMAGE);
        img.setClipShape(Image.ClipShape.SQUARE);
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
                    .as("clip operator must survive the PdfPCell -> PdfPRow render path for SQUARE")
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

        long plainMs   = time(() -> generateTablePdf(source, null,                    count));
        long circleMs  = time(() -> generateTablePdf(source, Image.ClipShape.CIRCLE,   count));
        long ellipseMs = time(() -> generateTablePdf(source, Image.ClipShape.ELLIPSE,  count));
        long squareMs  = time(() -> generateTablePdf(source, Image.ClipShape.SQUARE,   count));

        System.out.printf("[PerfTest] %d images — plain: %d ms | circle: %d ms | ellipse: %d ms | square: %d ms%n",
                count, plainMs, circleMs, ellipseMs, squareMs);

        Path out = Path.of("target", "circular-clip-perf");
        Files.createDirectories(out);
        Files.write(out.resolve("100-plain.pdf"),         generateTablePdf(source, null,                    count));
        Files.write(out.resolve("100-ellipse-clip.pdf"),  generateTablePdf(source, Image.ClipShape.ELLIPSE, count));
        Files.write(out.resolve("100-square-clip.pdf"),   generateTablePdf(source, Image.ClipShape.SQUARE,  count));
    }

    /**
     * Head-to-head: native PDF clip path vs the BufferedImage workaround.
     * <p>The workaround is the textbook alternative when no native clip exists:
     * for every image it decodes to {@link BufferedImage}, clips with
     * {@link Graphics2D#setClip} using an {@link Ellipse2D}, and re-encodes
     * to PNG — two codec round-trips and O(w×h) pixel writes per image.</p>
     * <p>The native path emits a handful of float literals into the PDF
     * content stream; no pixel work happens at all.</p>
     */
    @Test
    void performanceBufferedWorkaroundVsNative() throws Exception {
        int count = 100;
        int size  = 80;

        Image            nativeSource   = Image.getInstance(TEST_IMAGE);
        BufferedImage    bufferedSource = ImageIO.read(new File(TEST_IMAGE));

        // warm up both paths (class loading, JIT, codec initialisation)
        generateTablePdf(nativeSource, Image.ClipShape.CIRCLE, count);
        generateTablePdfBufferedWorkaround(bufferedSource, size, count);

        long nativeMs     = time(() -> generateTablePdf(nativeSource, Image.ClipShape.CIRCLE, count));
        long workaroundMs = time(() -> generateTablePdfBufferedWorkaround(bufferedSource, size, count));

        double speedup = workaroundMs > 0 ? (double) workaroundMs / nativeMs : 0;
        System.out.printf("[PerfCompare] %d circle-clipped images%n"
                        + "              native clip path      : %d ms%n"
                        + "              BufferedImage workaround: %d ms%n"
                        + "              speedup               : %.1fx%n",
                count, nativeMs, workaroundMs, speedup);

        // native must never be slower than the workaround (generous 2× fudge for CI jitter)
        assertThat(nativeMs)
                .as("native clip must not be slower than the BufferedImage workaround")
                .isLessThanOrEqualTo(workaroundMs * 2);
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

    /**
     * Generates a PDF the slow way: each image is clipped entirely in Java
     * (decode → Graphics2D Ellipse2D clip → re-encode to PNG) before being
     * handed to OpenPDF.  This is the workaround that the native clip path
     * is designed to replace.
     */
    private static byte[] generateTablePdfBufferedWorkaround(BufferedImage source, int size, int count) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document();
        PdfWriter.getInstance(doc, baos);
        doc.open();

        PdfPTable table = new PdfPTable(3);
        table.setWidthPercentage(100);

        for (int i = 0; i < count; i++) {
            // clip in pixel space
            BufferedImage clipped = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2d = clipped.createGraphics();
            g2d.setClip(new Ellipse2D.Float(0, 0, size, size));
            g2d.drawImage(source, 0, 0, size, size, null);
            g2d.dispose();

            // re-encode → Image → cell
            ByteArrayOutputStream pngOut = new ByteArrayOutputStream();
            ImageIO.write(clipped, "png", pngOut);
            Image img = Image.getInstance(pngOut.toByteArray());
            img.scaleAbsolute(size, size);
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
