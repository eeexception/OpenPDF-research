package org.openpdf.text;

import java.io.FileOutputStream;
import org.openpdf.text.pdf.PdfWriter;
import org.openpdf.text.Image.ImageClipShape;

/**
 * Debug test to examine the actual PDF content stream.
 */
public class DebugCircularClipping {

    public static void main(String[] args) {
        try {
            Document document = new Document();
            PdfWriter writer = PdfWriter.getInstance(document, new FileOutputStream("debug-circular.pdf"));
            document.open();

            // Add a simple circular image
            Image image = Image.getInstance("src/test/resources/imageTest/ImageTest.png");
            image.setClipShape(ImageClipShape.CIRCLE);
            image.scaleAbsolute(100, 100);
            image.setAbsolutePosition(50, 700);

            document.add(image);

            document.close();

            System.out.println("PDF generated: debug-circular.pdf");
            System.out.println("Check the PDF with a viewer and also inspect the content stream");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
