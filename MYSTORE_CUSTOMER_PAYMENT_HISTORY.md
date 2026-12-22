# MyStore – Customer Payment History

## 1. Database & Summary Architecture
- `DatabaseHelper.java` (v18/v19) adds `customer_payments` (`customer_id`, `tax_invoice_id`, `sales_invoice_id`, `receipt_number`, `amount`, `payment_method`, `payment_date`, `notes`, `idempotency_key` UNIQUE) and `customer_id` / `linked_tax_invoice_id` / `remaining_amount` on `sales_invoices`.
- `TaxInvoiceDao.getCustomerFinancialSummary(long customerId)` aggregates:
  - Total Invoiced, Total Paid (without double-counting), Outstanding Balance, Invoice Count, Tax Invoices, Sales Receipts, and Payment rows.
- `CustomerDetailsActivity.java` (`activity_customer_details.xml`) displays the financial summary KPIs and opens associated `TaxInvoiceDetailsActivity` or `SalesInvoiceDetailsActivity` on click.
- Accessible from `TaxCustomerPickerBottomSheet` (History icon) and `MoreHubFragment` -> **Customers** (`hub_row_customers`).
