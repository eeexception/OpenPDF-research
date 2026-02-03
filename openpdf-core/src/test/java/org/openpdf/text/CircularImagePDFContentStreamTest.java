package org.openpdf.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import org.junit.jupiter.api.Test;
import org.openpdf.text.Image.ImageClipShape;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.PdfWriter;
import org.openpdf.text.pdf.parser.PdfContentStreamProcessor;

/**
 * Test that validates the actual PDF content stream is correctly formatted.
 * This test reproduces the bug where clipping paths don't work because of
 * missing whitespace between operators.
 */
class CircularImagePDFContentStreamTest {

    private static final String TEST_IMAGE = "src/test/resources/imageTest/ImageTest.png";

    /**
     * Test that the PDF content stream contains properly separated operators.
     *
     * BUG: The transformation matrix operator 'cm' must be followed by whitespace
     * before the clipping path starts. Without it, PDF parsers fail to recognize
     * the operators: "cm0.5" instead of "cm\n0.5" or "cm 0.5"
     */
    @Test
    void testCircularImageHasProperlyFormattedContentStream() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.setClipShape(ImageClipShape.CIRCLE);
        image.scaleAbsolute(100, 100);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        byte[] pdfBytes = baos.toByteArray();
        assertThat(pdfBytes).isNotEmpty();

        // Read the PDF back
        PdfReader reader = new PdfReader(pdfBytes);

        // Get the content stream from page 1
        byte[] contentBytes = reader.getPageContent(1);
        String content = new String(contentBytes);

        System.out.println("=== PDF Content Stream ===");
        System.out.println(content);
        System.out.println("=========================");

        // Verify the content stream contains the expected operators
        assertThat(content).contains("q");  // Save state
        assertThat(content).contains("cm"); // Transformation matrix
        assertThat(content).contains("W");  // Clip operator
        assertThat(content).contains("n");  // End path
        assertThat(content).contains("Do"); // Draw image

        // CRITICAL: Verify that 'cm' is followed by whitespace (space or newline)
        // not immediately by a digit. This is the bug we're testing for.
        //
        // BROKEN: "cm0.5" - no whitespace
        // CORRECT: "cm\n0.5" or "cm 0.5" - whitespace present
        //
        // We check that 'cm' is NOT immediately followed by a digit
        assertThat(content).doesNotContainPattern("cm[0-9]");

        // Additional validation: Verify proper operator sequence
        // The sequence should be: q ... cm [whitespace] [clipping path] ... W n ... Do ... Q
        assertTrue(content.matches("(?s).*q.*cm[\\s]+.*W.*n.*Do.*Q.*"),
            "Content stream must have proper operator sequence with whitespace after 'cm'");

        reader.close();
    }

    /**
     * Test that elliptical clipping also has properly formatted content stream.
     */
    @Test
    void testEllipticalImageHasProperlyFormattedContentStream() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.setClipShape(ImageClipShape.ELLIPSE);
        image.scaleAbsolute(100, 80);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        byte[] pdfBytes = baos.toByteArray();
        PdfReader reader = new PdfReader(pdfBytes);
        byte[] contentBytes = reader.getPageContent(1);
        String content = new String(contentBytes);

        // Verify no syntax errors
        assertThat(content).doesNotContainPattern("cm[0-9]");
        assertTrue(content.matches("(?s).*q.*cm[\\s]+.*W.*n.*Do.*Q.*"),
            "Elliptical clipping must have proper operator sequence");

        reader.close();
    }

    /**
     * Test that rounded rectangle clipping has properly formatted content stream.
     */
    @Test
    void testRoundedRectImageHasProperlyFormattedContentStream() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.setClipShape(ImageClipShape.ROUNDED_RECT);
        image.setClipCornerRadius(15f);
        image.scaleAbsolute(100, 100);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        byte[] pdfBytes = baos.toByteArray();
        PdfReader reader = new PdfReader(pdfBytes);
        byte[] contentBytes = reader.getPageContent(1);
        String content = new String(contentBytes);

        // Verify no syntax errors
        assertThat(content).doesNotContainPattern("cm[0-9]");
        assertTrue(content.matches("(?s).*q.*cm[\\s]+.*W.*n.*Do.*Q.*"),
            "Rounded rectangle clipping must have proper operator sequence");

        reader.close();
    }

    /**
     * Test that regular images (no clipping) still work correctly.
     */
    @Test
    void testRegularImageContentStreamIsValid() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.setClipShape(ImageClipShape.NONE); // No clipping
        image.scaleAbsolute(100, 100);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        byte[] pdfBytes = baos.toByteArray();
        PdfReader reader = new PdfReader(pdfBytes);
        byte[] contentBytes = reader.getPageContent(1);
        String content = new String(contentBytes);

        // Regular images should NOT have clipping operators
        assertThat(content).contains("q");
        assertThat(content).contains("cm");
        assertThat(content).contains("Do");
        assertThat(content).contains("Q");

        // Should NOT have clipping operators
        assertThat(content).doesNotContain("W n");

        // Verify no syntax errors
        assertThat(content).doesNotContainPattern("cm[0-9]");

        reader.close();
    }
}
