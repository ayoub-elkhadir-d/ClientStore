# MYSTORE RUST BENCHMARKS & MEASUREMENT POLICY

## 1. Benchmark Status
No Rust/JNI binary was integrated in Phase 4 because all identified bottlenecks in Phases 1–3 were I/O, threading, Bitmap-decoding, and `RecyclerView`-diffing issues—none were Java CPU bottlenecks. Per project rules (*"Do not claim Rust is faster without measured evidence"*), no synthetic or fabricated benchmark numbers are reported.

## 2. Existing Native Execution Paths Already Active in MyStore
Without adding Rust, MyStore already delegates its heaviest workloads to native C/C++ libraries built into Android and Google Play Services:
1. **Database Aggregations**: SQLite C engine (`DashboardDao`, `AnalyticsDao`, `SalesInvoiceDao`, `SupplierDao`) with Phase 2's v16 indexes.
2. **Image Decoding & Caching**: `Glide` 4.16.0 + Android `BitmapFactory` / Skia native decoders off the Main Thread.
3. **Background Removal**: Google ML Kit Subject Segmentation (`play-services-mlkit-subject-segmentation`) native on-device inference.
4. **Compression & Hashing**: `java.util.zip` (`zlib`) and `MessageDigest` (BoringSSL).

## 3. Future Benchmark Protocol (If Rust Is Reconsidered)
If a future feature introduces heavy custom CPU loops (e.g., custom multi-megapixel image filters):
1. Measure baseline Java execution time across 10 warm runs on a physical `arm64-v8a` device using `System.nanoTime()` and `Android Profiler`.
2. Measure equivalent Rust + JNI execution time including marshaling overhead.
3. Retain Rust **only** if median latency improves meaningfully (e.g., ≥2×) with zero regression in memory or stability.
