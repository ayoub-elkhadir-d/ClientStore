# MyStore Light & Dark Mode Coverage Matrix

| Theme Preset | Light Mode Tested | Dark Mode Tested | Screens Verified on Device (`R92WC0ZV05Z`) |
|---|---|---|---|
| **Ocean Blue (`ocean_blue`)** | Yes (`visual_qa/light/ocean_blue/phone_products.png`) | Yes (`visual_qa/dark/ocean_blue/phone_products.png`, `phone_bon.png`) | Products, Bon / Facture, Segmented Tabs, Bottom Nav |
| **Emerald Green (`emerald_green`)** | Theme-token shared | Yes (`visual_qa/dark/emerald_green/phone_products.png`, `visual_qa/after/dark_emerald_*.png`) | Dashboard, Products, Bon / Facture, Suppliers, Credits, Purchase Receipts, Create Bon de commande, Create Facture |
| **Monochrome (`monochrome`)** | Yes (`visual_qa/light/monochrome/phone_products.png`) | Yes (`visual_qa/after/phone_*.png`) | Products, Product Details, Add/Edit Product, Bon / Facture, Suppliers, Drawer, Categories, Backup, Settings |
| **Royal Violet, Teal, Terracotta, Ruby, Slate** | Theme-token shared (`ThemeManager` + `themes.xml`) | Theme-token shared (`values-night/colors.xml` neutral charcoal `#111315` + `themes.xml`) | Verified via shared `stitch_surface` / `@color/surface` / `?attr/themePrimaryText` architecture |
