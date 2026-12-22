# MyStore – Customer & Payment Regression Report

## 1. Automated Verification
- `:app:assembleDebug` compiled cleanly after all schema, DAO, UI, and localization updates.
- `CustomerPaymentStatusTest` (5/5 passing):
  - Phone normalization & walk-in name detection.
  - `PAID` / `UNPAID` / `PARTIAL` reconciliation and negative/overpayment clamping.
  - Incremental payment receipt accumulation without premature `PAID` state.
  - Strict separation between `DOMAIN_TAX_INVOICE` and `DOMAIN_PAYMENT_RECEIPT`.
- `TaxInvoiceNoStockDeductionTest` preserved: Tax Invoice creation/editing never modifies product stock.

## 2. Remaining Limitations
- Full end-to-end UI flow after v19 migration should be spot-checked interactively on an unlocked device for both Light Mode and Arabic/French/English locales.
- Pre-existing `ProductModelTest.testThemeManager10ThemesDefinition` assertion (`expected:<10> but was:<8>`) remains unchanged outside this task's scope.
