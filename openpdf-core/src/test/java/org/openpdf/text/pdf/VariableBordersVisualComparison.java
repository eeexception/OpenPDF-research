package org.openpdf.text.pdf;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.PageSize;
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

            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100f);

            PdfPCell variableBorderCell = new PdfPCell(new Phrase("Variable Borders"));
            variableBorderCell.setBorderWidth(5f);
            variableBorderCell.setUseVariableBorders(true);
            variableBorderCell.setUseBorderPadding(true);

            PdfPCell normalCell = new PdfPCell(new Phrase("Non Variable Borders"));
            normalCell.setBorderWidth(5f);
            normalCell.setUseBorderPadding(true);

            table.addCell(variableBorderCell);
            table.addCell(normalCell);

            document.add(table);
            document.close();
        }

        return outputPath.toAbsolutePath();
    }
}
