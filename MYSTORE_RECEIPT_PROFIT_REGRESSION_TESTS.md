# MyStore – Receipt Profit Regression Tests

## Automated Unit Tests
Executed `:app:testDebugUnitTest --tests com.client.mystore.utils.ReceiptProfitCalculatorTest --tests com.client.mystore.utils.TaxInvoiceCalculatorTest`: **8 passed, 0 skipped, 0 failed**.

Covered scenarios in [ReceiptProfitCalculatorTest.java](file:///C:/Users/safiy/Client/app/src/test/java/com/client/mystore/utils/ReceiptProfitCalculatorTest.java):
1. Sale 500.00 DH, cost 350.00 DH -> profit 150.00 DH.
2. Sale 500.00 DH, cost 400.00 DH -> profit 100.00 DH.
3. Multi-product, multi-supplier, multi-batch FIFO allocations (`2 @ 60 + 2 @ 75 + 2 @ 50 = 370`, net sales `470 -> profit 100.00 DH`).
4. Partial payment (`total 500`, `paid 200`, `remaining 300`) -> computes sale profit `150.00 DH` with `isPartialOrUnpaidSale = true`, never using collected cash as profit.
5. Standalone receipt without items (`totalNet = 0`, `amountPaid = 250`) -> `available = false` (`Profit not available`).

## On-Device Verification (`R92WC0ZV05Z`)
- Verified `INV-0019` (`38_receipt_details_realized_profit.png`): Sales `150.00 د.م`, Purchase Cost `3,000.00 د.م`, Realized Profit `-2,850.00 د.م` with partial-payment note, while printed/PDF receipt remains internal-data-free.
