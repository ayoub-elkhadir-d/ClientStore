# MyStore – Western Arabic Numerals Standard

## 1. Centralized Formatting Strategy
- **[LocaleManager.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/utils/LocaleManager.java)**:
  - `localeForCode("ar")` returns `Locale.forLanguageTag("ar-MA-u-nu-latn")`, preserving Arabic RTL layout and Arabic localized strings while forcing the Latin/Western numbering system (`0123456789`) for `NumberFormat`, `DateFormat`, `SimpleDateFormat`, and `String.format(Locale.getDefault(), ...)`.
  - Added `toWesternDigits(String)` to normalize any Eastern Arabic-Indic (`\u0660-\u0669`) or Extended Arabic-Indic (`\u06F0-\u06F9`) digits to ASCII `0-9` without altering surrounding RTL text or punctuation.
  - Added `createWesternNumberFormat(Context)` setting `DecimalFormatSymbols.setZeroDigit('0')`, used in `formatNumber(...)` and `formatCurrency(...)`.
- **Date Group Headers**:
  - Updated [SalesInvoiceAdapter.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/adapters/SalesInvoiceAdapter.java) and [TaxInvoicesFragment.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/fragments/TaxInvoicesFragment.java) to normalize date headers with `LocaleManager.toWesternDigits(...)`.
- **Preservation**: Stored SQLite numeric fields and monetary calculations remain unchanged.
