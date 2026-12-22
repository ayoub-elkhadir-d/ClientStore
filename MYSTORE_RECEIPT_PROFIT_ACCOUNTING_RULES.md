# MyStore – Receipt Profit Accounting Rules

1. **Formula:** `Realized Profit = Actual Net Sales Amount (invoice.getTotalNet(), post-discount) - Total Purchase Cost (COGS)`.
2. **Batch COGS Priority:**
   - First, sum `netAllocatedQty * batchUnitCost` from `stock_sale_allocations` (`source_type = SALES_INVOICE`, `sales_invoice_id = invoice.id`, `netAllocatedQty = max(0, qty_allocated - qty_returned)`).
   - For any remaining unallocated quantity on a line item (e.g., pre-batch historical sales or non-batched stock), use `item.getUnitCostSnapshot()`.
3. **Partial Payments & Double-Counting Prevention:**
   - Profit is derived strictly from the underlying sale (`totalNet` and its COGS), never from cash collected (`amountPaid`).
   - Partial/unpaid receipts display the explanatory note (`receipt_profit_partial_note`) so total sale profit is not mistaken for recurring profit on each partial payment.
4. **Standalone Receipts:** Receipts with no line items (`items.isEmpty()` or `totalNet <= 0.001`) return `available = false` and display `Profit not available` (`الربح غير متاح`) without treating cash received as profit.
5. **Internal Privacy:** Profit and purchase cost are displayed only inside `SalesInvoiceDetailsActivity` and never rendered in `InvoicePdfGenerator`.
