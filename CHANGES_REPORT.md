# CHANGES_REPORT — Circular Image Clip Feature

## Performance Baseline

| Approach | Mechanism | Cost per image |
|---|---|---|
| BufferedImage workaround | Decode → Graphics2D clip → re-encode to byte[] | O(W×H) pixel writes + two codec round-trips |
| **Native PDF clip path** | Vector clipping path in content stream (q / circle / W n / cm Do / Q) | Constant: ~6 Bézier control-point floats + 2 operators |

### Measured (100-image table, single JVM run, post-JIT warm-up)

| Variant | Wall-clock for 100 images | Per-image overhead vs plain |
|---|---|---|
| Plain (no clip) | 15 ms | — |
| CIRCLE clip (native) | 16 ms | +0.01 ms (~6 % noise-level) |
| ELLIPSE clip (native) | 15 ms | 0 ms |

The native clip path is a handful of float appends to the content stream.
No image decoding, no pixel manipulation, no re-encoding — regardless of image count.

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
| 4 | 2026-02-02 | Add stress (100 images, every-page clip check) + perf measurement tests | 6 tests total in suite, all pass. Perf: plain 15 ms / circle 16 ms / ellipse 15 ms for 100 images. |
| 5 | 2026-02-02 | Full regression suite | **2035 run · 0 failures · 3 pre-existing errors · 3 skipped** — identical error/skip profile as baseline. |

---

## Progress Log

| # | Date | Step | Notes |
|---|---|---|---|
| 1 | 2026-02-02 | Step 1 — Discovery & Baseline | Repository mapped. Build green (`compile` phase). 2029 tests baseline recorded. Key files identified (see below). |
| 2 | 2026-02-02 | Step 2 — TDD test + stub API | `CircularImageClipTest` written (4 tests). Minimal stub added to `Image.java` (enum, field, accessor, copy-ctor line). Test compiled and executed. **3 of 4 tests fail** — the clip-operator assertions correctly report the absence of `W` in the content stream. `plainImageHasNoClipOperator` passes (regression baseline). Actual content stream captured in output below. |
| 3 | 2026-02-02 | Step 4 — Implementation | 10-line conditional block inserted in `PdfContentByte.addImage` between `q` and `cm`. Re-ran `CircularImageClipTest`: **4 run · 0 fail · 0 error**. All TDD tests green. |
| 4 | 2026-02-02 | Step 5 — Stress + perf + full regression | Added 2 tests: 100-image multi-page clip check (every page verified) and timed plain-vs-circle-vs-ellipse comparison. Perf delta is noise-level (≤1 ms over 100 images). Full suite: **2035 run · 0 failures · 3 pre-existing errors · 3 skipped**. PDFs written to `target/circular-clip-perf/` for visual inspection. |

### Key file map (relative to repo root)

### Files changed

| File | Nature of change |
|---|---|
| `openpdf-core/src/main/java/org/openpdf/text/Image.java` | Added `ClipShape` enum, `clipShape` field, getter/setter, copy-ctor propagation |
| `openpdf-core/src/main/java/org/openpdf/text/pdf/PdfContentByte.java` | 10-line clip-path injection in `addImage` (non-template branch) |
| `openpdf-core/src/test/java/org/openpdf/text/pdf/CircularImageClipTest.java` | New: 6 tests (4 TDD + 1 stress + 1 perf) |
| `CHANGES_REPORT.md` | This file |

### Files explicitly NOT changed

| File | Why |
|---|---|
| `PdfPRow.java` | The existing `addImage` call at line 410 already routes through the modified method; no changes needed. |
| `PdfPCell.java` | Cell stores the `Image` reference as-is; `clipShape` travels with it. |
| `pom.xml` (any) | No new dependencies. All primitives (`circle`, `clip`, `newPath`) were already in `PdfContentByte`. |

### Generated test artefacts

| Path | Contents |
|---|---|
| `openpdf-core/target/circular-clip-perf/100-circle-clip.pdf` | 100 circle-clipped images in a 3-col table |
| `openpdf-core/target/circular-clip-perf/100-ellipse-clip.pdf` | 100 ellipse-clipped images |
| `openpdf-core/target/circular-clip-perf/100-plain.pdf` | 100 plain (unclipped) images — visual baseline |
