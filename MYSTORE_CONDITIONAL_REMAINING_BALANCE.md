# MyStore – Conditional Visibility of Remaining Balance Field

## 1. Implementation
- **[view_tax_invoice_form.xml](file:///C:/Users/safiy/Client/app/src/main/res/layout/view_tax_invoice_form.xml)**:
  - Assigned `android:id="@+id/ll_tax_pay_remaining_col"` and `android:visibility="gone"` to the Remaining Balance column inside the Payment summary strip.
- **[CreateTaxInvoiceActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/CreateTaxInvoiceActivity.java)**:
  - In `updatePaymentStatusUiOnly()`, `llTaxPayRemainingCol` is set to `View.GONE` when `STATUS_PAID` is active (leaving no empty gap as `Total` and `Paid` expand evenly) and `View.VISIBLE` when `STATUS_PARTIAL` or `STATUS_UNPAID` is active.
  - Internal `invoice.getRemainingAmount()` and `PaymentStatusHelper` calculations remain unchanged (`0.0` for `PAID`, `total - paid` for `PARTIAL`, `total` for `UNPAID`).

## 2. Verification
| Status | Remaining Balance Field | Paid Amount | Internal Remaining |
|---|---|---|---|
| Paid (`PAID`) | Hidden (`View.GONE`) | Equals `totalTtc` | `0.00` |
| Partially Paid (`PARTIAL`) | Visible (`View.VISIBLE`) | Editable (`0 < paid < totalTtc`) | `totalTtc - amountPaid` |
| Unpaid (`UNPAID`) | Visible (`View.VISIBLE`) | `0.00` | `totalTtc` |

- Verified `:app:assembleDebug` and `:app:testDebugUnitTest --tests com.client.mystore.utils.CustomerPaymentStatusTest`.
