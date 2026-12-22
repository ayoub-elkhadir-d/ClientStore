# MyStore – Payment Receipt Remaining Balance & Paid Input Fix

## Root Cause
In [CreateSalesInvoiceActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/CreateSalesInvoiceActivity.java), `updatePosRemainingUi()` never toggled visibility of `tv_pos_remaining_amount` or the amount paid input row (`et_pos_amount_paid`), leaving both visible even when `Paid` (`STATUS_PAID`) was selected or `totalNet <= 0`.

## Implemented Fix
- Added `android:id="@+id/layout_pos_amount_row"` (default `android:visibility="gone"`) around `et_pos_amount_paid` and `tv_pos_remaining_amount` in [activity_create_sales_invoice.xml](file:///C:/Users/safiy/Client/app/src/main/res/layout/activity_create_sales_invoice.xml#L732-L742).
- Updated `tv_pos_footer_net` text color to `?attr/themePrimaryText` in [activity_create_sales_invoice.xml](file:///C:/Users/safiy/Client/app/src/main/res/layout/activity_create_sales_invoice.xml#L654) for Dark Mode contrast across all themes.
- Updated `updatePosRemainingUi()` in [CreateSalesInvoiceActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/CreateSalesInvoiceActivity.java#L637-L660):
  - When `STATUS_PAID` is selected: hides `layout_pos_amount_row`, `et_pos_amount_paid`, and `tv_pos_remaining_amount` (`View.GONE`).
  - When `STATUS_PARTIAL` or `STATUS_UNPAID` is selected: shows `layout_pos_amount_row` and `et_pos_amount_paid` (`View.VISIBLE`); shows `tv_pos_remaining_amount` only when `totals.totalNet > 0`.

## Verification on Device (`R92WC0ZV05Z`)
- `16_receipt_paid_empty.png` & `16c_receipt_paid_with_item.png`: `Paid` (`مدفوعة`) hides both `et_pos_amount_paid` and `tv_pos_remaining_amount` with no blank gap; `50 د.م` total text is crisp.
- `17_receipt_partial_visible_input.png`: `Partially Paid` (`مدفوعة جزئياً`) shows `et_pos_amount_paid` (`50.00`) and `المبلغ المتبقي: 0.00`.
- `18_receipt_unpaid_visible_input.png`: `Unpaid` (`غير مدفوعة`) shows `0` and `المبلغ المتبقي: 50.00`.
- `09_receipt_unsaved_dialog_dark.png`: Unsaved changes confirmation dialog verified on Back press without saving.
