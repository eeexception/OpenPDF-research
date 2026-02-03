package org.openpdf.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.ByteArrayOutputStream;
import org.junit.jupiter.api.Test;
import org.openpdf.text.Image.ImageClipShape;
import org.openpdf.text.pdf.PdfWriter;

/**
 * Edge case tests for image clipping feature.
 * Tests boundary conditions, error handling, and unusual scenarios.
 */
class CircularImageEdgeCasesTest {

    private static final String TEST_IMAGE = "src/test/resources/imageTest/ImageTest.png";

    /**
     * Test very small images (edge case for clipping path calculations).
     */
    @Test
    void testVerySmallCircularImage() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.setClipShape(ImageClipShape.CIRCLE);
        image.scaleAbsolute(5, 5); // Very small

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        assertThat(baos.toByteArray()).isNotEmpty();
    }

    /**
     * Test very large images (performance and memory edge case).
     */
    @Test
    void testVeryLargeCircularImage() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.setClipShape(ImageClipShape.CIRCLE);
        image.scaleAbsolute(2000, 2000); // Very large

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        assertThat(baos.toByteArray()).isNotEmpty();
    }

    /**
     * Test extremely wide aspect ratio (ellipse should handle this).
     */
    @Test
    void testExtremelyWideEllipse() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.setClipShape(ImageClipShape.ELLIPSE);
        image.scaleAbsolute(500, 50); // 10:1 aspect ratio

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        assertThat(baos.toByteArray()).isNotEmpty();
    }

    /**
     * Test extremely tall aspect ratio (ellipse should handle this).
     */
    @Test
    void testExtremelyTallEllipse() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.setClipShape(ImageClipShape.ELLIPSE);
        image.scaleAbsolute(50, 500); // 1:10 aspect ratio

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        assertThat(baos.toByteArray()).isNotEmpty();
    }

    /**
     * Test rounded rectangle with zero corner radius (should behave like rectangle).
     */
    @Test
    void testRoundedRectWithZeroRadius() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.setClipShape(ImageClipShape.ROUNDED_RECT);
        image.setClipCornerRadius(0f); // Zero radius
        image.scaleAbsolute(100, 100);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        assertThat(baos.toByteArray()).isNotEmpty();
    }

    /**
     * Test rounded rectangle with very small corner radius.
     */
    @Test
    void testRoundedRectWithVerySmallRadius() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.setClipShape(ImageClipShape.ROUNDED_RECT);
        image.setClipCornerRadius(0.5f); // Very small radius
        image.scaleAbsolute(100, 100);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        assertThat(baos.toByteArray()).isNotEmpty();
    }

    /**
     * Test rounded rectangle with very large corner radius.
     * Should be clamped to prevent overlapping corners.
     */
    @Test
    void testRoundedRectWithVeryLargeRadius() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.setClipShape(ImageClipShape.ROUNDED_RECT);
        image.setClipCornerRadius(500f); // Much larger than image
        image.scaleAbsolute(100, 100);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        // Should not throw exception, radius should be clamped
        assertThat(baos.toByteArray()).isNotEmpty();
    }

    /**
     * Test negative corner radius (should be clamped to 0).
     */
    @Test
    void testNegativeCornerRadius() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.setClipShape(ImageClipShape.ROUNDED_RECT);
        image.setClipCornerRadius(-10f); // Negative

        // Getter should return 0 (clamped)
        assertEquals(0f, image.getClipCornerRadius());

        image.scaleAbsolute(100, 100);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        assertThat(baos.toByteArray()).isNotEmpty();
    }

    /**
     * Test changing clip shape multiple times.
     */
    @Test
    void testChangingClipShape() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.scaleAbsolute(100, 100);

        // Change shape multiple times
        image.setClipShape(ImageClipShape.CIRCLE);
        assertEquals(ImageClipShape.CIRCLE, image.getClipShape());

        image.setClipShape(ImageClipShape.ELLIPSE);
        assertEquals(ImageClipShape.ELLIPSE, image.getClipShape());

        image.setClipShape(ImageClipShape.ROUNDED_RECT);
        assertEquals(ImageClipShape.ROUNDED_RECT, image.getClipShape());

        image.setClipShape(ImageClipShape.NONE);
        assertEquals(ImageClipShape.NONE, image.getClipShape());

        // Should render with final shape (NONE)
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        assertThat(baos.toByteArray()).isNotEmpty();
    }

    /**
     * Test null clip shape (should default to NONE).
     */
    @Test
    void testNullClipShape() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.setClipShape(null); // Null

        // Should default to NONE
        assertEquals(ImageClipShape.NONE, image.getClipShape());

        image.scaleAbsolute(100, 100);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        assertThat(baos.toByteArray()).isNotEmpty();
    }

    /**
     * Test different clip shapes on same image instance (reuse).
     */
    @Test
    void testImageReuse() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.setClipShape(ImageClipShape.CIRCLE);
        image.scaleAbsolute(100, 100);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();

        // Add same image with different shapes
        document.add(image);

        image.setClipShape(ImageClipShape.ELLIPSE);
        document.add(image);

        image.setClipShape(ImageClipShape.ROUNDED_RECT);
        image.setClipCornerRadius(15f);
        document.add(image);

        document.close();

        assertThat(baos.toByteArray()).isNotEmpty();
    }

    /**
     * Test clip shapes with different image formats (JPEG).
     */
    @Test
    void testCircularClippingWithJPEG() throws Exception {
        // Use JPEG image
        String jpegImage = "src/test/resources/imageTest/ImageTest.jpg";
        Image image = Image.getInstance(jpegImage);
        image.setClipShape(ImageClipShape.CIRCLE);
        image.scaleAbsolute(100, 100);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        assertThat(baos.toByteArray()).isNotEmpty();
    }

    /**
     * Test clip shapes with GIF images.
     */
    @Test
    void testCircularClippingWithGIF() throws Exception {
        String gifImage = "src/test/resources/H.gif";
        Image image = Image.getInstance(gifImage);
        image.setClipShape(ImageClipShape.CIRCLE);
        image.scaleAbsolute(50, 50);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        assertThat(baos.toByteArray()).isNotEmpty();
    }

    /**
     * Test non-square circle (should inscribe in smaller dimension).
     */
    @Test
    void testNonSquareCircle() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);
        image.setClipShape(ImageClipShape.CIRCLE);
        image.scaleAbsolute(100, 50); // Non-square

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image);
        document.close();

        // Circle should use smaller dimension (50)
        assertThat(baos.toByteArray()).isNotEmpty();
    }

    /**
     * Test that clip shape is independent per image instance.
     */
    @Test
    void testIndependentClipShapes() throws Exception {
        Image image1 = Image.getInstance(TEST_IMAGE);
        image1.setClipShape(ImageClipShape.CIRCLE);
        image1.scaleAbsolute(50, 50);

        Image image2 = Image.getInstance(TEST_IMAGE);
        image2.setClipShape(ImageClipShape.ELLIPSE);
        image2.scaleAbsolute(50, 50);

        // Should have independent clip shapes
        assertEquals(ImageClipShape.CIRCLE, image1.getClipShape());
        assertEquals(ImageClipShape.ELLIPSE, image2.getClipShape());

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();
        document.add(image1);
        document.add(image2);
        document.close();

        assertThat(baos.toByteArray()).isNotEmpty();
    }

    /**
     * Test default clip shape is NONE.
     */
    @Test
    void testDefaultClipShapeIsNone() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);

        // Default should be NONE
        assertEquals(ImageClipShape.NONE, image.getClipShape());
    }

    /**
     * Test default corner radius value.
     */
    @Test
    void testDefaultCornerRadius() throws Exception {
        Image image = Image.getInstance(TEST_IMAGE);

        // Default should be 10f
        assertEquals(10f, image.getClipCornerRadius());
    }

    /**
     * Test all shapes work with page breaks.
     */
    @Test
    void testClipShapesWithPageBreaks() throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();

        // Add enough content to trigger page breaks
        for (int i = 0; i < 10; i++) {
            Image image = Image.getInstance(TEST_IMAGE);
            image.setClipShape(ImageClipShape.values()[i % 4]); // Cycle through shapes
            image.scaleAbsolute(200, 200);
            document.add(image);
            document.add(new Paragraph("Image " + i + " with shape: " + image.getClipShape()));
        }

        document.close();

        assertThat(baos.toByteArray()).isNotEmpty();
    }
}
