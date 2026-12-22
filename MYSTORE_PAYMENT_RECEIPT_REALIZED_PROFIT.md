# MyStore – Payment Receipt Realized Profit

## Implementation
- Created [ReceiptProfitCalculator.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/utils/ReceiptProfitCalculator.java) (`BigDecimal`, `RoundingMode.HALF_UP` scale 2) computing `Realized Profit = Sales Amount - Purchase Cost`.
- Added `getBatchAllocationsForInvoice(long invoiceId)` to [SalesInvoiceDao.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/database/SalesInvoiceDao.java) querying `TABLE_STOCK_SALE_ALLOCATIONS` (`qty_allocated - qty_returned` and `unit_cost_snapshot`), with fallback to `SalesInvoiceItem.unitCostSnapshot` for unallocated/historical items.
- Added the compact internal `card_receipt_profit` card to [activity_sales_invoice_details.xml](file:///C:/Users/safiy/Client/app/src/main/res/layout/activity_sales_invoice_details.xml) and bound it in [SalesInvoiceDetailsActivity.java](file:///C:/Users/safiy/Client/app/src/main/java/com/client/mystore/SalesInvoiceDetailsActivity.java).
- Added AR (`الأرباح المحققة`), FR (`Bénéfice réalisé`), and EN (`Realized Profit`) strings in `strings.xml`.
- Kept `InvoicePdfGenerator` completely separate so purchase costs and profit are never exposed in customer PDFs, PNGs, or printed receipts.
