# MyStore – Receipt Balance Visibility Fix

## Root Cause
`InvoicePdfGenerator` and `TaxInvoiceDocumentGenerator` resolved the Remaining Balance text color via `ThemeManager.getThemeColor(context, R.attr.themePrimaryText)`. In Dark Mode, `themePrimaryText` resolves to a light color intended for dark UI backgrounds, rendering Remaining Balance in extremely light gray against the white PDF/print page.

## Fix Applied
- [InvoicePdfGenerator.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/utils/InvoicePdfGenerator.java): Used `COLOR_NAVY_DARK` (`0xFF0F2942`) for Remaining Balance and `COLOR_TEXT_DARK` for Amount Paid on the white receipt surface, independent of UI Light/Dark mode.
- [TaxInvoiceDocumentGenerator.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/utils/TaxInvoiceDocumentGenerator.java): Used `COLOR_NAVY` (`0xFF1E3A8A`) for Remaining Balance on the white Tax Invoice surface.
- Removed the duplicated subtitle in `InvoicePdfGenerator` and centered the single document title cleanly.

## Verification
- Verified on `R92WC0ZV05Z` in Dark Mode (`33_receipt_list_ar_fixed.png` / `38_receipt_details_realized_profit.png`): `INV-0019` displays `المجموع الكلي: 150.00 د.م`, `المبلغ المدفوع: 50.00 د.م`, and crisp high-contrast `المبلغ المتبقي: 100.00 د.م`.
