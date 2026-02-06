package org.openpdf.text.pdf;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.openpdf.text.Document;
import org.openpdf.text.PageSize;
import org.openpdf.text.Phrase;

class VariableBorderCoordinateShiftTest {

    private static final Pattern VERTICAL_LINE_SEGMENT_PATTERN = Pattern.compile(
            "([\\-0-9.]+)\\s+([\\-0-9.]+)\\s+m\\s+([\\-0-9.]+)\\s+([\\-0-9.]+)\\s+l\\s+S");
    private static final Pattern RECTANGLE_PATTERN = Pattern.compile(
            "([\\-0-9.]+)\\s+([\\-0-9.]+)\\s+([\\-0-9.]+)\\s+([\\-0-9.]+)\\s+re\\s+S");
    private static final float EPSILON = 0.001f;

    @Test
    void variableBorderShouldNotShiftSharedBoundaryComparedToNormalBorder() throws Exception {
        byte[] pdfBytes = createComparisonPdf();

        try (PdfReader reader = new PdfReader(pdfBytes)) {
            String pageContent = new String(reader.getPageContent(1), StandardCharsets.ISO_8859_1);
            float variableCellRightBorderX = extractVariableCellRightBorderX(pageContent);
            float normalCellLeftBorderX = extractNormalCellLeftBorderX(pageContent);

            Assertions.assertEquals(
                    normalCellLeftBorderX,
                    variableCellRightBorderX,
                    EPSILON,
                    "The shared border coordinate should be identical. "
                            + "useVariableBorders(true) currently shifts the border inward.");
        }
    }

    @Test
    void variableBordersBetweenTwoVariableCellsShouldRemainInwardAndDistinct() throws Exception {
        byte[] pdfBytes = createTwoVariableCellsPdf();

        try (PdfReader reader = new PdfReader(pdfBytes)) {
            String pageContent = new String(reader.getPageContent(1), StandardCharsets.ISO_8859_1);
            List<Float> uniqueVerticalBorders = extractUniqueVerticalBorders(pageContent);

            Assertions.assertTrue(
                    uniqueVerticalBorders.size() >= 4,
                    "Expected two distinct inner vertical borders when both adjacent cells use variable borders.");

            float leftInnerBorder = uniqueVerticalBorders.get(1);
            float rightInnerBorder = uniqueVerticalBorders.get(2);
            float sharedBoundary = (leftInnerBorder + rightInnerBorder) / 2f;

            Assertions.assertEquals(
                    5f,
                    rightInnerBorder - leftInnerBorder,
                    EPSILON,
                    "Adjacent variable cells should keep a one-border-width inward separation at the shared boundary.");
            Assertions.assertNotEquals(
                    sharedBoundary,
                    leftInnerBorder,
                    EPSILON,
                    "Inner variable border should not be drawn directly on the shared boundary.");
            Assertions.assertNotEquals(
                    sharedBoundary,
                    rightInnerBorder,
                    EPSILON,
                    "Inner variable border should not be drawn directly on the shared boundary.");
        }
    }

    private static byte[] createComparisonPdf() throws Exception {
        boolean oldCompression = Document.compress;
        Document.compress = false;
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, output);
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
            return output.toByteArray();
        } finally {
            Document.compress = oldCompression;
        }
    }

    private static byte[] createTwoVariableCellsPdf() throws Exception {
        boolean oldCompression = Document.compress;
        Document.compress = false;
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, output);
            document.open();

            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100f);

            PdfPCell leftVariableCell = new PdfPCell(new Phrase("Left Variable"));
            leftVariableCell.setBorderWidth(5f);
            leftVariableCell.setUseVariableBorders(true);
            leftVariableCell.setUseBorderPadding(true);

            PdfPCell rightVariableCell = new PdfPCell(new Phrase("Right Variable"));
            rightVariableCell.setBorderWidth(5f);
            rightVariableCell.setUseVariableBorders(true);
            rightVariableCell.setUseBorderPadding(true);

            table.addCell(leftVariableCell);
            table.addCell(rightVariableCell);
            document.add(table);
            document.close();
            return output.toByteArray();
        } finally {
            Document.compress = oldCompression;
        }
    }

    private static float extractVariableCellRightBorderX(String pageContent) {
        Matcher matcher = VERTICAL_LINE_SEGMENT_PATTERN.matcher(pageContent);
        float rightMostVerticalX = Float.NEGATIVE_INFINITY;
        while (matcher.find()) {
            float x1 = Float.parseFloat(matcher.group(1));
            float y1 = Float.parseFloat(matcher.group(2));
            float x2 = Float.parseFloat(matcher.group(3));
            float y2 = Float.parseFloat(matcher.group(4));

            if (Math.abs(x1 - x2) < EPSILON && Math.abs(y1 - y2) > EPSILON) {
                rightMostVerticalX = Math.max(rightMostVerticalX, x1);
            }
        }

        if (rightMostVerticalX == Float.NEGATIVE_INFINITY) {
            throw new AssertionError("No vertical border line segment found in page content.");
        }
        return rightMostVerticalX;
    }

    private static float extractNormalCellLeftBorderX(String pageContent) {
        Matcher matcher = RECTANGLE_PATTERN.matcher(pageContent);
        float leftMostRectangleX = Float.POSITIVE_INFINITY;
        while (matcher.find()) {
            float x = Float.parseFloat(matcher.group(1));
            float width = Float.parseFloat(matcher.group(3));
            if (width > 100f) {
                leftMostRectangleX = Math.min(leftMostRectangleX, x);
            }
        }

        if (leftMostRectangleX == Float.POSITIVE_INFINITY) {
            throw new AssertionError("No rectangle border command found in page content.");
        }
        return leftMostRectangleX;
    }

    private static List<Float> extractUniqueVerticalBorders(String pageContent) {
        Matcher matcher = VERTICAL_LINE_SEGMENT_PATTERN.matcher(pageContent);
        List<Float> xCoordinates = new ArrayList<>();
        while (matcher.find()) {
            float x1 = Float.parseFloat(matcher.group(1));
            float y1 = Float.parseFloat(matcher.group(2));
            float x2 = Float.parseFloat(matcher.group(3));
            float y2 = Float.parseFloat(matcher.group(4));

            if (Math.abs(x1 - x2) < EPSILON && Math.abs(y1 - y2) > EPSILON) {
                boolean alreadyPresent = false;
                for (float existing : xCoordinates) {
                    if (Math.abs(existing - x1) < EPSILON) {
                        alreadyPresent = true;
                        break;
                    }
                }
                if (!alreadyPresent) {
                    xCoordinates.add(x1);
                }
            }
        }

        xCoordinates.sort(Float::compareTo);
        if (xCoordinates.isEmpty()) {
            throw new AssertionError("No vertical border line segment found in page content.");
        }
        return xCoordinates;
    }
}
