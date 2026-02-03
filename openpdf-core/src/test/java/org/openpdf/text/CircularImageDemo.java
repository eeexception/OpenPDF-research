package org.openpdf.text;

import java.io.FileOutputStream;
import org.junit.jupiter.api.Test;
import org.openpdf.text.Image.ImageClipShape;
import org.openpdf.text.pdf.PdfWriter;

/**
 * Demo class to generate a sample PDF showing circular image clipping.
 * Run this test to create "circular-image-demo.pdf" with visual examples.
 *
 * Uses an image with black background to make clipping effects clearly visible.
 */
public class CircularImageDemo {

    private static final String TEST_IMAGE_BLACK_BG = "src/test/resources/imageTest/ImageTest_BlackBG.png";

    @Test
    public void generateDemoPDF() {
        try {
            Document document = new Document();
            PdfWriter.getInstance(document, new FileOutputStream("circular-image-demo.pdf"));
            document.open();

            // Title
            Paragraph title = new Paragraph("Circular Image Clipping Feature Demo");
            title.getFont().setSize(18);
            title.getFont().setStyle(Font.BOLD);
            document.add(title);
            document.add(new Paragraph(" "));

            Paragraph subtitle = new Paragraph("Native PDF clipping using Bézier curves (no BufferedImage manipulation)");
            subtitle.getFont().setColor(100, 100, 100);
            document.add(subtitle);
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Black background images show the clipping effect clearly on white pages."));
            document.add(new Paragraph(" "));

            // Section 1: Regular Image (No Clipping)
            document.add(new Paragraph("1. Regular Image (No Clipping - Full Rectangle):", FontFactory.getFont(FontFactory.HELVETICA_BOLD)));
            document.add(new Paragraph("You should see a rectangular black image."));
            document.add(new Paragraph(" "));

            Image regularImage = Image.getInstance(TEST_IMAGE_BLACK_BG);
            regularImage.scaleAbsolute(150, 150);
            document.add(regularImage);

            document.add(new Paragraph(" "));
            document.add(new Paragraph(" "));

            // Section 2: Circular Clipped Image
            document.add(new Paragraph("2. Circular Clipped Image:", FontFactory.getFont(FontFactory.HELVETICA_BOLD)));
            document.add(new Paragraph("You should see a perfect black circle (corners clipped away)."));
            document.add(new Paragraph(" "));

            Image circularImage = Image.getInstance(TEST_IMAGE_BLACK_BG);
            circularImage.setClipShape(ImageClipShape.CIRCLE);
            circularImage.scaleAbsolute(150, 150);
            document.add(circularImage);

            document.add(new Paragraph(" "));
            document.add(new Paragraph(" "));

            // Section 3: Elliptical Clipped Image
            document.add(new Paragraph("3. Elliptical Clipped Image (Wide):", FontFactory.getFont(FontFactory.HELVETICA_BOLD)));
            document.add(new Paragraph("You should see a black ellipse (horizontal oval)."));
            document.add(new Paragraph(" "));

            Image ellipticalImage = Image.getInstance(TEST_IMAGE_BLACK_BG);
            ellipticalImage.setClipShape(ImageClipShape.ELLIPSE);
            ellipticalImage.scaleAbsolute(180, 120);
            document.add(ellipticalImage);

            document.add(new Paragraph(" "));
            document.add(new Paragraph(" "));

            // Section 4: Rounded Rectangle Clipped Image
            document.add(new Paragraph("4. Rounded Rectangle Clipped Image:", FontFactory.getFont(FontFactory.HELVETICA_BOLD)));
            document.add(new Paragraph("You should see a black rectangle with rounded corners (radius: 25px)."));
            document.add(new Paragraph(" "));

            Image roundedRectImage = Image.getInstance(TEST_IMAGE_BLACK_BG);
            roundedRectImage.setClipShape(ImageClipShape.ROUNDED_RECT);
            roundedRectImage.setClipCornerRadius(25f);
            roundedRectImage.scaleAbsolute(150, 150);
            document.add(roundedRectImage);

            document.add(new Paragraph(" "));
            document.add(new Paragraph(" "));

            // Section 5: Different sizes (all circular)
            document.add(new Paragraph("5. Different Sizes (All Circular):", FontFactory.getFont(FontFactory.HELVETICA_BOLD)));
            document.add(new Paragraph("Demonstrating that clipping works at any size."));
            document.add(new Paragraph(" "));

            int[] sizes = {50, 75, 100, 125, 150};
            for (int size : sizes) {
                Image img = Image.getInstance(TEST_IMAGE_BLACK_BG);
                img.setClipShape(ImageClipShape.CIRCLE);
                img.scaleAbsolute(size, size);
                document.add(img);
                document.add(new Chunk("  "));
            }

            document.add(new Paragraph(" "));
            document.add(new Paragraph(" "));
            document.add(new Paragraph(" "));

            // Section 6: Side by side comparison
            document.add(new Paragraph("6. Side-by-Side Comparison:", FontFactory.getFont(FontFactory.HELVETICA_BOLD)));
            document.add(new Paragraph("Same image with different clipping shapes."));
            document.add(new Paragraph(" "));

            // Regular
            document.add(new Chunk("Regular:    "));
            Image img1 = Image.getInstance(TEST_IMAGE_BLACK_BG);
            img1.scaleAbsolute(100, 100);
            document.add(img1);
            document.add(new Paragraph(" "));

            // Circle
            document.add(new Chunk("Circle:     "));
            Image img2 = Image.getInstance(TEST_IMAGE_BLACK_BG);
            img2.setClipShape(ImageClipShape.CIRCLE);
            img2.scaleAbsolute(100, 100);
            document.add(img2);
            document.add(new Paragraph(" "));

            // Ellipse
            document.add(new Chunk("Ellipse:    "));
            Image img3 = Image.getInstance(TEST_IMAGE_BLACK_BG);
            img3.setClipShape(ImageClipShape.ELLIPSE);
            img3.scaleAbsolute(100, 100);
            document.add(img3);
            document.add(new Paragraph(" "));

            // Rounded Rect
            document.add(new Chunk("Rounded:    "));
            Image img4 = Image.getInstance(TEST_IMAGE_BLACK_BG);
            img4.setClipShape(ImageClipShape.ROUNDED_RECT);
            img4.setClipCornerRadius(20f);
            img4.scaleAbsolute(100, 100);
            document.add(img4);

            document.close();
            System.out.println("═══════════════════════════════════════════════════════");
            System.out.println("✓ PDF generated: circular-image-demo.pdf");
            System.out.println("✓ Open the PDF to see circular clipping in action!");
            System.out.println("✓ Black images on white background show clipping clearly");
            System.out.println("═══════════════════════════════════════════════════════");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
