package org.openpdf.text.pdf;

import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Phrase;
import java.awt.Color;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Visual reproduction of the variable border coordinate shift bug.
 *
 * When useVariableBorders(true) is set on a PdfPCell, its border renders
 * slightly inward compared to a cell with useVariableBorders(false),
 * even when all border widths are the same.
 *
 * Run this class's main method to generate a PDF file for visual inspection.
 * The PDF will be written to: target/variable-border-bug.pdf
 */
public class VariableBorderVisualTest {

    public static void main(String[] args) throws DocumentException, IOException {
        String outputPath = "openpdf-core/target/variable-border-bug.pdf";
        generateBugReproductionPdf(outputPath);
        System.out.println("PDF generated at: " + Path.of(outputPath).toAbsolutePath());
        System.out.println("Open this PDF to visually inspect the border misalignment.");
    }

    static void generateBugReproductionPdf(String outputPath) throws DocumentException, IOException {
        Document doc = new Document(PageSize.A4);
        PdfWriter.getInstance(doc, new FileOutputStream(outputPath));
        doc.open();

        Font headerFont = new Font(Font.HELVETICA, 14, Font.BOLD);
        Font normalFont = new Font(Font.HELVETICA, 10);

        // === Test 1: Side-by-side comparison (from the bug report) ===
        doc.add(new Phrase("Test 1: Side-by-side — Variable vs Non-Variable Borders (borderWidth=5)\n\n", headerFont));

        PdfPTable table1 = new PdfPTable(2);
        table1.setWidthPercentage(100f);

        PdfPCell variableCell = new PdfPCell(new Phrase("Variable Borders", normalFont));
        variableCell.setBorderWidth(5);
        variableCell.setUseVariableBorders(true);
        variableCell.setUseBorderPadding(true);

        PdfPCell normalCell = new PdfPCell(new Phrase("Non Variable Borders", normalFont));
        normalCell.setBorderWidth(5);
        normalCell.setUseBorderPadding(true);

        table1.addCell(variableCell);
        table1.addCell(normalCell);
        doc.add(table1);

        doc.add(new Phrase("\n\n", normalFont));

        // === Test 2: Stacked rows for vertical comparison ===
        doc.add(new Phrase("Test 2: Stacked rows — Variable (top) vs Non-Variable (bottom)\n\n", headerFont));

        PdfPTable table2 = new PdfPTable(1);
        table2.setWidthPercentage(80f);

        PdfPCell varCell2 = new PdfPCell(new Phrase("Variable Borders (top row)", normalFont));
        varCell2.setBorderWidth(5);
        varCell2.setUseVariableBorders(true);
        varCell2.setUseBorderPadding(true);
        varCell2.setFixedHeight(40);

        PdfPCell normCell2 = new PdfPCell(new Phrase("Non Variable Borders (bottom row)", normalFont));
        normCell2.setBorderWidth(5);
        normCell2.setUseBorderPadding(true);
        normCell2.setFixedHeight(40);

        table2.addCell(varCell2);
        table2.addCell(normCell2);
        doc.add(table2);

        doc.add(new Phrase("\n\n", normalFont));

        // === Test 3: Thicker border to make the shift more obvious ===
        doc.add(new Phrase("Test 3: Thick border (borderWidth=10) — shift is more obvious\n\n", headerFont));

        PdfPTable table3 = new PdfPTable(2);
        table3.setWidthPercentage(100f);

        PdfPCell varCell3 = new PdfPCell(new Phrase("Variable (10pt border)", normalFont));
        varCell3.setBorderWidth(10);
        varCell3.setUseVariableBorders(true);
        varCell3.setUseBorderPadding(true);
        varCell3.setFixedHeight(50);

        PdfPCell normCell3 = new PdfPCell(new Phrase("Non Variable (10pt border)", normalFont));
        normCell3.setBorderWidth(10);
        normCell3.setUseBorderPadding(true);
        normCell3.setFixedHeight(50);

        table3.addCell(varCell3);
        table3.addCell(normCell3);
        doc.add(table3);

        doc.add(new Phrase("\n\n", normalFont));

        // === Test 4: Colored borders to visualize exact position ===
        doc.add(new Phrase("Test 4: Colored borders — both should align if fix is correct\n\n", headerFont));

        PdfPTable table4 = new PdfPTable(2);
        table4.setWidthPercentage(100f);

        PdfPCell varCell4 = new PdfPCell(new Phrase("Variable (red border)", normalFont));
        varCell4.setBorderWidth(5);
        varCell4.setUseVariableBorders(true);
        varCell4.setUseBorderPadding(true);
        varCell4.setBorderColor(Color.RED);
        varCell4.setFixedHeight(40);

        PdfPCell normCell4 = new PdfPCell(new Phrase("Non Variable (blue border)", normalFont));
        normCell4.setBorderWidth(5);
        normCell4.setUseBorderPadding(true);
        normCell4.setBorderColor(Color.BLUE);
        normCell4.setFixedHeight(40);

        table4.addCell(varCell4);
        table4.addCell(normCell4);
        doc.add(table4);

        doc.close();
    }
}
