# MyStore — Product Price Validation Fix Report

## 1. Existing Price & Multi-Supplier Architecture
- Products store their base `purchase_price` and `selling_price` in the `products` table via `Product` (`AddProductActivity.java`).
- Multiple suppliers are linked via `product_suppliers` (`SupplierPurchaseDao.linkProductSupplier`), and individual stock purchase batches keep their own historical `unit_cost` in `supplier_purchases` (`recordStockPurchase`).
- When adding or editing a product in `AddProductActivity`, the applicable purchase cost for the product form is the product's `etPurchasePrice` (`0.00` if omitted), while existing supplier links and historical batch costs remain untouched.

## 2. Validation Implementation (`AddProductActivity.java`)
- Added `parseDecimalStrict(String)` using `java.math.BigDecimal` (normalizing `,` to `.` and rejecting invalid/non-numeric input) to prevent floating-point comparison inaccuracies.
- **Submission Validation (`handleSaveProduct`)**:
  - Rejects negative or invalid `purchasePrice` and non-positive or invalid `sellingPrice`.
  - When `sellingDec.compareTo(purchaseDec) < 0` (with empty purchase price treated as `0`), sets `tilSellingPrice.setError(getString(R.string.error_selling_below_purchase))`, sets `isValid = false`, scrolls to `tilSellingPrice`, and aborts before any database insert or update.
  - Allows `sellingPrice == purchasePrice` and `sellingPrice > purchasePrice`.
- **Live Feedback (`updateLiveProfitBadge`)**:
  - Displays the same validation error immediately as either `etPurchasePrice` or `etSellingPrice` is edited, and clears it as soon as the prices become valid.
- **Preservation**:
  - Never auto-adjusts prices and never modifies `associatedSuppliers` or historical `supplier_purchases` batches.

## 3. Localization Coverage
Added `error_selling_below_purchase` to all three locales:
- `app/src/main/res/values/strings.xml`: `"Selling price cannot be lower than purchase price."`
- `app/src/main/res/values-fr/strings.xml`: `"Le prix de vente ne peut pas être inférieur au prix d'achat."`
- `app/src/main/res/values-ar/strings.xml`: `"ثمن البيع لا يمكن أن يكون أقل من ثمن الشراء."`
