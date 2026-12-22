# MyStore Promotional Poster Content Options (Phase 4)

## Data Integrity & Non-Fabrication Rules
- All configuration is stored in transient `PosterConfig` state; `DatabaseHelper` product records are **never** mutated.
- **Product Attributes**: `description`, `categoryName`, `color`, `size`, and `brand` checkboxes are only rendered when the corresponding field on `Product` is non-empty.
- **Pricing & Discounts**: `PosterLayoutEngine.computeDiscountPercent(sellingPrice, previousPrice)` returns `0.0` unless `sellingPrice > 0` and `previousPrice > sellingPrice`, preventing fabricated discounts.
- **Promotional & Service Claims**: Opt-in only (`false` by default):
  - Promo: Special Offer, Limited Time, Best Seller, New Arrival, Free Gift, Limited Stock.
  - Service: Free Delivery, Fast Delivery, Easy Returns, Warranty, Cash on Delivery, WhatsApp Order.
- **Store Profile**: Pre-populated from `StoreProfileManager.getInstance(context)` (`getStoreName()`, `getPhone()`, `getAddress()`), with independent visibility toggles.
