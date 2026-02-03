# CHANGES_REPORT — Circular Image Clip Feature

## Performance Baseline

| Approach | Mechanism | Cost per image |
|---|---|---|
| BufferedImage workaround | Decode → Graphics2D clip → re-encode to byte[] | O(W×H) pixel writes + two codec round-trips |
| **Native PDF clip path** | Vector clipping path in content stream (q / circle / W n / cm Do / Q) | Constant: ~6 Bézier control-point floats + 2 operators |

### Measured (100-image table, single JVM run, post-JIT warm-up)

#### Native shapes — zero per-shape overhead

| Variant | Wall-clock for 100 images | Per-image overhead vs plain |
|---|---|---|
| Plain (no clip) | 13 ms | — |
| CIRCLE clip (native) | 13 ms | 0 ms |
| ELLIPSE clip (native) | 14 ms | ≤0.01 ms (noise) |
| SQUARE clip (native) | 13 ms | 0 ms |

#### Native vs BufferedImage workaround (CIRCLE, 100 images)

| Approach | Wall-clock | What happens per image |
|---|---|---|
| BufferedImage workaround | 134 ms | decode → `Graphics2D.setClip(Ellipse2D)` → draw → `ImageIO.write` (PNG re-encode) → `Image.getInstance(byte[])` |
| **Native PDF clip path** | **15 ms** | `image.setClipShape(CIRCLE)` — clip operators emitted at render time, no pixel work |
| **Speedup** | **8.9×** | |

The native clip path is a handful of float appends to the content stream.
No image decoding, no pixel manipulation, no re-encoding — regardless of image count.

---

## Design Decisions

| Decision | Rationale |
|---|---|
| Public inner enum `Image.ClipShape` (NONE / CIRCLE / ELLIPSE / SQUARE) | Extensible without boolean-flag sprawl; mirrors how iText/OpenPDF already gates behaviour on enums |
| Clip path injected in `PdfContentByte.addImage` (non-template branch only) | This is the single code-path that all JPEG/PNG/GIF images traverse, including those in PdfPCell. Templates are a separate, rare case. |
| Clip path emitted *before* the image `cm` (in page coordinates) | PDF clip state is sticky within a graphics-state save/restore (`q…Q`). Drawing the clip in page coords and then applying `cm` to the image keeps the math straightforward: `cx = e + a/2`, `cy = f + d/2`, `r = min(|a|,|d|) / 2`. |
| Reuse existing `circle()`, `ellipse()`, `rectangle()`, `clip()`, `newPath()` primitives | These already emit the correct path operators. No new content-stream helpers needed. |
| SQUARE reuses `min(width, height)` — same governing dimension as CIRCLE | Keeps the mental model uniform: CIRCLE and SQUARE both inscribe in the smaller axis; ELLIPSE fills both axes. RECTANGLE would duplicate NONE. |
| Copy constructor propagates `clipShape` | Consistent with every other field in `Image(Image)`. Ensures `Image.getInstance(img)` clones preserve the flag (critical in PdfPRow rotation path, line 375). |

---

## TDD Log

| # | Date | Action | Result |
|---|---|---|---|
| 1 | 2026-02-02 | Baseline test run (openpdf-core) | 2029 tests, 0 failures, 3 pre-existing errors (FontTest / macOS Courier.ttc), 3 skipped |
| 2 | 2026-02-02 | Write `CircularImageClipTest` (4 tests) + stub API (enum + field + get/set + copy ctor) | **4 run · 3 FAIL · 1 pass** — exactly the expected TDD state (see below) |
| 3 | 2026-02-02 | Implement clip injection in `PdfContentByte.addImage` | 10-line block inserted between `q` and `cm`. All 4 TDD tests **PASS** (4 run · 0 fail · 0 error). |
| 4 | 2026-02-02 | Add stress (100 images, every-page clip check) + perf measurement tests | 6 tests total in suite, all pass. Perf: plain 15 ms / circle 16 ms / ellipse 15 ms for 100 images. |
| 5 | 2026-02-02 | Full regression (pre-SQUARE) | **2035 run · 0 failures · 3 pre-existing errors · 3 skipped** |
| 6 | 2026-02-02 | SQUARE TDD cycle: stub enum constant + 2 tests → FAIL (`expected: "re" but was: "c"`) → add `rectangle()` branch → all 8 tests PASS | Perf: all four shapes at 15 ms / 100 images |
| 7 | 2026-02-02 | Full regression (post-SQUARE) | **2037 run · 0 failures · 3 pre-existing errors · 3 skipped** |
| 8 | 2026-02-02 | BufferedImage workaround benchmark added | 9th test (`performanceBufferedWorkaroundVsNative`) measures end-to-end decode→clip→re-encode per image. Result: native 16 ms vs workaround 148 ms = **9.3×** speedup over 100 images. |
| 9 | 2026-02-02 | Test-validity audit — vacuous-pass elimination | Two systematic defects found across 6 tests: (a) missing `Do` assertion — W-absence/presence check would pass on an empty page; (b) missing shape-specific path-operator check before `W` — any clip shape would satisfy a bare `contains("W")`. Fixed all affected tests: every clipped-image test now asserts `Do` present, correct path operator (`c` for CIRCLE/ELLIPSE, `re` for SQUARE) immediately before `W`, and `n` immediately after `W`. All 9 tests pass. |
| 10 | 2026-02-02 | Full regression (post-audit) | **2038 run · 0 failures · 3 pre-existing errors · 3 skipped** |

---

## Progress Log

| # | Date | Step | Notes |
|---|---|---|---|
| 1 | 2026-02-02 | Step 1 — Discovery & Baseline | Repository mapped. Build green (`compile` phase). 2029 tests baseline recorded. Key files identified (see below). |
| 2 | 2026-02-02 | Step 2 — TDD test + stub API | `CircularImageClipTest` written (4 tests). Minimal stub added to `Image.java` (enum, field, accessor, copy-ctor line). Test compiled and executed. **3 of 4 tests fail** — the clip-operator assertions correctly report the absence of `W` in the content stream. `plainImageHasNoClipOperator` passes (regression baseline). Actual content stream captured in output below. |
| 3 | 2026-02-02 | Step 4 — Implementation | 10-line conditional block inserted in `PdfContentByte.addImage` between `q` and `cm`. Re-ran `CircularImageClipTest`: **4 run · 0 fail · 0 error**. All TDD tests green. |
| 4 | 2026-02-02 | Step 5 — Stress + perf + full regression | Added 2 tests: 100-image multi-page clip check (every page verified) and timed plain-vs-circle-vs-ellipse comparison. Perf delta is noise-level (≤1 ms over 100 images). Full suite: **2035 run · 0 failures · 3 pre-existing errors · 3 skipped**. PDFs written to `target/circular-clip-perf/` for visual inspection. |
| 5 | 2026-02-02 | SQUARE addition (full TDD cycle) | `SQUARE` added to enum (stub). Two tests written: path-operator precision check (`re` before `W`) and PdfPCell integration. Tests fail as expected (`"c"` not `"re"`). `rectangle()` branch added to `PdfContentByte`. All 8 tests pass. Perf updated: all four shapes at 15 ms / 100 images. Full regression: **2037 run · 0 failures · 3 pre-existing errors · 3 skipped**. |
| 6 | 2026-02-02 | BufferedImage workaround benchmark | End-to-end benchmark added: decode → Graphics2D Ellipse2D clip → PNG re-encode, 100 images. Native 16 ms vs workaround 148 ms = **9.3×** speedup. |
| 7 | 2026-02-02 | Test-validity audit | Six tests had vacuous-pass paths: (a) no `Do` check — W presence/absence would pass on an empty page; (b) no shape-specific path-operator check before `W` — any shape would satisfy `contains("W")`. All six fixed. Every clipped-image test now asserts: `Do` present, correct predecessor (`c` / `re`) before `W`, `n` after `W`. 9 tests, 0 failures. Full regression: **2038 run · 0 failures · 3 pre-existing errors · 3 skipped**. |

### Key file map (relative to repo root)

### Files changed

| File | Nature of change |
|---|---|
| `openpdf-core/src/main/java/org/openpdf/text/Image.java` | Added `ClipShape` enum, `clipShape` field, getter/setter, copy-ctor propagation |
| `openpdf-core/src/main/java/org/openpdf/text/pdf/PdfContentByte.java` | 10-line clip-path injection in `addImage` (non-template branch) |
| `openpdf-core/src/test/java/org/openpdf/text/pdf/CircularImageClipTest.java` | New: 9 tests (5 shape TDD + 2 integration + 1 stress + 1 perf + 1 native-vs-workaround) |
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
| `openpdf-core/target/circular-clip-perf/100-square-clip.pdf` | 100 square-clipped images |
| `openpdf-core/target/circular-clip-perf/100-plain.pdf` | 100 plain (unclipped) images — visual baseline |
