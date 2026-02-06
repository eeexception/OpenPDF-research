package org.openpdf.text.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import org.openpdf.text.Rectangle;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Tests that verify the fundamental behaviors of variable and non-variable borders
 * are correct and preserved after the coordinate-shift fix.
 *
 * Variable borders: allow per-side styling (width, color), render each side
 * individually via moveTo/lineTo, using saveState/restoreState and butt line caps.
 *
 * Non-variable borders: uniform styling, render as a single rectangle path
 * for BOX borders or individual moveTo/lineTo for partial borders, with a
 * single stroke call.
 */
class VariableBorderBehaviorTest {

    private static final float LEFT = 100f;
    private static final float BOTTOM = 200f;
    private static final float RIGHT = 300f;
    private static final float TOP = 400f;

    // ==================== NON-VARIABLE BORDER TESTS ====================

    /**
     * Non-variable BOX border should use the PDF rectangle operator (re)
     * rather than individual moveTo/lineTo per side.
     */
    @Test
    void nonVariableBoxBorderUsesRectangleOperator() {
        String content = drawNonVariable(Rectangle.BOX, 5f, null);

        assertThat(content).contains("re")
                .as("Non-variable BOX border should use the 're' (rectangle) operator");
    }

    /**
     * Non-variable BOX border should issue a single stroke (S) call
     * for the entire rectangle.
     */
    @Test
    void nonVariableBoxBorderUsesSingleStroke() {
        String content = drawNonVariable(Rectangle.BOX, 5f, null);

        long strokeCount = countOccurrences(content, "S\n");
        assertThat(strokeCount).isEqualTo(1)
                .as("Non-variable BOX border should use exactly one stroke command");
    }

    /**
     * Non-variable border should apply a single uniform line width for all sides.
     */
    @Test
    void nonVariableBorderAppliesSingleUniformLineWidth() {
        float width = 7f;
        String content = drawNonVariable(Rectangle.BOX, width, null);

        List<Float> lineWidths = extractLineWidths(content);
        assertThat(lineWidths).hasSize(1)
                .as("Non-variable border should set line width exactly once");
        assertThat(lineWidths.get(0)).isEqualTo(width);
    }

    /**
     * Non-variable border should apply a single uniform color for all sides.
     */
    @Test
    void nonVariableBorderAppliesSingleUniformColor() {
        String content = drawNonVariable(Rectangle.BOX, 5f, Color.RED);

        // Red color in PDF content: "1 0 0 RG"
        long rgCount = countOccurrences(content, "RG\n");
        assertThat(rgCount).isEqualTo(1)
                .as("Non-variable border should set stroke color exactly once");
        assertThat(content).contains("1 0 0 RG");
    }

    /**
     * Non-variable BOX border rectangle coordinates should match
     * the exact Rectangle bounds (x, y, width, height).
     */
    @Test
    void nonVariableBoxBorderHasCorrectRectangleCoordinates() {
        String content = drawNonVariable(Rectangle.BOX, 5f, null);

        // rectangle(x1, y1, x2-x1, y2-y1) → "100 200 200 200 re"
        // Note: PdfContentByte writes integer-valued floats without decimal point
        assertThat(content).contains("100 200 200 200 re");
    }

    /**
     * Non-variable border does NOT use saveState/restoreState
     * (no q/Q operators in the border section).
     */
    @Test
    void nonVariableBorderDoesNotUseSaveRestoreState() {
        String content = drawNonVariable(Rectangle.BOX, 5f, null);

        assertThat(content).doesNotContain("q\n")
                .doesNotContain("Q\n");
    }

    /**
     * Non-variable partial borders (e.g., TOP+RIGHT only) should use
     * individual moveTo/lineTo — not the rectangle operator.
     */
    @Test
    void nonVariablePartialBordersUsesMoveToLineTo() {
        String content = drawNonVariable(Rectangle.TOP | Rectangle.RIGHT, 5f, null);

        assertThat(content).doesNotContain("re")
                .as("Partial non-variable borders should NOT use 're'");

        List<float[]> moveToCoords = extractCoordinates(content, "m");
        List<float[]> lineToCoords = extractCoordinates(content, "l");

        // TOP: moveTo(x1, y2) lineTo(x2, y2) → at y=TOP
        // RIGHT: moveTo(x2, y1) lineTo(x2, y2) → at x=RIGHT
        assertThat(moveToCoords).hasSize(2);
        assertThat(lineToCoords).hasSize(2);
    }

    /**
     * Non-variable partial borders should still use a single stroke call.
     */
    @Test
    void nonVariablePartialBordersUseSingleStroke() {
        String content = drawNonVariable(Rectangle.TOP | Rectangle.LEFT, 5f, null);

        long strokeCount = countOccurrences(content, "S\n");
        assertThat(strokeCount).isEqualTo(1);
    }

    // ==================== VARIABLE BORDER TESTS ====================

    /**
     * Variable borders should use individual moveTo/lineTo per side,
     * NOT the rectangle operator (re).
     */
    @Test
    void variableBordersUsesMoveToLineToNotRectangle() {
        String content = drawVariable(5f, 5f, 5f, 5f, null, null, null, null);

        assertThat(content).doesNotContain("re")
                .as("Variable borders should NOT use the 're' operator");

        // Should have moveTo calls — one per side (4 for BOX)
        List<float[]> moveToCoords = extractCoordinates(content, "m");
        assertThat(moveToCoords).hasSizeGreaterThanOrEqualTo(4);
    }

    /**
     * Variable borders should use saveState/restoreState (q/Q)
     * and set butt line caps.
     */
    @Test
    void variableBordersUsesSaveStateAndButtCaps() {
        String content = drawVariable(5f, 5f, 5f, 5f, null, null, null, null);

        assertThat(content).contains("q\n")
                .as("Variable borders should save graphics state");
        assertThat(content).contains("Q\n")
                .as("Variable borders should restore graphics state");
        assertThat(content).contains("0 J")
                .as("Variable borders should set butt line caps (LINE_CAP_BUTT=0)");
    }

    /**
     * Variable borders should issue a separate stroke (S) per side drawn.
     * With 4 sides, there should be 4 stroke calls.
     */
    @Test
    void variableBordersUseSeparateStrokePerSide() {
        String content = drawVariable(5f, 5f, 5f, 5f, null, null, null, null);

        long strokeCount = countOccurrences(content, "S\n");
        assertThat(strokeCount).isEqualTo(4)
                .as("Variable borders with 4 sides should issue 4 separate strokes");
    }

    /**
     * Variable borders allow different widths per side.
     * Each side should get its own setLineWidth call with the correct value.
     */
    @Test
    void variableBordersAllowDifferentWidthsPerSide() {
        float wTop = 2f, wBottom = 4f, wRight = 6f, wLeft = 8f;
        String content = drawVariable(wTop, wBottom, wRight, wLeft, null, null, null, null);

        List<Float> lineWidths = extractLineWidths(content);

        // Should contain all four different widths
        assertThat(lineWidths).contains(wTop, wBottom, wRight, wLeft);
    }

    /**
     * Variable borders allow different colors per side.
     * Each side should get its own setColorStroke with the correct color.
     */
    @Test
    void variableBordersAllowDifferentColorsPerSide() {
        String content = drawVariable(5f, 5f, 5f, 5f, Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW);

        // Extract all RG (RGB stroke color) commands
        List<String> colorCommands = extractRGBColorCommands(content);

        // Should have 4 different color settings (one per side)
        assertThat(colorCommands).hasSize(4);

        // Red=top: "1 0 0 RG", Green=bottom: "0 1 0 RG" (approx),
        // Blue=right: "0 0 1 RG", Yellow=left: "1 1 0 RG"
        assertThat(content).contains("1 0 0 RG");   // red (top)
        assertThat(content).contains("0 0 1 RG");   // blue (right)
    }

    /**
     * Variable borders with only some sides set should only draw those sides.
     * If only top and right have width > 0, only 2 strokes should appear.
     */
    @Test
    void variableBordersDrawOnlyNonZeroWidthSides() {
        // Only top and right have width > 0
        String content = drawVariable(5f, 0f, 5f, 0f, null, null, null, null);

        long strokeCount = countOccurrences(content, "S\n");
        assertThat(strokeCount).isEqualTo(2)
                .as("Only 2 sides with width > 0 should produce 2 strokes");

        // Verify top border is drawn at y=TOP
        List<float[]> moveToCoords = extractCoordinates(content, "m");
        assertThat(moveToCoords.get(0)[1]).isEqualTo(TOP)
                .as("Top border should be drawn at y=TOP");
    }

    /**
     * Variable border stroke for each side should be drawn at the correct edge.
     * Top at y=TOP, Bottom at y=BOTTOM, Right at x=RIGHT, Left at x=LEFT.
     */
    @Test
    void variableBorderStrokesAreCenteredOnRectangleEdges() {
        String content = drawVariable(5f, 5f, 5f, 5f, null, null, null, null);

        List<float[]> moveToCoords = extractCoordinates(content, "m");
        List<float[]> lineToCoords = extractCoordinates(content, "l");

        // Top: moveTo(LEFT, TOP), lineTo(RIGHT, TOP)
        assertThat(moveToCoords.get(0)).containsExactly(LEFT, TOP);
        assertThat(lineToCoords.get(0)).containsExactly(RIGHT, TOP);

        // Bottom: moveTo(RIGHT, BOTTOM), lineTo(LEFT, BOTTOM)
        assertThat(moveToCoords.get(1)).containsExactly(RIGHT, BOTTOM);
        assertThat(lineToCoords.get(1)).containsExactly(LEFT, BOTTOM);

        // Right: moveTo(RIGHT, TOP), lineTo(RIGHT, BOTTOM) — same color as top, so bt=true
        assertThat(moveToCoords.get(2)[0]).isEqualTo(RIGHT);
        assertThat(lineToCoords.get(2)[0]).isEqualTo(RIGHT);

        // Left: moveTo(LEFT, TOP), lineTo(LEFT, BOTTOM)
        assertThat(moveToCoords.get(3)[0]).isEqualTo(LEFT);
        assertThat(lineToCoords.get(3)[0]).isEqualTo(LEFT);
    }

    /**
     * When all four sides have the same width and no color, the
     * non-variable BOX path and variable path should produce strokes
     * at the same edge positions (no coordinate shift).
     */
    @Test
    void variableAndNonVariableProduceSameEdgePositionsForUniformBorder() {
        float width = 5f;

        // Non-variable BOX: rectangle at (LEFT, BOTTOM, width, height) means
        // strokes centered at x=LEFT, x=RIGHT, y=BOTTOM, y=TOP
        String nonVarContent = drawNonVariable(Rectangle.BOX, width, null);
        assertThat(nonVarContent).contains("100 200 200 200 re");

        // Variable: individual strokes should also be at the same edges
        String varContent = drawVariable(width, width, width, width, null, null, null, null);
        List<float[]> moveToCoords = extractCoordinates(varContent, "m");

        // Top at y=TOP (same as rectangle's top edge)
        assertThat(moveToCoords.get(0)[1]).isEqualTo(TOP);
        // Bottom at y=BOTTOM (same as rectangle's bottom edge)
        assertThat(moveToCoords.get(1)[1]).isEqualTo(BOTTOM);
        // Right at x=RIGHT
        assertThat(moveToCoords.get(2)[0]).isEqualTo(RIGHT);
        // Left at x=LEFT
        assertThat(moveToCoords.get(3)[0]).isEqualTo(LEFT);
    }

    // ==================== CORNER FILL TESTS (VARIABLE ONLY) ====================

    /**
     * When adjacent borders have different colors, variable borders should
     * produce corner fill triangles (using fill operator 'f').
     */
    @Test
    void variableBordersWithDifferentColorsProduceCornerFills() {
        String content = drawVariable(5f, 5f, 5f, 5f, Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW);

        assertThat(content).contains("f\n")
                .as("Different colors on adjacent borders should trigger corner fills");
    }

    /**
     * When all borders have the same color, no corner fills should be produced.
     */
    @Test
    void variableBordersWithSameColorDoNotProduceCornerFills() {
        String content = drawVariable(5f, 5f, 5f, 5f, Color.RED, Color.RED, Color.RED, Color.RED);

        // Count fill operations — should be 0 for same-color borders
        long fillCount = countOccurrences(content, "f\n");
        assertThat(fillCount).isZero()
                .as("Same color on all borders should NOT produce corner fills");
    }

    /**
     * When adjacent borders have different colors, the right border y-range
     * should stop at the inner edge of the top/bottom strokes (half border width).
     */
    @Test
    void variableBorderCornerVerticalRangeAccountsForHalfWidth() {
        float w = 6f;
        String content = drawVariable(w, w, w, w, Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW);

        List<float[]> moveToCoords = extractCoordinates(content, "m");

        // The right border stroke (3rd moveTo, index 2) should start at
        // TOP - w/2 when top and right have different colors
        float[] rightStart = moveToCoords.get(2);
        assertThat(rightStart[0]).isEqualTo(RIGHT);
        assertThat(rightStart[1]).isEqualTo(TOP - w / 2f)
                .as("Right border should start at inner edge of top stroke (TOP - width/2)");
    }

    // ==================== EFFECTIVE PADDING TESTS ====================

    /**
     * Variable borders: effective padding should account for half the border
     * width on each side (since stroke is centered on edge).
     */
    @Test
    void variableBorderEffectivePaddingUsesHalfBorderWidth() {
        PdfPCell cell = createCell(true, 10f);

        // With centered strokes, half the border (5pt) is inside
        assertThat(cell.getEffectivePaddingTop()).isEqualTo(5f + cell.getPaddingTop());
        assertThat(cell.getEffectivePaddingBottom()).isEqualTo(5f + cell.getPaddingBottom());
        assertThat(cell.getEffectivePaddingLeft()).isEqualTo(5f + cell.getPaddingLeft());
        assertThat(cell.getEffectivePaddingRight()).isEqualTo(5f + cell.getPaddingRight());
    }

    /**
     * Non-variable borders: effective padding should also account for half
     * the border width (same behavior as variable).
     */
    @Test
    void nonVariableBorderEffectivePaddingUsesHalfBorderWidth() {
        PdfPCell cell = createCell(false, 10f);

        assertThat(cell.getEffectivePaddingTop()).isEqualTo(5f + cell.getPaddingTop());
        assertThat(cell.getEffectivePaddingBottom()).isEqualTo(5f + cell.getPaddingBottom());
        assertThat(cell.getEffectivePaddingLeft()).isEqualTo(5f + cell.getPaddingLeft());
        assertThat(cell.getEffectivePaddingRight()).isEqualTo(5f + cell.getPaddingRight());
    }

    /**
     * Variable borders with different widths per side: effective padding
     * should use each side's own border width / 2.
     */
    @Test
    void variableBorderEffectivePaddingUsesPerSideHalfWidth() {
        PdfPCell cell = new PdfPCell();
        cell.setUseVariableBorders(true);
        cell.setUseBorderPadding(true);
        cell.setPaddingTop(0);
        cell.setPaddingBottom(0);
        cell.setPaddingLeft(0);
        cell.setPaddingRight(0);
        cell.setBorderWidthTop(4f);
        cell.setBorderWidthBottom(8f);
        cell.setBorderWidthLeft(12f);
        cell.setBorderWidthRight(6f);

        assertThat(cell.getEffectivePaddingTop()).isEqualTo(2f);     // 4/2
        assertThat(cell.getEffectivePaddingBottom()).isEqualTo(4f);  // 8/2
        assertThat(cell.getEffectivePaddingLeft()).isEqualTo(6f);    // 12/2
        assertThat(cell.getEffectivePaddingRight()).isEqualTo(3f);   // 6/2
    }

    /**
     * When useBorderPadding is false, effective padding should equal
     * the raw padding regardless of border mode.
     */
    @Test
    void effectivePaddingIgnoresBorderWhenUseBorderPaddingIsFalse() {
        PdfPCell varCell = new PdfPCell();
        varCell.setUseVariableBorders(true);
        varCell.setUseBorderPadding(false);
        varCell.setBorderWidth(10f);
        varCell.setPaddingLeft(3f);

        PdfPCell normCell = new PdfPCell();
        normCell.setUseBorderPadding(false);
        normCell.setBorderWidth(10f);
        normCell.setPaddingLeft(3f);

        assertThat(varCell.getEffectivePaddingLeft()).isEqualTo(3f);
        assertThat(normCell.getEffectivePaddingLeft()).isEqualTo(3f);
        assertThat(varCell.getEffectivePaddingLeft()).isEqualTo(normCell.getEffectivePaddingLeft());
    }

    // ==================== HELPER METHODS ====================

    /**
     * Draws a non-variable border rectangle and returns the content stream.
     */
    private String drawNonVariable(int borderSides, float width, Color color) {
        PdfContentByte cb = new PdfContentByte(null);
        Rectangle rect = new Rectangle(LEFT, BOTTOM, RIGHT, TOP);
        rect.setBorderWidth(width);
        rect.setBorder(borderSides);
        if (color != null) {
            rect.setBorderColor(color);
        }
        cb.rectangle(rect);
        return cb.getInternalBuffer().toString();
    }

    /**
     * Draws a variable border rectangle with per-side widths and colors.
     */
    private String drawVariable(float wTop, float wBottom, float wRight, float wLeft,
            Color cTop, Color cBottom, Color cRight, Color cLeft) {
        PdfContentByte cb = new PdfContentByte(null);
        Rectangle rect = new Rectangle(LEFT, BOTTOM, RIGHT, TOP);
        rect.setUseVariableBorders(true);

        int sides = 0;
        if (wTop > 0) sides |= Rectangle.TOP;
        if (wBottom > 0) sides |= Rectangle.BOTTOM;
        if (wRight > 0) sides |= Rectangle.RIGHT;
        if (wLeft > 0) sides |= Rectangle.LEFT;
        rect.setBorder(sides);

        rect.setBorderWidthTop(wTop);
        rect.setBorderWidthBottom(wBottom);
        rect.setBorderWidthRight(wRight);
        rect.setBorderWidthLeft(wLeft);

        if (cTop != null) rect.setBorderColorTop(cTop);
        if (cBottom != null) rect.setBorderColorBottom(cBottom);
        if (cRight != null) rect.setBorderColorRight(cRight);
        if (cLeft != null) rect.setBorderColorLeft(cLeft);

        cb.rectangle(rect);
        return cb.getInternalBuffer().toString();
    }

    /**
     * Creates a PdfPCell with border padding enabled and uniform border width.
     */
    private PdfPCell createCell(boolean useVariableBorders, float borderWidth) {
        PdfPCell cell = new PdfPCell();
        cell.setBorderWidth(borderWidth);
        if (useVariableBorders) {
            cell.setUseVariableBorders(true);
        }
        cell.setUseBorderPadding(true);
        return cell;
    }

    /**
     * Extracts [x, y] coordinates from PDF content stream operators.
     */
    private List<float[]> extractCoordinates(String content, String operator) {
        List<float[]> coords = new ArrayList<>();
        Pattern pattern = Pattern.compile("([\\d.]+)\\s+([\\d.]+)\\s+" + operator + "\\b");
        Matcher matcher = pattern.matcher(content);
        while (matcher.find()) {
            float x = Float.parseFloat(matcher.group(1));
            float y = Float.parseFloat(matcher.group(2));
            coords.add(new float[]{x, y});
        }
        return coords;
    }

    /**
     * Extracts all line width values ("w" operator) from the content stream.
     */
    private List<Float> extractLineWidths(String content) {
        List<Float> widths = new ArrayList<>();
        Pattern pattern = Pattern.compile("([\\d.]+)\\s+w\\b");
        Matcher matcher = pattern.matcher(content);
        while (matcher.find()) {
            widths.add(Float.parseFloat(matcher.group(1)));
        }
        return widths;
    }

    /**
     * Extracts all RGB stroke color commands from the content stream.
     */
    private List<String> extractRGBColorCommands(String content) {
        List<String> commands = new ArrayList<>();
        Pattern pattern = Pattern.compile("[\\d.]+\\s+[\\d.]+\\s+[\\d.]+\\s+RG");
        Matcher matcher = pattern.matcher(content);
        while (matcher.find()) {
            commands.add(matcher.group());
        }
        return commands;
    }

    /**
     * Counts occurrences of a substring in the content stream.
     */
    private long countOccurrences(String content, String target) {
        int count = 0;
        int idx = 0;
        while ((idx = content.indexOf(target, idx)) != -1) {
            count++;
            idx += target.length();
        }
        return count;
    }
}
