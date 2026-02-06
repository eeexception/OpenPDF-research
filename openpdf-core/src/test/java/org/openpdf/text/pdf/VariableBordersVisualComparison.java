package org.openpdf.text.pdf;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;

/**
 * Standalone visual reproducer for the variable border coordinate shift issue.
 */
public final class VariableBordersVisualComparison {

    private static final String DEFAULT_OUTPUT = "openpdf-core/target/variable-borders-visual-bug.pdf";

    private VariableBordersVisualComparison() {
    }

    public static void main(String[] args) throws IOException, DocumentException {
        Path outputPath = args.length > 0 ? Paths.get(args[0]) : Paths.get(DEFAULT_OUTPUT);
        createPdf(outputPath);
        System.out.println("Wrote visual reproduction PDF: " + outputPath.toAbsolutePath());
    }

    public static Path createPdf(Path outputPath) throws IOException, DocumentException {
        Files.createDirectories(outputPath.toAbsolutePath().getParent());

        try (OutputStream outputStream = Files.newOutputStream(outputPath.toAbsolutePath())) {
            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, outputStream);
            document.open();

            document.add(new Paragraph("Variable border alignment matrix (shared boundary should align in mixed rows)"));
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100f);
            table.setSpacingBefore(8f);

            addScenarioRow(table, "Variable bw=5 (left)", true, 5f, "Normal bw=5 (right)", false, 5f);
            addScenarioRow(table, "Normal bw=5 (left)", false, 5f, "Variable bw=5 (right)", true, 5f);
            addScenarioRow(table, "Variable bw=7 (left)", true, 7f, "Normal bw=3 (right)", false, 3f);
            addScenarioRow(table, "Normal bw=2 (left)", false, 2f, "Variable bw=8 (right)", true, 8f);
            addScenarioRow(table, "Variable bw=5 (left)", true, 5f, "Variable bw=5 (right)", true, 5f);
            addScenarioRow(table, "Normal bw=5 (left)", false, 5f, "Normal bw=5 (right)", false, 5f);

            document.add(table);
            document.close();
        }

        return outputPath.toAbsolutePath();
    }

    private static void addScenarioRow(PdfPTable table,
            String leftText, boolean leftVariable, float leftBorderWidth,
            String rightText, boolean rightVariable, float rightBorderWidth) {
        table.addCell(createCell(leftText, leftVariable, leftBorderWidth));
        table.addCell(createCell(rightText, rightVariable, rightBorderWidth));
    }

    private static PdfPCell createCell(String text, boolean variableBorders, float borderWidth) {
        PdfPCell cell = new PdfPCell(new Phrase(text));
        cell.setBorderWidth(borderWidth);
        cell.setUseVariableBorders(variableBorders);
        cell.setUseBorderPadding(true);
        cell.setMinimumHeight(30f);
        return cell;
    }
}
