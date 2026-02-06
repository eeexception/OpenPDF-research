package org.openpdf.text.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import org.openpdf.text.Document;
import org.openpdf.text.PageSize;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * TDD test proving that useVariableBorders(true) causes a coordinate shift
 * in the rendered borders compared to useVariableBorders(false).
 *
 * This test must FAIL before the fix is applied and PASS after.
 */
class VariableBorderCoordinateTest {

    // Rectangle coordinates used for all tests
    private static final float LEFT = 100f;
    private static final float BOTTOM = 200f;
    private static final float RIGHT = 300f;
    private static final float TOP = 400f;
    private static final float BORDER_WIDTH = 5f;

    /**
     * Core test: when all four border widths are equal, the variable-border path
     * should produce strokes at the SAME positions as the normal-border path.
     *
     * The normal path draws a rectangle(x1, y1, w, h) + stroke(),
     * which centers the stroke on the rectangle edges.
     *
     * The variable path should also center strokes on the edges.
     * Currently it offsets them inward by half the border width — this is the bug.
     */
    @Test
    void variableBordersShouldProduceSameStrokePositionsAsNormalBorders() {
        // Draw with normal (non-variable) borders
        String normalContent = drawRectangleWithBorders(false);

        // Draw with variable borders
        String variableContent = drawRectangleWithBorders(true);

        // Extract stroke coordinates from both content streams
        // Normal path: "100 200 200 200 re" → rectangle at (100, 200) with size (200, 200)
        // This means strokes are centered at x=100, x=300, y=200, y=400
        //
        // Variable path should produce moveTo/lineTo at the same edge positions.
        // Currently it offsets by half the border width (2.5), which is the bug.

        // Extract the moveTo coordinates from the variable border content
        List<float[]> variableMoveToCoords = extractCoordinates(variableContent, "m");

        // The top border moveTo should be at y = TOP (400), not y = TOP - BORDER_WIDTH/2 (397.5)
        // The bottom border moveTo should be at y = BOTTOM (200), not y = BOTTOM + BORDER_WIDTH/2 (202.5)
        float[] topBorderStart = variableMoveToCoords.get(0); // first moveTo is for top border
        float[] bottomBorderStart = variableMoveToCoords.get(1); // second moveTo is for bottom border

        assertThat(topBorderStart[1])
                .as("Top border y-coordinate should be centered on the top edge (y=%s), not shifted inward", TOP)
                .isEqualTo(TOP);

        assertThat(bottomBorderStart[1])
                .as("Bottom border y-coordinate should be centered on the bottom edge (y=%s), not shifted inward", BOTTOM)
                .isEqualTo(BOTTOM);
    }

    /**
     * Test that the right and left border x-coordinates are also centered on the edges.
     */
    @Test
    void variableBordersRightLeftShouldBeCenteredOnEdges() {
        String variableContent = drawRectangleWithBorders(true);

        List<float[]> moveToCoords = extractCoordinates(variableContent, "m");

        // moveTo order in variableRectangle(): top, bottom, right, left
        // (indices 0=top, 1=bottom, 2=right, 3=left)
        float[] rightBorderStart = moveToCoords.get(2);
        float[] leftBorderStart = moveToCoords.get(3);

        assertThat(rightBorderStart[0])
                .as("Right border x-coordinate should be centered on the right edge (x=%s), not shifted inward", RIGHT)
                .isEqualTo(RIGHT);

        assertThat(leftBorderStart[0])
                .as("Left border x-coordinate should be centered on the left edge (x=%s), not shifted inward", LEFT)
                .isEqualTo(LEFT);
    }

    /**
     * Test that effective padding is consistent between variable and non-variable borders.
     * When borders are centered on edges (half inside, half outside), the effective padding
     * should add half the border width — same divisor for both modes.
     */
    @Test
    void effectivePaddingShouldBeConsistentRegardlessOfVariableBorders() {
        PdfPCell variableCell = new PdfPCell();
        variableCell.setBorderWidth(BORDER_WIDTH);
        variableCell.setUseVariableBorders(true);
        variableCell.setUseBorderPadding(true);
        variableCell.setPaddingLeft(0);
        variableCell.setPaddingRight(0);
        variableCell.setPaddingTop(0);
        variableCell.setPaddingBottom(0);

        PdfPCell normalCell = new PdfPCell();
        normalCell.setBorderWidth(BORDER_WIDTH);
        normalCell.setUseBorderPadding(true);
        normalCell.setPaddingLeft(0);
        normalCell.setPaddingRight(0);
        normalCell.setPaddingTop(0);
        normalCell.setPaddingBottom(0);

        assertThat(variableCell.getEffectivePaddingLeft())
                .as("Effective padding left should be the same for variable and non-variable borders")
                .isEqualTo(normalCell.getEffectivePaddingLeft());

        assertThat(variableCell.getEffectivePaddingRight())
                .as("Effective padding right should be the same for variable and non-variable borders")
                .isEqualTo(normalCell.getEffectivePaddingRight());

        assertThat(variableCell.getEffectivePaddingTop())
                .as("Effective padding top should be the same for variable and non-variable borders")
                .isEqualTo(normalCell.getEffectivePaddingTop());

        assertThat(variableCell.getEffectivePaddingBottom())
                .as("Effective padding bottom should be the same for variable and non-variable borders")
                .isEqualTo(normalCell.getEffectivePaddingBottom());
    }

    // ==================== EDGE CASE TESTS ====================

    /**
     * Edge case: different border widths per side.
     * Each stroke should be centered on its respective edge regardless of width.
     */
    @Test
    void differentWidthsPerSideShouldAllBeCenteredOnEdges() {
        float wTop = 4f, wBottom = 8f, wRight = 6f, wLeft = 10f;

        PdfContentByte cb = new PdfContentByte(null);
        Rectangle rect = new Rectangle(LEFT, BOTTOM, RIGHT, TOP);
        rect.setUseVariableBorders(true);
        rect.setBorder(Rectangle.BOX);
        rect.setBorderWidthTop(wTop);
        rect.setBorderWidthBottom(wBottom);
        rect.setBorderWidthRight(wRight);
        rect.setBorderWidthLeft(wLeft);
        cb.rectangle(rect);

        String content = cb.getInternalBuffer().toString();
        List<float[]> moveToCoords = extractCoordinates(content, "m");

        // Order: top, bottom, right, left
        assertThat(moveToCoords.get(0)[1])
                .as("Top border (width=%s) y-coordinate should be centered on top edge", wTop)
                .isEqualTo(TOP);
        assertThat(moveToCoords.get(1)[1])
                .as("Bottom border (width=%s) y-coordinate should be centered on bottom edge", wBottom)
                .isEqualTo(BOTTOM);
        assertThat(moveToCoords.get(2)[0])
                .as("Right border (width=%s) x-coordinate should be centered on right edge", wRight)
                .isEqualTo(RIGHT);
        assertThat(moveToCoords.get(3)[0])
                .as("Left border (width=%s) x-coordinate should be centered on left edge", wLeft)
                .isEqualTo(LEFT);
    }

    /**
     * Edge case: partial borders — only top and right set.
     * The rendered strokes should still be centered on those edges.
     */
    @Test
    void partialBordersShouldBeCenteredOnEdges() {
        PdfContentByte cb = new PdfContentByte(null);
        Rectangle rect = new Rectangle(LEFT, BOTTOM, RIGHT, TOP);
        rect.setUseVariableBorders(true);
        rect.setBorder(Rectangle.TOP | Rectangle.RIGHT);
        rect.setBorderWidthTop(BORDER_WIDTH);
        rect.setBorderWidthRight(BORDER_WIDTH);
        // Bottom and left are 0 — should not be drawn
        cb.rectangle(rect);

        String content = cb.getInternalBuffer().toString();
        List<float[]> moveToCoords = extractCoordinates(content, "m");

        // Only 2 moveTo calls should exist (top + right), no bottom/left
        assertThat(moveToCoords).hasSizeGreaterThanOrEqualTo(2);

        // First moveTo: top border at y = TOP
        assertThat(moveToCoords.get(0)[1])
                .as("Top border y-coordinate should be centered on top edge")
                .isEqualTo(TOP);

        // Second moveTo: right border at x = RIGHT
        assertThat(moveToCoords.get(1)[0])
                .as("Right border x-coordinate should be centered on right edge")
                .isEqualTo(RIGHT);
    }

    /**
     * Edge case: different colors on adjacent borders trigger corner fill triangles.
     * When right and top borders have different colors, the right border's
     * y-range should account for half the top border width (not the full width).
     */
    @Test
    void differentColorsShouldProduceCorrectCornerVerticalRange() {
        PdfContentByte cb = new PdfContentByte(null);
        Rectangle rect = new Rectangle(LEFT, BOTTOM, RIGHT, TOP);
        rect.setUseVariableBorders(true);
        rect.setBorder(Rectangle.BOX);
        rect.setBorderWidthTop(BORDER_WIDTH);
        rect.setBorderWidthBottom(BORDER_WIDTH);
        rect.setBorderWidthRight(BORDER_WIDTH);
        rect.setBorderWidthLeft(BORDER_WIDTH);
        // Different colors to trigger corner fills
        rect.setBorderColorTop(Color.RED);
        rect.setBorderColorBottom(Color.BLUE);
        rect.setBorderColorRight(Color.GREEN);
        rect.setBorderColorLeft(Color.ORANGE);
        cb.rectangle(rect);

        String content = cb.getInternalBuffer().toString();
        List<float[]> moveToCoords = extractCoordinates(content, "m");

        // moveTo #0: top border at y=TOP
        assertThat(moveToCoords.get(0)[1])
                .as("Top border y should be centered on edge")
                .isEqualTo(TOP);

        // moveTo #1: bottom border at y=BOTTOM
        assertThat(moveToCoords.get(1)[1])
                .as("Bottom border y should be centered on edge")
                .isEqualTo(BOTTOM);

        // moveTo #2: right border stroke — x should be centered at RIGHT
        assertThat(moveToCoords.get(2)[0])
                .as("Right border x should be centered on edge even with different colors")
                .isEqualTo(RIGHT);

        // The right border's y-start should be TOP - BORDER_WIDTH/2 (inner edge of top stroke),
        // not TOP - BORDER_WIDTH (full width offset, which is the current buggy behavior)
        assertThat(moveToCoords.get(2)[1])
                .as("Right border y-start should stop at inner edge of top stroke (t - w/2)")
                .isEqualTo(TOP - BORDER_WIDTH / 2f);
    }

    /**
     * Edge case: effective padding with different widths per side.
     * Each side's effective padding should use borderWidth/2 (not borderWidth/1).
     */
    @Test
    void effectivePaddingWithDifferentWidthsShouldUseHalfWidth() {
        float wTop = 4f, wBottom = 8f, wRight = 6f, wLeft = 10f;

        PdfPCell cell = new PdfPCell();
        cell.setUseVariableBorders(true);
        cell.setUseBorderPadding(true);
        cell.setBorderWidthTop(wTop);
        cell.setBorderWidthBottom(wBottom);
        cell.setBorderWidthRight(wRight);
        cell.setBorderWidthLeft(wLeft);
        cell.setPaddingLeft(0);
        cell.setPaddingRight(0);
        cell.setPaddingTop(0);
        cell.setPaddingBottom(0);

        // With centered strokes, only half the border is inside the cell
        assertThat(cell.getEffectivePaddingTop())
                .as("Top effective padding should be half the top border width")
                .isEqualTo(wTop / 2f);
        assertThat(cell.getEffectivePaddingBottom())
                .as("Bottom effective padding should be half the bottom border width")
                .isEqualTo(wBottom / 2f);
        assertThat(cell.getEffectivePaddingRight())
                .as("Right effective padding should be half the right border width")
                .isEqualTo(wRight / 2f);
        assertThat(cell.getEffectivePaddingLeft())
                .as("Left effective padding should be half the left border width")
                .isEqualTo(wLeft / 2f);
    }

    /**
     * Edge case: full table rendering pipeline.
     * Creates a PdfPTable with two cells (variable and non-variable),
     * renders to a PDF, and verifies both cells produce output without error.
     * This exercises the full path: PdfPRow.writeBorderAndBackground() →
     * PdfContentByte.rectangle() → variableRectangle().
     */
    @Test
    void fullTableRenderingShouldNotThrowWithVariableBorders() throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4);
        PdfWriter.getInstance(doc, baos);
        doc.open();

        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100f);

        PdfPCell varCell = new PdfPCell(new Phrase("Variable"));
        varCell.setBorderWidth(5);
        varCell.setUseVariableBorders(true);
        varCell.setUseBorderPadding(true);

        PdfPCell normCell = new PdfPCell(new Phrase("Normal"));
        normCell.setBorderWidth(5);
        normCell.setUseBorderPadding(true);

        table.addCell(varCell);
        table.addCell(normCell);
        doc.add(table);
        doc.close();

        // The PDF should be generated without errors and have content
        assertThat(baos.size()).isGreaterThan(0);
    }

    // ==================== HELPER METHODS ====================

    /**
     * Draws a Rectangle with the specified border mode and returns the PDF content stream.
     */
    private String drawRectangleWithBorders(boolean useVariableBorders) {
        PdfContentByte cb = new PdfContentByte(null);

        Rectangle rect = new Rectangle(LEFT, BOTTOM, RIGHT, TOP);
        rect.setBorderWidth(BORDER_WIDTH);
        rect.setBorder(Rectangle.BOX);

        if (useVariableBorders) {
            rect.setUseVariableBorders(true);
        }

        cb.rectangle(rect);

        return cb.getInternalBuffer().toString();
    }

    /**
     * Extracts coordinates from PDF content stream operations.
     * Parses patterns like "100 200 m" (moveTo) or "300 400 l" (lineTo).
     *
     * @param content the PDF content stream string
     * @param operator the PDF operator to search for ("m" for moveTo, "l" for lineTo)
     * @return list of [x, y] coordinate pairs
     */
    private List<float[]> extractCoordinates(String content, String operator) {
        List<float[]> coords = new ArrayList<>();
        // Match: number space number space operator
        Pattern pattern = Pattern.compile("([\\d.]+)\\s+([\\d.]+)\\s+" + operator + "\\b");
        Matcher matcher = pattern.matcher(content);
        while (matcher.find()) {
            float x = Float.parseFloat(matcher.group(1));
            float y = Float.parseFloat(matcher.group(2));
            coords.add(new float[]{x, y});
        }
        return coords;
    }
}
