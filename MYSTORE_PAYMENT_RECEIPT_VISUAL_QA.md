# MyStore – Payment Receipt Visual QA

## Verified Screens (`R92WC0ZV05Z`, `SM_A055F`)
- **Receipt List (`36_receipt_cards_ar.png`):** Cards display `إيصال الدفع` with Western Arabic digits (`0123456789`).
- **Receipt Creation (`37_receipt_create_ar.png`):** Header displays `إنشاء إيصال جديد`; clearing `Partially Paid` input preserves status and keeps input visible; `Paid` hides input and remaining balance (`16_receipt_paid_empty.png`, `16c_receipt_paid_with_item.png`).
- **Receipt Details & White PDF Preview (`38_receipt_details_realized_profit.png`):**
  - Header: `تفاصيل الإيصال • INV-0019`.
  - Document title: single `إيصال الدفع` (no duplicate subtitle, no `سند`).
  - Receipt number: `رقم الإيصال : INV-0019`.
  - Summary: `150.00 د.م` total, `50.00 د.م` paid, `100.00 د.م` remaining (dark navy on white background in Dark Mode).
- **Realized Profit Card (`38_receipt_details_realized_profit.png`):** Internal card displays `الأرباح المحققة` (`150.00 د.م` sales, `3,000.00 د.م` cost, `-2,850.00 د.م` profit) without exposing profit or purchase cost on customer-facing PDF/print exports.
