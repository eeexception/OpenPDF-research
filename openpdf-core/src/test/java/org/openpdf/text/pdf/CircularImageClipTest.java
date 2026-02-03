package org.openpdf.text.pdf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.data.Offset.offset;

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
     * A CIRCLE-clipped image must:
     * <ol>
     *   <li>Actually render ({@code Do} present).</li>
     *   <li>Emit a curve-based clip path: {@code c} (curveTo) immediately before {@code W}.</li>
     *   <li>End the clip path with {@code n} immediately after {@code W}.</li>
     * </ol>
     */
    @Test
    void circleClipInjectsClipOperatorIntoContentStream() throws Exception {
        byte[] pdfBytes = generateSingleImagePdf(Image.ClipShape.CIRCLE);
        String content = extractPageContentStream(pdfBytes);

        List<String> ops = tokenize(content);

        assertThat(ops)
                .as("the image must actually be rendered (Do = paint XObject)")
                .contains("Do");

        assertThat(ops)
                .as("clip operator W must appear in the content stream for a CIRCLE clip")
                .contains("W");

        int wIdx = ops.indexOf("W");

        assertThat(ops.get(wIdx - 1))
                .as("the path operator immediately before W must be 'c' (curveTo) for a CIRCLE clip")
                .isEqualTo("c");

        assertThat(ops.get(wIdx + 1))
                .as("W must be immediately followed by n (end-path)")
                .isEqualTo("n");
    }

    /**
     * An ELLIPSE-clipped image must:
     * <ol>
     *   <li>Actually render ({@code Do} present).</li>
     *   <li>Emit a curve-based clip path: {@code c} (curveTo) immediately before {@code W}.</li>
     *   <li>End the clip path with {@code n} immediately after {@code W}.</li>
     * </ol>
     */
    @Test
    void ellipseClipInjectsClipOperatorIntoContentStream() throws Exception {
        byte[] pdfBytes = generateSingleImagePdf(Image.ClipShape.ELLIPSE);
        String content = extractPageContentStream(pdfBytes);

        List<String> ops = tokenize(content);

        assertThat(ops)
                .as("the image must actually be rendered (Do = paint XObject)")
                .contains("Do");

        assertThat(ops)
                .as("clip operator W must appear in the content stream for an ELLIPSE clip")
                .contains("W");

        int wIdx = ops.indexOf("W");

        assertThat(ops.get(wIdx - 1))
                .as("the path operator immediately before W must be 'c' (curveTo) for an ELLIPSE clip")
                .isEqualTo("c");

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
                .as("the image must actually be rendered (Do = paint XObject)")
                .contains("Do");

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
     * A plain image (no clip shape set) must render normally and must NOT
     * emit a {@code W} clip operator.
     * <p>Two assertions, not one: {@code Do} (paint XObject) confirms the
     * image is actually in the stream — without it the {@code W}-absence
     * check would pass vacuously on an empty page.</p>
     */
    @Test
    void plainImageHasNoClipOperator() throws Exception {
        byte[] pdfBytes = generateSingleImagePdf(Image.ClipShape.NONE);
        String content = extractPageContentStream(pdfBytes);

        List<String> ops = tokenize(content);

        assertThat(ops)
                .as("the image must actually be rendered (Do = paint XObject)")
                .contains("Do");

        assertThat(ops)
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
            List<String> ops = tokenize(content);

            assertThat(ops)
                    .as("the image must actually be rendered (Do = paint XObject)")
                    .contains("Do");

            assertThat(ops)
                    .as("clip operator must survive the PdfPCell -> PdfPRow render path")
                    .contains("W");

            int wIdx = ops.indexOf("W");
            assertThat(ops.get(wIdx - 1))
                    .as("path operator before W must be 'c' (curveTo) for CIRCLE inside PdfPCell")
                    .isEqualTo("c");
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
            List<String> ops = tokenize(content);

            assertThat(ops)
                    .as("the image must actually be rendered (Do = paint XObject)")
                    .contains("Do");

            assertThat(ops)
                    .as("clip operator must survive the PdfPCell -> PdfPRow render path for SQUARE")
                    .contains("W");

            int wIdx = ops.indexOf("W");
            assertThat(ops.get(wIdx - 1))
                    .as("path operator before W must be 're' (rectangle) for SQUARE inside PdfPCell")
                    .isEqualTo("re");
        }
    }

    // ── edge cases ───────────────────────────────────────────────────────

    /**
     * {@link Image#setClipShape} must reject {@code null}.  Without a guard
     * the field becomes {@code null}, {@code null != NONE} is {@code true} in
     * {@code PdfContentByte}, and the code silently falls into the ELLIPSE
     * branch.
     */
    @Test
    void setClipShapeRejectsNull() throws Exception {
        Image img = Image.getInstance(TEST_IMAGE);
        assertThatThrownBy(() -> img.setClipShape(null))
                .isInstanceOf(NullPointerException.class);
    }

    /**
     * For a non-square image the CIRCLE radius must be {@code min(|a|,|d|)/2},
     * not {@code max}.  All other tests use square images, so a max-vs-min bug
     * would go undetected there.
     * <p>The test extracts the actual {@code cm} matrix and the {@code m}
     * (moveTo) that opens the circle path, then verifies the moveTo
     * coordinates match {@code (cx + r, cy)} where
     * {@code r = min(|a|,|d|)/2}.</p>
     */
    @Test
    void circleClipOnNonSquareImageUsesMinDimension() throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document();
        PdfWriter.getInstance(doc, baos);
        doc.open();

        Image img = Image.getInstance(TEST_IMAGE);
        img.setClipShape(Image.ClipShape.CIRCLE);
        img.scaleAbsolute(200, 100); // 2:1 — min dimension is height

        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(50);
        table.addCell(new PdfPCell(img, true));
        doc.add(table);
        doc.close();

        List<String> ops = tokenize(extractPageContentStream(baos.toByteArray()));

        int wIdx  = ops.indexOf("W");
        int qIdx  = lastIndexBefore(ops, "q", wIdx);
        int mIdx  = firstIndexBetween(ops, "m", qIdx, wIdx);
        int cmIdx = firstIndexAfter(ops, "cm", wIdx);

        // cm matrix layout: a b c d e f cm
        float a = Float.parseFloat(ops.get(cmIdx - 6));
        float d = Float.parseFloat(ops.get(cmIdx - 3));
        float e = Float.parseFloat(ops.get(cmIdx - 2));
        float f = Float.parseFloat(ops.get(cmIdx - 1));

        // Precondition: the rendered image is genuinely non-square
        float widthHeightDiff = Math.abs(Math.abs(a) - Math.abs(d));
        assertThat(widthHeightDiff).as("test precondition: width and height must differ")
                .isGreaterThan(1.0f);

        // circle(cx, cy, r) opens with moveTo(cx + r, cy)
        float moveToX = Float.parseFloat(ops.get(mIdx - 2));
        float moveToY = Float.parseFloat(ops.get(mIdx - 1));

        float expectedRadius = Math.min(Math.abs(a), Math.abs(d)) / 2;
        float expectedCx     = e + a / 2;
        float expectedCy     = f + d / 2;

        assertThat(moveToX).as("moveTo X must be cx + min-radius, not cx + max-radius")
                .isCloseTo(expectedCx + expectedRadius, offset(0.01f));
        assertThat(moveToY).as("moveTo Y must be cy")
                .isCloseTo(expectedCy, offset(0.01f));
    }

    /**
     * The copy constructor (used by {@link Image#getInstance(Image)} and by
     * {@link PdfPRow} when rotating images) must propagate {@code clipShape}.
     * Mutating the copy must not affect the original.
     */
    @Test
    void copyConstructorPropagatesClipShape() throws Exception {
        Image original = Image.getInstance(TEST_IMAGE);
        original.setClipShape(Image.ClipShape.CIRCLE);

        Image copy = Image.getInstance(original);

        assertThat(copy.getClipShape())
                .as("copy must inherit clipShape from original")
                .isEqualTo(Image.ClipShape.CIRCLE);

        // Mutating the copy must not affect the original (value semantics)
        copy.setClipShape(Image.ClipShape.SQUARE);
        assertThat(original.getClipShape()).isEqualTo(Image.ClipShape.CIRCLE);
        assertThat(copy.getClipShape()).isEqualTo(Image.ClipShape.SQUARE);
    }

    /**
     * Explicitly setting {@link Image.ClipShape#NONE} after a shape was set
     * must suppress the clip path entirely.  Ensures the setter works as a
     * toggle, not a one-way latch.
     */
    @Test
    void resettingToNoneSuppressesClip() throws Exception {
        Image img = Image.getInstance(TEST_IMAGE);
        img.setClipShape(Image.ClipShape.CIRCLE);
        img.setClipShape(Image.ClipShape.NONE);  // override back

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document();
        PdfWriter.getInstance(doc, baos);
        doc.open();

        img.scaleAbsolute(100, 100);
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(50);
        table.addCell(new PdfPCell(img, true));
        doc.add(table);
        doc.close();

        List<String> ops = tokenize(extractPageContentStream(baos.toByteArray()));

        assertThat(ops).as("image must render").contains("Do");
        assertThat(ops).as("NONE must suppress clip — no W operator").doesNotContain("W");
    }

    // ── visual review ────────────────────────────────────────────────────

    /**
     * Generates a single-page PDF for manual visual verification.
     * Images are placed directly on the page (no table).  A bright-orange
     * rectangle is drawn behind each image so that clipped-away regions —
     * where the image is <em>not</em> painted — show as orange and are
     * immediately visible.
     * <p>All four images use the same source at 120×80 (non-square) so that
     * CIRCLE (inscribed in the short axis) and ELLIPSE (filling both axes)
     * are visually distinct.</p>
     * <p>Output: {@code target/circular-clip-perf/visual-review.pdf}</p>
     */
    @Test
    void generateVisualReviewPdf() throws Exception {
        Image.ClipShape[] shapes = {
                Image.ClipShape.NONE,
                Image.ClipShape.CIRCLE,
                Image.ClipShape.ELLIPSE,
                Image.ClipShape.SQUARE
        };
        String[] labels = {"Plain (no clip)", "CIRCLE", "ELLIPSE", "SQUARE"};

        float imgW   = 120, imgH = 80;
        float gap    = 10;
        float startX = (595.28f - (4 * imgW + 3 * gap)) / 2;  // centred on A4
        float imgY   = 580;                                     // bottom edge of image row
        float labelY = imgY + imgH + 10;                        // label baselines

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document();
        PdfWriter writer = PdfWriter.getInstance(doc, baos);
        doc.open();

        PdfContentByte cb = writer.getDirectContent();
        BaseFont bf = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);

        // --- title + instruction ---
        cb.setFontAndSize(bf, 16);
        cb.beginText();
        cb.setTextMatrix(72, 750);
        cb.showText("Clip Shape Visual Review");
        cb.endText();

        cb.setFontAndSize(bf, 10);
        cb.beginText();
        cb.setTextMatrix(72, 728);
        cb.showText("Orange = background visible through clipped-away regions. All images are 120x80 (non-square).");
        cb.endText();

        // --- per-shape column ---
        for (int i = 0; i < shapes.length; i++) {
            float x = startX + i * (imgW + gap);

            // label
            cb.setFontAndSize(bf, 11);
            cb.beginText();
            cb.setTextMatrix(x, labelY);
            cb.showText(labels[i]);
            cb.endText();

            // orange background — visible wherever the image is clipped away
            cb.setRGBColorFillF(1.0f, 0.65f, 0.0f);
            cb.rectangle(x, imgY, imgW, imgH);
            cb.fill();

            // clipped image painted on top of the orange
            Image img = Image.getInstance(TEST_IMAGE);
            img.setClipShape(shapes[i]);
            cb.addImage(img, imgW, 0, 0, imgH, x, imgY);
        }

        doc.close();

        Path out = Path.of("target", "circular-clip-perf", "visual-review.pdf");
        Files.createDirectories(out.getParent());
        Files.write(out, baos.toByteArray());
        System.out.println("[VisualReview] " + out.toAbsolutePath());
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
                List<String> ops = tokenize(content);
                assertThat(ops)
                        .as("page %d must contain at least one rendered image (Do)", p)
                        .contains("Do");
                assertThat(ops)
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
        generateTablePdf(source, Image.ClipShape.NONE, count);

        long plainMs   = time(() -> generateTablePdf(source, Image.ClipShape.NONE,    count));
        long circleMs  = time(() -> generateTablePdf(source, Image.ClipShape.CIRCLE,   count));
        long ellipseMs = time(() -> generateTablePdf(source, Image.ClipShape.ELLIPSE,  count));
        long squareMs  = time(() -> generateTablePdf(source, Image.ClipShape.SQUARE,   count));

        System.out.printf("[PerfTest] %d images — plain: %d ms | circle: %d ms | ellipse: %d ms | square: %d ms%n",
                count, plainMs, circleMs, ellipseMs, squareMs);

        Path out = Path.of("target", "circular-clip-perf");
        Files.createDirectories(out);
        Files.write(out.resolve("100-plain.pdf"),         generateTablePdf(source, Image.ClipShape.NONE,    count));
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
     * Generates a single-page PDF containing one image clipped to the given
     * shape, placed in a one-column {@link PdfPTable}.  Pass
     * {@link Image.ClipShape#NONE} to suppress clipping.
     */
    private static byte[] generateSingleImagePdf(Image.ClipShape clipShape) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document();
        PdfWriter.getInstance(doc, baos);
        doc.open();

        Image img = Image.getInstance(TEST_IMAGE);
        img.setClipShape(clipShape);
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
     * arranged in a 3-column {@link PdfPTable}.  Pass
     * {@link Image.ClipShape#NONE} to suppress clipping.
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
            img.setClipShape(clipShape);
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

    /** Index of the last occurrence of {@code token} strictly before {@code before}. */
    private static int lastIndexBefore(List<String> ops, String token, int before) {
        for (int i = before - 1; i >= 0; i--) {
            if (ops.get(i).equals(token)) return i;
        }
        throw new AssertionError("token '" + token + "' not found before index " + before);
    }

    /** Index of the first occurrence of {@code token} in the open range (from, to). */
    private static int firstIndexBetween(List<String> ops, String token, int from, int to) {
        for (int i = from + 1; i < to; i++) {
            if (ops.get(i).equals(token)) return i;
        }
        throw new AssertionError("token '" + token + "' not found between " + from + " and " + to);
    }

    /** Index of the first occurrence of {@code token} strictly after {@code after}. */
    private static int firstIndexAfter(List<String> ops, String token, int after) {
        for (int i = after + 1; i < ops.size(); i++) {
            if (ops.get(i).equals(token)) return i;
        }
        throw new AssertionError("token '" + token + "' not found after index " + after);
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
