# MyStore – Payment Status Workflow

## 1. Status Options & Calculations
- Supported statuses: `PAID`, `PARTIAL`, `UNPAID` localized in Arabic (`مدفوعة`, `مدفوعة جزئياً`, `غير مدفوعة`), French (`Payée`, `Partiellement payée`, `Non payée`), and English (`Paid`, `Partially Paid`, `Unpaid`).
- `PaymentStatusHelper.java` enforces:
  - `PAID` -> `amountPaid = total`, `remaining = 0`
  - `UNPAID` -> `amountPaid = 0`, `remaining = total`
  - `PARTIAL` -> editable `amountPaid` clamped to `[0, total]`, auto-reconciling to `PAID` or `UNPAID` at boundaries.
  - `applyIncrementalPayment(...)` ensures partial receipts never prematurely mark an invoice as `PAID`.

## 2. Document Cards & Receipt Semantics
- `TaxInvoiceAdapter` and `SalesInvoiceAdapter` render semantic status pills (`bg_status_pill_success`, `bg_status_pill_warning`, `bg_status_pill_error`).
- `SalesInvoiceAdapter` keeps Delivery Note (`BON_LIVRAISON`) badges separate from payment status.
- Standalone Payment Receipts record actual received amounts without inventing a fake invoice debt.
