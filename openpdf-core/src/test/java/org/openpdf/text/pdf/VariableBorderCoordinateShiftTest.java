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
        byte[] pdfBytes = createTwoCellPdf(
                true, 5f, "Variable Borders",
                false, 5f, "Non Variable Borders");

        try (PdfReader reader = new PdfReader(pdfBytes)) {
            String pageContent = new String(reader.getPageContent(1), StandardCharsets.ISO_8859_1);
            float variableCellRightBorderX = extractVariableCellRightBorderX(pageContent);
            float normalCellLeftBorderX = extractNormalCellLeftBorderX(pageContent);
            float variableCellTopBorderY = extractVariableCellTopBorderY(pageContent);
            float normalCellTopBorderY = extractNormalCellTopBorderY(pageContent);
            float variableCellBottomBorderY = extractVariableCellBottomBorderY(pageContent);
            float normalCellBottomBorderY = extractNormalCellBottomBorderY(pageContent);

            Assertions.assertEquals(
                    normalCellLeftBorderX,
                    variableCellRightBorderX,
                    EPSILON,
                    "The shared border coordinate should be identical. "
                            + "useVariableBorders(true) currently shifts the border inward.");
            Assertions.assertEquals(
                    38.5f,
                    extractVariableCellLeftBorderX(pageContent),
                    EPSILON,
                    "The outer variable left border should keep inward rendering in mixed rows.");
            Assertions.assertEquals(
                    normalCellTopBorderY,
                    variableCellTopBorderY,
                    EPSILON,
                    "Top border coordinate should align between variable and non-variable cells.");
            Assertions.assertEquals(
                    normalCellBottomBorderY,
                    variableCellBottomBorderY,
                    EPSILON,
                    "Bottom border coordinate should align between variable and non-variable cells.");
        }
    }

    @Test
    void normalBorderShouldNotShiftSharedBoundaryComparedToVariableBorder() throws Exception {
        byte[] pdfBytes = createTwoCellPdf(
                false, 5f, "Non Variable Borders",
                true, 5f, "Variable Borders");

        try (PdfReader reader = new PdfReader(pdfBytes)) {
            String pageContent = new String(reader.getPageContent(1), StandardCharsets.ISO_8859_1);
            float normalCellRightBorderX = extractNormalCellRightBorderX(pageContent);
            float variableCellLeftBorderX = extractVariableCellLeftBorderX(pageContent);
            float normalCellTopBorderY = extractNormalCellTopBorderY(pageContent);
            float variableCellTopBorderY = extractVariableCellTopBorderY(pageContent);
            float normalCellBottomBorderY = extractNormalCellBottomBorderY(pageContent);
            float variableCellBottomBorderY = extractVariableCellBottomBorderY(pageContent);

            Assertions.assertEquals(
                    normalCellRightBorderX,
                    variableCellLeftBorderX,
                    EPSILON,
                    "The shared border coordinate should be identical when normal and variable cells are swapped.");
            Assertions.assertEquals(
                    556.5f,
                    extractVariableCellRightBorderX(pageContent),
                    EPSILON,
                    "The outer variable right border should keep inward rendering in mixed rows.");
            Assertions.assertEquals(
                    normalCellTopBorderY,
                    variableCellTopBorderY,
                    EPSILON,
                    "Top border coordinate should align when normal and variable cells are swapped.");
            Assertions.assertEquals(
                    normalCellBottomBorderY,
                    variableCellBottomBorderY,
                    EPSILON,
                    "Bottom border coordinate should align when normal and variable cells are swapped.");
        }
    }

    @Test
    void mixedBordersShouldAlignSharedBoundaryForDifferentBorderWidths() throws Exception {
        byte[] leftVariablePdf = createTwoCellPdf(
                true, 7f, "Variable bw=7",
                false, 3f, "Normal bw=3");
        byte[] rightVariablePdf = createTwoCellPdf(
                false, 2f, "Normal bw=2",
                true, 8f, "Variable bw=8");

        try (PdfReader reader = new PdfReader(leftVariablePdf)) {
            String pageContent = new String(reader.getPageContent(1), StandardCharsets.ISO_8859_1);
            float variableCellRightBorderX = extractVariableCellRightBorderX(pageContent);
            float normalCellLeftBorderX = extractNormalCellLeftBorderX(pageContent);
            float variableCellTopBorderY = extractVariableCellTopBorderY(pageContent);
            float normalCellTopBorderY = extractNormalCellTopBorderY(pageContent);
            float variableCellBottomBorderY = extractVariableCellBottomBorderY(pageContent);
            float normalCellBottomBorderY = extractNormalCellBottomBorderY(pageContent);
            Assertions.assertEquals(
                    normalCellLeftBorderX,
                    variableCellRightBorderX,
                    EPSILON,
                    "Shared boundary should stay aligned when variable border is left with a different width.");
            Assertions.assertEquals(
                    39.5f,
                    extractVariableCellLeftBorderX(pageContent),
                    EPSILON,
                    "Outer left side should remain inward by half variable border width.");
            Assertions.assertEquals(
                    normalCellTopBorderY,
                    variableCellTopBorderY,
                    EPSILON,
                    "Top border should align when variable border is left with a different width.");
            Assertions.assertEquals(
                    normalCellBottomBorderY,
                    variableCellBottomBorderY,
                    EPSILON,
                    "Bottom border should align when variable border is left with a different width.");
        }

        try (PdfReader reader = new PdfReader(rightVariablePdf)) {
            String pageContent = new String(reader.getPageContent(1), StandardCharsets.ISO_8859_1);
            float normalCellRightBorderX = extractNormalCellRightBorderX(pageContent);
            float variableCellLeftBorderX = extractVariableCellLeftBorderX(pageContent);
            float normalCellTopBorderY = extractNormalCellTopBorderY(pageContent);
            float variableCellTopBorderY = extractVariableCellTopBorderY(pageContent);
            float normalCellBottomBorderY = extractNormalCellBottomBorderY(pageContent);
            float variableCellBottomBorderY = extractVariableCellBottomBorderY(pageContent);
            Assertions.assertEquals(
                    normalCellRightBorderX,
                    variableCellLeftBorderX,
                    EPSILON,
                    "Shared boundary should stay aligned when variable border is right with a different width.");
            Assertions.assertEquals(
                    555f,
                    extractVariableCellRightBorderX(pageContent),
                    EPSILON,
                    "Outer right side should remain inward by half variable border width.");
            Assertions.assertEquals(
                    normalCellTopBorderY,
                    variableCellTopBorderY,
                    EPSILON,
                    "Top border should align when variable border is right with a different width.");
            Assertions.assertEquals(
                    normalCellBottomBorderY,
                    variableCellBottomBorderY,
                    EPSILON,
                    "Bottom border should align when variable border is right with a different width.");
        }
    }

    @Test
    void variableBordersBetweenTwoVariableCellsShouldRemainInwardAndDistinct() throws Exception {
        byte[] pdfBytes = createTwoCellPdf(
                true, 5f, "Left Variable",
                true, 5f, "Right Variable");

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

    @Test
    void publicWriteBorderAndBackgroundShouldAlignVariableBorderWithoutNeighborContext() throws Exception {
        byte[] pdfBytes = createPublicApiBorderDrawingPdf();

        try (PdfReader reader = new PdfReader(pdfBytes)) {
            String pageContent = new String(reader.getPageContent(1), StandardCharsets.ISO_8859_1);
            float variableCellRightBorderX = extractVariableCellRightBorderX(pageContent);
            float variableCellLeftBorderX = extractVariableCellLeftBorderX(pageContent);
            float variableCellTopBorderY = extractVariableCellTopBorderY(pageContent);
            float variableCellBottomBorderY = extractVariableCellBottomBorderY(pageContent);
            Assertions.assertEquals(
                    297.5f,
                    variableCellRightBorderX,
                    EPSILON,
                    "Public writeBorderAndBackground should avoid inward shift when neighbor context is unavailable.");
            Assertions.assertEquals(
                    36f,
                    variableCellLeftBorderX,
                    EPSILON,
                    "Public writeBorderAndBackground should avoid inward shift on the left side too.");
            Assertions.assertEquals(
                    806f,
                    variableCellTopBorderY,
                    EPSILON,
                    "Public writeBorderAndBackground should avoid inward shift on the top side too.");
            Assertions.assertEquals(
                    786f,
                    variableCellBottomBorderY,
                    EPSILON,
                    "Public writeBorderAndBackground should avoid inward shift on the bottom side too.");
        }
    }

    private static byte[] createTwoCellPdf(
            boolean leftVariable, float leftBorderWidth, String leftText,
            boolean rightVariable, float rightBorderWidth, String rightText) throws Exception {
        boolean oldCompression = Document.compress;
        Document.compress = false;
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, output);
            document.open();

            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100f);

            table.addCell(createCell(leftText, leftVariable, leftBorderWidth));
            table.addCell(createCell(rightText, rightVariable, rightBorderWidth));
            document.add(table);
            document.close();
            return output.toByteArray();
        } finally {
            Document.compress = oldCompression;
        }
    }

    private static PdfPCell createCell(String text, boolean variableBorders, float borderWidth) {
        PdfPCell cell = new PdfPCell(new Phrase(text));
        cell.setBorderWidth(borderWidth);
        cell.setUseVariableBorders(variableBorders);
        cell.setUseBorderPadding(true);
        return cell;
    }

    private static byte[] createPublicApiBorderDrawingPdf() throws Exception {
        boolean oldCompression = Document.compress;
        Document.compress = false;
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4);
            PdfWriter writer = PdfWriter.getInstance(document, output);
            document.open();

            PdfPCell variableBorderCell = new PdfPCell(new Phrase("Variable Borders"));
            variableBorderCell.setBorderWidth(5f);
            variableBorderCell.setUseVariableBorders(true);
            variableBorderCell.setUseBorderPadding(true);
            variableBorderCell.setLeft(36f);
            variableBorderCell.setRight(297.5f);
            variableBorderCell.setTop(806f);

            PdfPRow row = new PdfPRow(new PdfPCell[]{variableBorderCell});
            PdfContentByte[] canvases = PdfPTable.beginWritingRows(writer.getDirectContent());
            row.writeBorderAndBackground(0f, 0f, 20f, variableBorderCell, canvases);
            PdfPTable.endWritingRows(canvases);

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

    private static float extractVariableCellLeftBorderX(String pageContent) {
        Matcher matcher = VERTICAL_LINE_SEGMENT_PATTERN.matcher(pageContent);
        float leftMostVerticalX = Float.POSITIVE_INFINITY;
        while (matcher.find()) {
            float x1 = Float.parseFloat(matcher.group(1));
            float y1 = Float.parseFloat(matcher.group(2));
            float x2 = Float.parseFloat(matcher.group(3));
            float y2 = Float.parseFloat(matcher.group(4));

            if (Math.abs(x1 - x2) < EPSILON && Math.abs(y1 - y2) > EPSILON) {
                leftMostVerticalX = Math.min(leftMostVerticalX, x1);
            }
        }

        if (leftMostVerticalX == Float.POSITIVE_INFINITY) {
            throw new AssertionError("No vertical border line segment found in page content.");
        }
        return leftMostVerticalX;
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

    private static float extractNormalCellRightBorderX(String pageContent) {
        Matcher matcher = RECTANGLE_PATTERN.matcher(pageContent);
        float rightMostRectangleEdgeX = Float.NEGATIVE_INFINITY;
        while (matcher.find()) {
            float x = Float.parseFloat(matcher.group(1));
            float width = Float.parseFloat(matcher.group(3));
            if (width > 100f) {
                rightMostRectangleEdgeX = Math.max(rightMostRectangleEdgeX, x + width);
            }
        }

        if (rightMostRectangleEdgeX == Float.NEGATIVE_INFINITY) {
            throw new AssertionError("No rectangle border command found in page content.");
        }
        return rightMostRectangleEdgeX;
    }

    private static float extractVariableCellTopBorderY(String pageContent) {
        Matcher matcher = VERTICAL_LINE_SEGMENT_PATTERN.matcher(pageContent);
        float topMostHorizontalY = Float.NEGATIVE_INFINITY;
        while (matcher.find()) {
            float x1 = Float.parseFloat(matcher.group(1));
            float y1 = Float.parseFloat(matcher.group(2));
            float x2 = Float.parseFloat(matcher.group(3));
            float y2 = Float.parseFloat(matcher.group(4));

            if (Math.abs(y1 - y2) < EPSILON && Math.abs(x1 - x2) > EPSILON) {
                topMostHorizontalY = Math.max(topMostHorizontalY, y1);
            }
        }
        if (topMostHorizontalY == Float.NEGATIVE_INFINITY) {
            throw new AssertionError("No horizontal border line segment found in page content.");
        }
        return topMostHorizontalY;
    }

    private static float extractVariableCellBottomBorderY(String pageContent) {
        Matcher matcher = VERTICAL_LINE_SEGMENT_PATTERN.matcher(pageContent);
        float bottomMostHorizontalY = Float.POSITIVE_INFINITY;
        while (matcher.find()) {
            float x1 = Float.parseFloat(matcher.group(1));
            float y1 = Float.parseFloat(matcher.group(2));
            float x2 = Float.parseFloat(matcher.group(3));
            float y2 = Float.parseFloat(matcher.group(4));

            if (Math.abs(y1 - y2) < EPSILON && Math.abs(x1 - x2) > EPSILON) {
                bottomMostHorizontalY = Math.min(bottomMostHorizontalY, y1);
            }
        }
        if (bottomMostHorizontalY == Float.POSITIVE_INFINITY) {
            throw new AssertionError("No horizontal border line segment found in page content.");
        }
        return bottomMostHorizontalY;
    }

    private static float extractNormalCellTopBorderY(String pageContent) {
        Matcher matcher = RECTANGLE_PATTERN.matcher(pageContent);
        float topMostRectangleY = Float.NEGATIVE_INFINITY;
        while (matcher.find()) {
            float y = Float.parseFloat(matcher.group(2));
            float height = Float.parseFloat(matcher.group(4));
            float width = Float.parseFloat(matcher.group(3));
            if (width > 100f) {
                topMostRectangleY = Math.max(topMostRectangleY, y + height);
            }
        }
        if (topMostRectangleY == Float.NEGATIVE_INFINITY) {
            throw new AssertionError("No rectangle border command found in page content.");
        }
        return topMostRectangleY;
    }

    private static float extractNormalCellBottomBorderY(String pageContent) {
        Matcher matcher = RECTANGLE_PATTERN.matcher(pageContent);
        float bottomMostRectangleY = Float.POSITIVE_INFINITY;
        while (matcher.find()) {
            float y = Float.parseFloat(matcher.group(2));
            float width = Float.parseFloat(matcher.group(3));
            if (width > 100f) {
                bottomMostRectangleY = Math.min(bottomMostRectangleY, y);
            }
        }
        if (bottomMostRectangleY == Float.POSITIVE_INFINITY) {
            throw new AssertionError("No rectangle border command found in page content.");
        }
        return bottomMostRectangleY;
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
