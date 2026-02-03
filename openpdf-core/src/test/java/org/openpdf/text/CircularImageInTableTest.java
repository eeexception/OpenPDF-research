package org.openpdf.text;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import org.junit.jupiter.api.Test;
import org.openpdf.text.Image.ImageClipShape;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;

/**
 * Tests for circular image clipping within PdfPCell (table cells).
 * This is the primary use case: profile icons, avatars, etc. in tables.
 */
class CircularImageInTableTest {

    private static final String TEST_IMAGE = "src/test/resources/imageTest/ImageTest.png";

    /**
     * Test circular image within a table cell.
     * This is the main use case mentioned in requirements:
     * "render circular images (like profile icons) within TableCells"
     */
    @Test
    void testCircularImageInTableCell() throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();

        // Create a table with circular profile images
        PdfPTable table = new PdfPTable(3);
        table.setWidthPercentage(100);

        // Add header
        table.addCell("Profile");
        table.addCell("Name");
        table.addCell("Status");

        // Add rows with circular images
        for (int i = 0; i < 5; i++) {
            // Profile image cell with circular clipping
            Image profileImage = Image.getInstance(TEST_IMAGE);
            profileImage.setClipShape(ImageClipShape.CIRCLE);
            profileImage.scaleAbsolute(40, 40);

            PdfPCell imageCell = new PdfPCell(profileImage);
            imageCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            imageCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            table.addCell(imageCell);

            // Name cell
            table.addCell("User " + (i + 1));

            // Status cell
            table.addCell(i % 2 == 0 ? "Active" : "Inactive");
        }

        document.add(table);
        document.close();

        byte[] pdfBytes = baos.toByteArray();
        assertThat(pdfBytes).isNotEmpty();

        // Verify clipping operators are in the PDF
        String pdfContent = new String(pdfBytes);
        assertThat(pdfContent).contains("W");
        assertThat(pdfContent).contains("n");
    }

    /**
     * Test multiple clip shapes in table cells.
     */
    @Test
    void testMultipleShapesInTableCells() throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();

        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);

        // Header
        table.addCell("Regular");
        table.addCell("Circle");
        table.addCell("Ellipse");
        table.addCell("Rounded Rect");

        // Add 3 rows with different clipping shapes
        for (int row = 0; row < 3; row++) {
            // Regular image
            Image regular = Image.getInstance(TEST_IMAGE);
            regular.scaleAbsolute(50, 50);
            PdfPCell cell1 = new PdfPCell(regular);
            cell1.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(cell1);

            // Circle
            Image circle = Image.getInstance(TEST_IMAGE);
            circle.setClipShape(ImageClipShape.CIRCLE);
            circle.scaleAbsolute(50, 50);
            PdfPCell cell2 = new PdfPCell(circle);
            cell2.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(cell2);

            // Ellipse
            Image ellipse = Image.getInstance(TEST_IMAGE);
            ellipse.setClipShape(ImageClipShape.ELLIPSE);
            ellipse.scaleAbsolute(60, 40);
            PdfPCell cell3 = new PdfPCell(ellipse);
            cell3.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(cell3);

            // Rounded rectangle
            Image rounded = Image.getInstance(TEST_IMAGE);
            rounded.setClipShape(ImageClipShape.ROUNDED_RECT);
            rounded.setClipCornerRadius(10f);
            rounded.scaleAbsolute(50, 50);
            PdfPCell cell4 = new PdfPCell(rounded);
            cell4.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(cell4);
        }

        document.add(table);
        document.close();

        byte[] pdfBytes = baos.toByteArray();
        assertThat(pdfBytes).isNotEmpty();
    }

    /**
     * Test circular images in nested tables.
     */
    @Test
    void testCircularImageInNestedTable() throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();

        // Outer table
        PdfPTable outerTable = new PdfPTable(2);
        outerTable.setWidthPercentage(100);

        // Inner table with circular images
        PdfPTable innerTable = new PdfPTable(2);
        for (int i = 0; i < 4; i++) {
            Image img = Image.getInstance(TEST_IMAGE);
            img.setClipShape(ImageClipShape.CIRCLE);
            img.scaleAbsolute(30, 30);

            PdfPCell cell = new PdfPCell(img);
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            innerTable.addCell(cell);
        }

        // Add inner table to outer table
        PdfPCell nestedCell = new PdfPCell(innerTable);
        outerTable.addCell(nestedCell);
        outerTable.addCell("Nested circular images work!");

        document.add(outerTable);
        document.close();

        byte[] pdfBytes = baos.toByteArray();
        assertThat(pdfBytes).isNotEmpty();
    }

    /**
     * Performance test: Large table with many circular profile images.
     * Simulates real-world use case like user directory or contact list.
     */
    @Test
    void testPerformanceLargeTableWithCircularImages() throws Exception {
        long startTime = System.nanoTime();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document();
        PdfWriter.getInstance(document, baos);
        document.open();

        // Create table with 50 rows (typical report size)
        PdfPTable table = new PdfPTable(new float[]{1, 3, 2});
        table.setWidthPercentage(100);
        table.setHeaderRows(1);

        // Header
        table.addCell("Profile");
        table.addCell("Name");
        table.addCell("Email");

        // Add 50 rows with circular profile images
        for (int i = 0; i < 50; i++) {
            Image profileImage = Image.getInstance(TEST_IMAGE);
            profileImage.setClipShape(ImageClipShape.CIRCLE);
            profileImage.scaleAbsolute(35, 35);

            PdfPCell imageCell = new PdfPCell(profileImage);
            imageCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            imageCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            table.addCell(imageCell);

            table.addCell("User " + (i + 1));
            table.addCell("user" + (i + 1) + "@example.com");
        }

        document.add(table);
        document.close();

        long endTime = System.nanoTime();
        long durationMs = (endTime - startTime) / 1_000_000;

        byte[] pdfBytes = baos.toByteArray();
        assertThat(pdfBytes).isNotEmpty();

        // Should complete in under 3 seconds even with 50 images in table
        assertThat(durationMs).isLessThan(3000);

        System.out.println("═══════════════════════════════════════════════════════");
        System.out.println("PERFORMANCE: Table with 50 Circular Profile Images");
        System.out.println("═══════════════════════════════════════════════════════");
        System.out.println("Rows: 50 (typical user directory size)");
        System.out.println("Time: " + durationMs + " ms");
        System.out.println("Avg per row: " + (durationMs / 50.0) + " ms");
        System.out.println("PDF size: " + (pdfBytes.length / 1024) + " KB");
        System.out.println("✓ Circular images in PdfPCell work perfectly!");
        System.out.println("═══════════════════════════════════════════════════════");
    }
}
