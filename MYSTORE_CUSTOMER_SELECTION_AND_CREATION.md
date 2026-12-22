# MyStore – Customer Selection and Creation

## 1. Tax Invoice Customer Selection & Creation
- `view_tax_invoice_form.xml` & `CreateTaxInvoiceActivity.java` provide **Select Customer** (`TaxCustomerPickerBottomSheet`) and **New Customer** (`CreateCustomerBottomSheet`), plus a compact Selected Customer summary card (`card_tax_selected_customer`) with **Change** and **Remove** actions.
- `TaxCustomerPickerBottomSheet.java` searches by name, phone, ICE, code, and address within the active domain, and links to `CustomerDetailsActivity`.

## 2. Duplicate Prevention & Automatic Registration
- `TaxInvoiceDao.findExistingCustomer(...)` matches normalized phone, ICE, IF, or email within the same `customer_domain` (never by name alone).
- `SalesInvoiceDao.createSalesInvoice(...)` automatically registers or reuses a `DOMAIN_PAYMENT_RECEIPT` customer inside the same SQLite transaction when a non-walk-in customer is entered, preventing orphan customer rows on rollback.
- Historical invoices preserve inline customer snapshots (`customer_name`, `customer_phone`, `customer_ice`, `customer_address`, `customer_email`).
