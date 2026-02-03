package org.openpdf.text;

import java.io.FileOutputStream;
import org.junit.jupiter.api.Test;
import org.openpdf.text.Image.ImageClipShape;
import org.openpdf.text.pdf.PdfWriter;

/**
 * Demo class to generate a sample PDF showing circular image clipping.
 * Run this test to create "circular-image-demo.pdf" with visual examples.
 */
public class CircularImageDemo {

    @Test
    public void generateDemoPDF() {
        try {
            Document document = new Document();
            PdfWriter.getInstance(document, new FileOutputStream("circular-image-demo.pdf"));
            document.open();

            // Title
            document.add(new Paragraph("Circular Image Clipping Feature Demo"));
            document.add(new Paragraph(" "));
            document.add(new Paragraph("This demonstrates native PDF circular clipping using Bézier curves."));
            document.add(new Paragraph(" "));

            // Regular image
            document.add(new Paragraph("1. Regular Image (No Clipping):"));
            Image regularImage = Image.getInstance("src/test/resources/imageTest/ImageTest.png");
            regularImage.scaleAbsolute(100, 100);
            document.add(regularImage);
            document.add(new Paragraph(" "));

            // Circular image
            document.add(new Paragraph("2. Circular Clipped Image:"));
            Image circularImage = Image.getInstance("src/test/resources/imageTest/ImageTest.png");
            circularImage.setClipShape(ImageClipShape.CIRCLE);
            circularImage.scaleAbsolute(100, 100);
            document.add(circularImage);
            document.add(new Paragraph(" "));

            // Multiple circular images at different sizes
            document.add(new Paragraph("3. Multiple Sizes (Demonstrating Performance):"));
            for (int size = 50; size <= 150; size += 25) {
                Image img = Image.getInstance("src/test/resources/imageTest/ImageTest.png");
                img.setClipShape(ImageClipShape.CIRCLE);
                img.scaleAbsolute(size, size);
                document.add(img);
                document.add(Chunk.NEWLINE);
            }

            document.close();
            System.out.println("✓ PDF generated: circular-image-demo.pdf");
            System.out.println("✓ Open the PDF to see circular clipping in action!");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
