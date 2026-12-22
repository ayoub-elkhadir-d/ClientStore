# MYSTORE SELECTIVE RUST INTEGRATION DECISION

## 1. Decision Summary
**Decision: Do NOT introduce Rust/JNI into MyStore at this stage.**
Per the Phase 4 decision rule (*"If no meaningful Rust candidate exists, do not force Rust into the application. Document why Java is currently the better solution"*), MyStore remains **100% Java 11 + XML** without adding Cargo/NDK native modules.

## 2. Re-Evaluation of Candidates from `MYSTORE_RUST_ADOPTION_ANALYSIS.md`
1. **Background Removal (`BackgroundRemovalActivity` / `ImageUtils.processAndSaveProductImage`)**:
   - Inspection of `BackgroundRemovalActivity.java` confirms that subject segmentation is already powered by **Google ML Kit Subject Segmentation** (`com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1`), which executes natively on-device off the Main Thread.
   - Replacing or wrapping ML Kit's native segmentation pipeline with custom Rust code would add complexity without improving segmentation quality or speed.
2. **Dashboard & Analytics Aggregations (`DashboardDao`, `AnalyticsDao`, `SupplierDao`)**:
   - Heavy `SUM()`, `COUNT()`, and `GROUP BY` aggregations already execute inside **SQLite's C engine** (with Phase 2's non-destructive indexes and offloaded `AppExecutors` execution).
   - Passing rows across JNI into Rust would introduce serialization/marshaling overhead greater than the remaining Java formatting/chart-point mapping.
3. **Backup Compression & APK Verification (`MediaBackupManager`, `ApkVerifier`)**:
   - `java.util.zip.ZipOutputStream` and `java.security.MessageDigest` (`SHA-256`) already delegate to Android's native C `zlib` and BoringSSL implementations.
4. **PDF Generation & RTL Arabic Shaping (`InvoicePdfGenerator`, `TaxInvoiceDocumentGenerator`)**:
   - Relies on Android's `PdfDocument`, `Canvas`, and `StaticLayout` (Skia/HarfBuzz) for accurate Arabic RTL shaping and French accents. Rust cannot replace these framework APIs without re-implementing text shaping and increasing APK size significantly.

## 3. Build & Compatibility Rationale
- **Toolchain**: `cargo` and `rustc` are not configured in the current build environment, and `local.properties` specifies only `sdk.dir` without an NDK dependency.
- **APK Size & ABI Maintenance**: Avoiding unnecessary `.so` libraries across `arm64-v8a`, `armeabi-v7a`, and `x86_64` keeps the APK lean, preserves instant Gradle build times, and eliminates NDK/JNI crash surfaces.
- **What Remains in Java**: 100% of application logic, `AppExecutors`, SQLite DAOs, Glide image caching, `DiffUtil` adapters, and ML Kit / `PdfDocument` integrations.
