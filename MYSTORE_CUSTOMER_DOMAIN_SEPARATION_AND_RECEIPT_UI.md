# MyStore – Customer Domain Separation & Payment Receipt UI

## 1. Strict Customer Domain Separation
- **Model (`TaxCustomer.java`):** Added `DOMAIN_TAX_INVOICE = "TAX_INVOICE"` and `DOMAIN_PAYMENT_RECEIPT = "PAYMENT_RECEIPT"` with `customerDomain` field.
- **Database Migration (`DatabaseHelper.java` v19):** Non-destructively added `customer_domain TEXT DEFAULT 'TAX_INVOICE'` to `tax_customers`. Existing receipt-only customers (referenced in `sales_invoices` and not in `tax_invoices`) are classified as `PAYMENT_RECEIPT`; all Tax Invoice customers remain `TAX_INVOICE`.
- **DAO Isolation (`TaxInvoiceDao.java`, `SalesInvoiceDao.java`):**
  - `getCustomersByDomain(domain)` filters queries strictly by `COALESCE(customer_domain, 'TAX_INVOICE') = ?`.
  - `findExistingCustomer(db, domain, phone, ice, ifNumber, email)` checks duplicates **only within the target domain** and never matches by name alone.
  - `CreateTaxInvoiceActivity` uses `DOMAIN_TAX_INVOICE`; `CreateSalesInvoiceActivity` uses `DOMAIN_PAYMENT_RECEIPT`.

## 2. Simplified Payment Receipt Creation Screen
- **Removed Top Document-Type Switcher:** Removed `btn_pos_doc_type_toggle` from `activity_create_sales_invoice.xml` and `CreateSalesInvoiceActivity.java`. The screen is dedicated to Payment Receipt creation (`DOC_TYPE_PAYMENT_RECEIPT`), while Bon de Livraison remains independent.
- **Removed Bottom Invoice-Linking Control:** Removed `btn_pos_link_tax_invoice` and `showUnpaidTaxInvoicePicker()` from `activity_create_sales_invoice.xml` and `CreateSalesInvoiceActivity.java`. Historical `linked_tax_invoice_id` records in SQLite remain preserved and readable.

## 3. Prominent Payment Status Controls
- Created `PaymentStatusUiHelper.java` for high-contrast, Light/Dark-mode-aware segmented status buttons (`Paid`, `Partially Paid`, `Unpaid`) with semantic colors and icons (`ic_check_circle`, `ic_payments`, `ic_warning`).
- Applied across both `activity_create_sales_invoice.xml` and `view_tax_invoice_form.xml`.

## 4. Verification & Limitations
- Verified `:app:assembleDebug` and `CustomerPaymentStatusTest` (5 unit tests passing).
- Device screen locked during final screenshot capture after v19 install; layout hierarchy and earlier Dark Mode Payment Receipt UI (`steps/6799/media_0.png`) were inspected on `R92WC0ZV05Z`.
