# MYSTORE JAVA-RUST API SPECIFICATION (NOT ACTIVE / DEFERRED)

## 1. Current Status
No JNI bridge or native Rust library is compiled or loaded in MyStore (`System.loadLibrary(...)` is not used). All operations execute in Java 11 or existing Android platform native libraries (SQLite, Skia, `zlib`, BoringSSL, ML Kit).

## 2. Reserved Interface Contract (If Needed in the Future)
Should future profiling (`Android Profiler`) identify a genuine CPU-bound pixel or bulk-computation bottleneck that cannot be handled by Java, SQLite, or ML Kit, any future native integration must adhere to the following boundary:

- **Package**: `com.client.mystore.nativebridge`
- **Threading Rule**: Every native method must be invoked exclusively on `AppExecutors.getInstance().io()` or `AppExecutors.getInstance().pdf()`, never on the Main Thread.
- **UI Isolation**: No Android `View`, `Context`, `Activity`, or `Fragment` references may be passed across JNI.
- **Memory Rule**: Prefer direct `ByteBuffer` or `AndroidBitmap_lockPixels` zero-copy pointers with explicit bounds validation and structured error codes returned to Java.
- **Lifecycle & Cancellation**: Long-running native loops must poll a Java-owned cancellation flag (`AtomicBoolean` / native token) before returning results to `TaskCallback<T>`.
