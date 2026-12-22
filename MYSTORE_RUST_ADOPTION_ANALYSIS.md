# MYSTORE RUST ADOPTION ANALYSIS

## 1. Evaluation Criteria
Per project guidelines, Rust (via JNI / `cargo-ndk`) should **only** be considered where measured CPU-bound computation is genuinely heavy enough to outweigh JNI marshaling overhead, NDK build complexity, ABI packaging size (`arm64-v8a`, `armeabi-v7a`, `x86_64`), and maintenance cost.
Rust must **not** be used for:
- Standard Android UI rendering, XML inflation, or navigation.
- Simple SQLite CRUD queries or Cursor iteration.
- Small arithmetic (invoice totals of 5–50 lines, basic KPI sums).

---

## 2. Candidate Evaluation

### Candidate 1: Background Removal / Image Pixel Processing (`BackgroundRemovalActivity`)
- **Current Java Behavior**: Pixel-level image manipulation / masking on product photos.
- **Why Rust Could Help**: Tight loops over millions of RGBA pixels (`width * height`) benefit from Rust's zero-cost abstractions, SIMD/LLVM auto-vectorization, and deterministic memory layout without JVM GC pressure.
- **Is Java Already Sufficient?**: For single-image thumbnails (<1 MP) on a background thread, Java `int[]` pixel arrays are often fast enough. For high-resolution images (4–12 MP) or batch processing, Rust can be noticeably faster.
- **Expected JNI Overhead**: Low relative to work if passing a single `ByteBuffer` / `AndroidBitmap_lockPixels` pointer (zero-copy) rather than copying `int[]` arrays per row.
- **Integration Complexity**: Medium (requires `AndroidBitmap` NDK linking or direct `ByteBuffer`).
- **Benchmarking Necessary?**: **Yes** — benchmark Java `Bitmap` pixel loop vs. Rust on 2 MP and 8 MP test images before adopting.

### Candidate 2: Large-Scale Analytics / Historical Aggregations (`DashboardDao`, `AnalyticsDao`)
- **Current Java Behavior**: Most aggregations (sales sum, margin, top products) are already executed in SQLite via `SUM(...)` and `GROUP BY`.
- **Why Rust Could Help**: Only if complex multi-year statistical forecasting, anomaly detection, or custom time-series smoothing over tens of thousands of rows were done outside SQLite.
- **Is Java Already Sufficient?**: **Yes.** SQLite C engine already performs the heavy aggregation natively, and Java processes only the resulting bucketed summary (e.g., 3–12 data points for `SalesProfitSplineChartView`).
- **Expected JNI Overhead**: High relative to work (serializing/marshaling rows across JNI would cost more than the math itself).
- **Integration Complexity**: High (not justified).
- **Benchmarking Necessary?**: No — SQLite + Java is clearly sufficient.

### Candidate 3: Full-App Backup Compression / Hashing / Verification (`MediaBackupManager`, `ApkVerifier`)
- **Current Java Behavior**: `MediaBackupManager` streams files through `java.util.zip.ZipOutputStream`; `ApkVerifier` verifies SHA-256 digests.
- **Why Rust Could Help**: Native `zlib`/`zstd` or `sha2` crates can be slightly faster for very large media archives.
- **Is Java Already Sufficient?**: **Yes.** Android's `java.util.zip` and `MessageDigest` (`SHA-256`) already delegate to native C (`zlib` / BoringSSL) under the hood via ART intrinsics/JNI.
- **Expected JNI Overhead**: Unnecessary duplication of Android's existing native libraries.
- **Integration Complexity**: Medium–High.
- **Benchmarking Necessary?**: No.

### Candidate 4: Invoice Calculations & Document Layout (`TaxInvoiceCalculator`, `InvoicePdfGenerator`)
- **Current Java Behavior**: Calculates HT/TVA/TTC for invoice line items and draws onto Android `PdfDocument` (`Canvas`).
- **Why Rust Could Help**: None — `PdfDocument` and `StaticLayout` (for Arabic RTL shaping) are Android framework Java/Skia APIs that cannot be replaced by Rust without losing Android text shaping.
- **Is Java Already Sufficient?**: **Yes.**
- **Expected JNI Overhead**: Counterproductive.
- **Integration Complexity**: Not applicable.
- **Benchmarking Necessary?**: No.

---

## 3. Conclusion & Recommendation
**Do not introduce Rust in the initial optimization phases.**
Almost all confirmed bottlenecks in MyStore (B-01 through B-08) are caused by **Main-Thread blocking (SQLite I/O, synchronous `BitmapFactory` decoding, un-debounced searches, `notifyDataSetChanged()`, and ad-hoc threads)** — not by Java CPU computation limits. Fixing threading, caching, SQL queries, and `DiffUtil` in pure Java 11 will yield far greater real-world responsiveness with zero NDK/JNI complexity.

Rust should only be revisited **after** Phase 2–4 Java optimizations are complete and **only** if profiling (`Android Profiler`) proves a CPU-bound bottleneck in high-resolution image processing (`BackgroundRemovalActivity`).
