# MyStore – Numeral Formatting & Customer Form Regression Report

## 1. Automated Verification
- `:app:assembleDebug`: Compiled cleanly after all `LocaleManager`, XML, and Activity/DAO updates.
- `LocaleManagerTest`: Verified `ar-MA-u-nu-latn` produces Western `0123456789` digits in `NumberFormat` and `SimpleDateFormat`, and verified `toWesternDigits(...)` converts all Eastern/Extended Arabic-Indic digits while preserving RTL text.
- `CustomerPaymentStatusTest`: Verified `DOMAIN_TAX_INVOICE` vs `DOMAIN_PAYMENT_RECEIPT` domain separation and payment status reconciliation.
- `TaxInvoiceNoStockDeductionTest`: Verified Tax Invoice operations never deduct product stock.
