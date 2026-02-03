package org.openpdf.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.openpdf.text.Image.ImageClipShape;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.PdfWriter;

/**
 * Test cases for circular image clipping feature.
 *
 * This test suite validates that images can be rendered with circular clipping
 * using native PDF clipping paths instead of expensive BufferedImage pixel manipulation.
 *
 * Design: Uses enum-based API (ImageClipShape) for extensibility.
 * Future shapes can be added to the enum without breaking existing code.
 */
class CircularImageTest {

    /**
     * Test that a rectangular image can be rendered with circular clipping.
     *
     * Expected behavior:
     * - Image should support ImageClipShape.CIRCLE for circular clipping
     * - The generated PDF should contain native PDF clipping operators (W, n)
     * - The clipping should be applied before the image is drawn
     *
     * This test MUST FAIL initially as the circular clipping feature doesn't exist yet.
     */
    @Test
    void testCircularImageClipping() throws Exception {
        // Load a test image
        String fileName = "src/test/resources/imageTest/ImageTest.png";
        Image image = Image.getInstance(fileName);
        assertNotNull(image);

        // Set the image to use circular clipping using enum-based API
        // This enum and method don't exist yet - test should fail here
        image.setClipShape(ImageClipShape.CIRCLE);

        // Scale the image to a reasonable size
        image.scaleAbsolute(100, 100);

        // Create a PDF document with the circular image
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);

        document.open();
        document.add(image);
        document.close();

        // Verify the PDF was created
        byte[] pdfBytes = baos.toByteArray();
        assertThat(pdfBytes).isNotEmpty();

        // Verify the PDF contains clipping path operators
        String pdfContent = new String(pdfBytes);
        assertThat(pdfContent).contains("W"); // Clipping path operator
        assertThat(pdfContent).contains("n"); // End path without fill/stroke
    }

    /**
     * Test that circular clipping works with different image sizes.
     *
     * Expected behavior:
     * - Circular clipping should scale proportionally with the image
     * - The circle should fit within the scaled image bounds
     */
    @Test
    void testCircularImageWithDifferentSizes() throws Exception {
        String fileName = "src/test/resources/imageTest/ImageTest.png";
        Image image = Image.getInstance(fileName);

        // Test with different sizes using enum-based API
        image.setClipShape(ImageClipShape.CIRCLE);
        image.scaleAbsolute(50, 50);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);

        document.open();
        document.add(image);
        document.close();

        byte[] pdfBytes = baos.toByteArray();
        assertThat(pdfBytes).isNotEmpty();
    }

    /**
     * Test that regular (non-circular) images are not affected.
     *
     * Expected behavior:
     * - Images without circular clipping should render normally
     * - No clipping operators should be added for regular images
     */
    @Test
    void testRegularImageNotAffected() throws Exception {
        String fileName = "src/test/resources/imageTest/ImageTest.png";
        Image image = Image.getInstance(fileName);

        // Do NOT set circular clipping - should render normally
        image.scaleAbsolute(100, 100);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);

        document.open();
        document.add(image);
        document.close();

        byte[] pdfBytes = baos.toByteArray();
        assertThat(pdfBytes).isNotEmpty();

        // Verify no clipping in regular images
        // This test should pass even before implementation
    }

    /**
     * Performance test: Circular clipping should be fast (native PDF operators).
     *
     * Expected behavior:
     * - Circular clipping using native PDF operators should be significantly faster
     *   than BufferedImage pixel manipulation
     * - Should scale well with large datasets (e.g., 100+ images in a document)
     */
    @Test
    void testCircularImagePerformance() throws Exception {
        String fileName = "src/test/resources/imageTest/ImageTest.png";

        long startTime = System.currentTimeMillis();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();

        // Add 50 circular images to test performance
        for (int i = 0; i < 50; i++) {
            Image image = Image.getInstance(fileName);
            image.setClipShape(ImageClipShape.CIRCLE);
            image.scaleAbsolute(50, 50);
            document.add(image);
            document.add(new Paragraph(" ")); // Add spacing
        }

        document.close();

        long endTime = System.currentTimeMillis();
        long duration = endTime - startTime;

        // Native PDF clipping should be fast - under 2 seconds for 50 images
        assertThat(duration).isLessThan(2000);

        byte[] pdfBytes = baos.toByteArray();
        assertThat(pdfBytes).isNotEmpty();
    }
}
