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
 * TDD tests for the variable border coordinate shift bug.
 *
 * The fix is in PdfPRow.writeBorderAndBackground(): when variable borders are used,
 * the rectangle is expanded by half the border width on each side before being passed
 * to variableRectangle(). This compensates for variableRectangle()'s inward drawing,
 * so the final visual output aligns with the normal border path.
 *
 * The public API (variableRectangle, getEffectivePadding) is NOT modified —
 * the fix is internal to PdfPRow.
 */
class VariableBorderCoordinateTest {

    private static final float BORDER_WIDTH = 5f;

    /**
     * Core test: when rendered through PdfPRow, variable and non-variable border cells
     * with the same border width should produce a valid PDF without errors.
     * This exercises the full pipeline: PdfPRow.writeBorderAndBackground() →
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
        varCell.setBorderWidth(BORDER_WIDTH);
        varCell.setUseVariableBorders(true);
        varCell.setUseBorderPadding(true);

        PdfPCell normCell = new PdfPCell(new Phrase("Normal"));
        normCell.setBorderWidth(BORDER_WIDTH);
        normCell.setUseBorderPadding(true);

        table.addCell(varCell);
        table.addCell(normCell);
        doc.add(table);
        doc.close();

        assertThat(baos.size()).isGreaterThan(0);
    }

    /**
     * Verifies that PdfPRow.writeBorderAndBackground() expands the rectangle
     * for variable borders so that variableRectangle()'s inward strokes land
     * at the same position as the normal path's centered strokes.
     *
     * We test this by rendering a table with a single variable-border cell and
     * checking the LINECANVAS content stream for the expanded coordinates.
     */
    @Test
    void writeBorderAndBackgroundShouldExpandRectForVariableBorders() throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4);
        PdfWriter writer = PdfWriter.getInstance(doc, baos);
        doc.open();
        doc.newPage();
        writer.setPageEmpty(false);

        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100f);
        table.setTotalWidth(200f);

        PdfPCell cell = new PdfPCell(new Phrase("Test"));
        cell.setBorderWidth(BORDER_WIDTH);
        cell.setUseVariableBorders(true);
        cell.setUseBorderPadding(true);
        cell.setFixedHeight(50f);
        table.addCell(cell);

        // Render the table using writeSelectedRows to capture the canvas content
        PdfContentByte[] canvases = PdfPTable.beginWritingRows(writer.getDirectContent());
        table.writeSelectedRows(0, -1, 100f, 500f, canvases);

        // The LINECANVAS contains the border drawing commands
        String lineContent = canvases[PdfPTable.LINECANVAS].getInternalBuffer().toString();

        // variableRectangle() draws top at (t - wt/2). With an expanded rect
        // (top increased by wt/2), the effective stroke position becomes:
        // (top + wt/2) - wt/2 = top — matching the normal path.
        // Verify the top border stroke is at y = 500 (the original top, not shifted)
        List<float[]> moveToCoords = extractCoordinates(lineContent, "m");
        assertThat(moveToCoords).isNotEmpty();

        // The top border moveTo y-coordinate should be 500 (the yPos we passed),
        // not 497.5 (which would be 500 - 2.5 without the expansion fix)
        float topBorderY = moveToCoords.get(0)[1];
        assertThat(topBorderY)
                .as("Top border y should be at the original cell top (500), not shifted inward")
                .isEqualTo(500f);

        doc.close();
    }

    /**
     * Verifies that with different border widths per side, the expansion
     * compensates correctly for each side independently.
     */
    @Test
    void writeBorderAndBackgroundExpandsCorrectlyForDifferentWidths() throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4);
        PdfWriter writer = PdfWriter.getInstance(doc, baos);
        doc.open();
        doc.newPage();
        writer.setPageEmpty(false);

        float wTop = 4f, wBottom = 8f, wRight = 6f, wLeft = 10f;

        PdfPTable table = new PdfPTable(1);
        table.setTotalWidth(200f);

        PdfPCell cell = new PdfPCell(new Phrase("Test"));
        cell.setUseVariableBorders(true);
        cell.setUseBorderPadding(true);
        cell.setFixedHeight(50f);
        cell.setBorderWidthTop(wTop);
        cell.setBorderWidthBottom(wBottom);
        cell.setBorderWidthRight(wRight);
        cell.setBorderWidthLeft(wLeft);
        table.addCell(cell);

        float xPos = 100f, yPos = 500f;
        PdfContentByte[] canvases = PdfPTable.beginWritingRows(writer.getDirectContent());
        table.writeSelectedRows(0, -1, xPos, yPos, canvases);

        String lineContent = canvases[PdfPTable.LINECANVAS].getInternalBuffer().toString();
        List<float[]> moveToCoords = extractCoordinates(lineContent, "m");

        // Top border: variableRectangle draws at (t - wt/2).
        // With expansion (top += wt/2): (yPos + wt/2) - wt/2 = yPos = 500
        assertThat(moveToCoords.get(0)[1])
                .as("Top border y should be at yPos=%s after expansion", yPos)
                .isEqualTo(yPos);

        // Bottom border: variableRectangle draws at (b + wb/2).
        // With expansion (bottom -= wb/2): ((yPos - 50) - wb/2) + wb/2 = yPos - 50 = 450
        assertThat(moveToCoords.get(1)[1])
                .as("Bottom border y should be at yPos - height = %s after expansion", yPos - 50f)
                .isEqualTo(yPos - 50f);

        doc.close();
    }

    /**
     * Verifies that variableRectangle() itself is NOT changed — it still draws
     * borders inward (its public API behavior is preserved).
     */
    @Test
    void variableRectanglePublicApiPreservesInwardDrawing() {
        float left = 100f, bottom = 200f, right = 300f, top = 400f;
        float w = 5f;

        PdfContentByte cb = new PdfContentByte(null);
        Rectangle rect = new Rectangle(left, bottom, right, top);
        rect.setUseVariableBorders(true);
        rect.setBorder(Rectangle.BOX);
        rect.setBorderWidth(w);
        cb.rectangle(rect);

        String content = cb.getInternalBuffer().toString();
        List<float[]> moveToCoords = extractCoordinates(content, "m");

        // variableRectangle() SHOULD still draw inward (public API unchanged):
        // top at t - wt/2, bottom at b + wb/2, right at r - wr/2, left at l + wl/2
        assertThat(moveToCoords.get(0)[1])
                .as("variableRectangle() should still draw top border inward at t - w/2")
                .isEqualTo(top - w / 2f);
        assertThat(moveToCoords.get(1)[1])
                .as("variableRectangle() should still draw bottom border inward at b + w/2")
                .isEqualTo(bottom + w / 2f);
        assertThat(moveToCoords.get(2)[0])
                .as("variableRectangle() should still draw right border inward at r - w/2")
                .isEqualTo(right - w / 2f);
        assertThat(moveToCoords.get(3)[0])
                .as("variableRectangle() should still draw left border inward at l + w/2")
                .isEqualTo(left + w / 2f);
    }

    /**
     * Verifies that getEffectivePadding() public API is preserved.
     * Variable borders: divides by 1 (full border width as padding).
     * Non-variable: divides by 2 (half border width as padding).
     */
    @Test
    void effectivePaddingPublicApiIsPreserved() {
        PdfPCell varCell = new PdfPCell();
        varCell.setBorderWidth(10f);
        varCell.setUseVariableBorders(true);
        varCell.setUseBorderPadding(true);
        varCell.setPaddingLeft(0);

        PdfPCell normCell = new PdfPCell();
        normCell.setBorderWidth(10f);
        normCell.setUseBorderPadding(true);
        normCell.setPaddingLeft(0);

        // Variable borders: borderWidth / 1 = 10
        assertThat(varCell.getEffectivePaddingLeft())
                .as("Variable border effective padding should use full border width (÷1)")
                .isEqualTo(10f);

        // Non-variable borders: borderWidth / 2 = 5
        assertThat(normCell.getEffectivePaddingLeft())
                .as("Non-variable border effective padding should use half border width (÷2)")
                .isEqualTo(5f);
    }

    /**
     * Verifies that getEffectivePadding() with different per-side widths
     * preserves the original behavior (full width for variable borders).
     */
    @Test
    void effectivePaddingPerSidePreservesOriginalBehavior() {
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

        // Variable borders divide by 1 — full width as padding
        assertThat(cell.getEffectivePaddingTop()).isEqualTo(4f);
        assertThat(cell.getEffectivePaddingBottom()).isEqualTo(8f);
        assertThat(cell.getEffectivePaddingLeft()).isEqualTo(12f);
        assertThat(cell.getEffectivePaddingRight()).isEqualTo(6f);
    }

    // ==================== HELPER METHODS ====================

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
}
