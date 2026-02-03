# CHANGES_REPORT — Circular Image Clip Feature

## Performance Baseline

| Approach | Mechanism | Cost per image |
|---|---|---|
| BufferedImage workaround | Decode → Graphics2D clip → re-encode to byte[] | O(W×H) pixel writes + two codec round-trips |
| **Native PDF clip path** | Vector clipping path in content stream (q / circle / W n / cm Do / Q) | Constant: ~6 Bézier control-point floats + 2 operators |

Measurements will be captured in Step 5 (100-image stress test).

---

## Design Decisions

| Decision | Rationale |
|---|---|
| Public inner enum `Image.ClipShape` (NONE / CIRCLE / ELLIPSE) | Extensible without boolean-flag sprawl; mirrors how iText/OpenPDF already gates behaviour on enums |
| Clip path injected in `PdfContentByte.addImage` (non-template branch only) | This is the single code-path that all JPEG/PNG/GIF images traverse, including those in PdfPCell. Templates are a separate, rare case. |
| Clip path emitted *before* the image `cm` (in page coordinates) | PDF clip state is sticky within a graphics-state save/restore (`q…Q`). Drawing the clip in page coords and then applying `cm` to the image keeps the math straightforward: `cx = e + a/2`, `cy = f + d/2`, `r = min(|a|,|d|) / 2`. |
| Reuse existing `circle()`, `ellipse()`, `clip()`, `newPath()` primitives | These already emit the correct Bézier operators. No new content-stream helpers needed. |
| Copy constructor propagates `clipShape` | Consistent with every other field in `Image(Image)`. Ensures `Image.getInstance(img)` clones preserve the flag (critical in PdfPRow rotation path, line 375). |

---

## TDD Log

| # | Date | Action | Result |
|---|---|---|---|
| 1 | 2026-02-02 | Baseline test run (openpdf-core) | 2029 tests, 0 failures, 3 pre-existing errors (FontTest / macOS Courier.ttc), 3 skipped |
| 2 | 2026-02-02 | Write `CircularImageClipTest` (4 tests) + stub API (enum + field + get/set + copy ctor) | **4 run · 3 FAIL · 1 pass** — exactly the expected TDD state (see below) |
| 3 | 2026-02-02 | Implement clip injection in `PdfContentByte.addImage` | 10-line block inserted between `q` and `cm`. All 4 TDD tests **PASS** (4 run · 0 fail · 0 error). |
| 4 | — | Full regression + 100-image perf test | *Pending* |

---

## Progress Log

| # | Date | Step | Notes |
|---|---|---|---|
| 1 | 2026-02-02 | Step 1 — Discovery & Baseline | Repository mapped. Build green (`compile` phase). 2029 tests baseline recorded. Key files identified (see below). |
| 2 | 2026-02-02 | Step 2 — TDD test + stub API | `CircularImageClipTest` written (4 tests). Minimal stub added to `Image.java` (enum, field, accessor, copy-ctor line). Test compiled and executed. **3 of 4 tests fail** — the clip-operator assertions correctly report the absence of `W` in the content stream. `plainImageHasNoClipOperator` passes (regression baseline). Actual content stream captured in output below. |
| 3 | 2026-02-02 | Step 4 — Implementation | 10-line conditional block inserted in `PdfContentByte.addImage` between `q` and `cm`. Re-ran `CircularImageClipTest`: **4 run · 0 fail · 0 error**. All TDD tests green. |

### Key file map (relative to repo root)

| Role | Path | Critical lines |
|---|---|---|
| Image model | `openpdf-core/src/main/java/org/openpdf/text/Image.java` | Fields: 232–416; Copy ctor: 435–480 |
| Content-stream writer | `openpdf-core/src/main/java/org/openpdf/text/pdf/PdfContentByte.java` | `addImage` (7-param): 1443–1528; `circle`: 1044–1051; `clip`: 686; `newPath`: 1314; `ellipse`: 2081 |
| Table-cell image render | `openpdf-core/src/main/java/org/openpdf/text/pdf/PdfPRow.java` | `writeCells` image block: 373–413 |
| Cell model | `openpdf-core/src/main/java/org/openpdf/text/pdf/PdfPCell.java` | Image ctor: 169–193; setter: 790 |
| Existing image tests | `openpdf-core/src/test/java/org/openpdf/text/ImageTest.java` | JUnit 5 / AssertJ patterns |
| Test image resources | `openpdf-core/src/test/resources/imageTest/ImageTest.{png,jpg}` | Usable as fixture |
