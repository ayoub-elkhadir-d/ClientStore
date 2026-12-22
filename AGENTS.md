# Project Rules — Client Store (`com.client.mystore`)

## Stack & Architecture
- **Java only** (Java 11). Never use Kotlin.
- **XML layouts only** (Material 3 DayNight, `styles_stitch.xml`). Never use Jetpack Compose.
- **AppCompatActivity**: New activities must extend `BaseActivity` to preserve `AuthGateActivity`, `MandatoryUpdateActivity`, RTL (`ar`) locale, and `ThemeManager`.
- **Existing architecture**: Direct `SQLiteOpenHelper` (`DatabaseHelper`), plain Java POJOs (`models/`), `RecyclerView` adapters (`adapters/`), and singleton/static helpers (`utils/`). Do not introduce Hilt, Room, ViewModel, or Compose.

## Preservation & Reuse
- Preserve all existing features, business logic, and the `invoices` table (photo purchase receipts; use `sales_invoices` for line-item sales).
- Do not rewrite working code without a clear reason.
- Reuse existing components, utilities, drawables (`bg_kpi_*`, `bg_status_pill_*`, `view_kpi_card`, `view_empty_state`), and models.

## Token-Efficiency Rules
- Read only files relevant to the current task; use line ranges for large files (`DatabaseHelper.java`, `MainActivity.java`, `TASKS.md`).
- Never scan the entire project repeatedly or reload/summarize large files unnecessarily.
- Do not rediscover info already in `PROJECT_AUDIT.md`, `STITCH_SCREEN_INVENTORY.md`, or `TASKS.md`.
- Do not generate unnecessary documentation, print entire files, or output large logs/lengthy explanations.

## Task Workflow
1. Read the task description and acceptance criteria.
2. Identify the minimum files required.
3. Inspect only those files and their necessary dependencies.
4. Implement the task.
5. Run relevant tests and build checks (`:app:assembleDebug`, `:app:testDebugUnitTest`).
6. Update `TASKS.md` with a short status.
7. Report only changed files, test results, and blockers.
8. Implement one task at a time; stop and wait for the next task when complete.
