# MyStore Complete Screen & Component Inventory

**Device:** `R92WC0ZV05Z` (`SM_A055F`)  
**Total Themes (8):** Ocean Blue (`ocean_blue`), Emerald Green (`emerald_green`), Royal Violet (`royal_violet`), Teal (`teal`), Terracotta (`terracotta`), Ruby (`ruby`), Slate (`slate`), Monochrome (`monochrome`)  
**Appearance Modes (3):** Light Mode (`MODE_NIGHT_NO`), Dark Mode (`MODE_NIGHT_YES`), System Default (`MODE_NIGHT_FOLLOW_SYSTEM`)

---

## A. Main Application Shell & Navigation
| Screen / Component | Class / Layout | Navigation Path | Status |
|---|---|---|---|
| Auth Gate | `AuthGateActivity` | App Launcher (`MAIN`) | Active |
| Password Lock | `PasswordActivity` | `AuthGateActivity` (when lock enabled) | Accessible |
| Mandatory Update | `MandatoryUpdateActivity` | `AuthGateActivity` (update check) | Conditional |
| Main Shell | `MainActivity` | `AuthGateActivity` -> `MainActivity` | Active |
| Navigation Drawer | `layout_drawer_content.xml` + `nav_header_main.xml` | Top-start menu button (`btn_menu`) | Active |
| Bottom Navigation | `bottom_nav_menu.xml` (`MainActivity`) | Persistent bottom floating pill bar | Active |
| Home Dashboard | `DashboardFragment` | Bottom Nav -> `Accueil` / Drawer -> `Accueil` | Active |
| Notifications Sheet | `NotificationsBottomSheet` | Header bell icon (`fl_notification_bell`) | Active |
| Chart Settings Sheet | `ChartSettingsBottomSheet` | Dashboard chart settings button | Active |
| Store Profile | `StoreProfileActivity` | Drawer header edit pencil icon (`btn_edit_store_profile`) | Active |
| Settings (Theme/Lang/Appearance) | `SettingsActivity` | Drawer -> `Paramètres` | Active |

## B. Products
| Screen / Component | Class / Layout | Navigation Path | Status |
|---|---|---|---|
| Product List (Grid & List) | `ProductsFragment` | Bottom Nav -> `Produits` / Drawer -> `Produits` | Active |
| Product Details | `ProductDetailsActivity` | Tap any product card | Active |
| Add Product | `AddProductActivity` | Products FAB (`+`) | Active |
| Edit Product | `AddProductActivity` (edit mode) | Product Details -> `Modifier` / Card 3-dot -> `Modifier` | Active |
| Product Filters Sheet | `ProductsFilterBottomSheet` | Products -> `Filtrer` | Active |
| Product View Mode Sheet | `ProductsViewModeBottomSheet` | Products -> `Affichage` | Active |
| Categories Manager | `CategoriesActivity` | Drawer -> `Gérer les catégories` / Header `+` | Active |
| Barcode Scanner | `BarcodeScannerActivity` | Header scan icon / Add Product scan icon | Active |
| Image Viewer | `ImageViewerActivity` | Product Details -> Tap product image | Active |
| Background Removal | `BackgroundRemovalActivity` | Add/Edit Product -> Image background tool | Active |

## C. Customers & Credits
| Screen / Component | Class / Layout | Navigation Path | Status |
|---|---|---|---|
| Customers & Credits List | `CreditsFragment` | Drawer -> `Clients et Crédits` | Active |
| Add / Edit Credit / Customer | `AddCreditActivity` | Credits FAB (`+`) / Tap customer item | Active |
| Tax Customer Picker | `TaxCustomerPickerBottomSheet` | Create Tax Invoice -> Select customer | Active |

## D. Suppliers & Stock Purchases
| Screen / Component | Class / Layout | Navigation Path | Status |
|---|---|---|---|
| Suppliers List | `SuppliersFragment` | Bottom Nav -> `Fournisseurs` / Drawer -> `Fournisseurs` | Active |
| Supplier Details | `SupplierDetailsActivity` | Tap any supplier card | Active |
| Add / Edit Supplier | `AddSupplierActivity` | Suppliers FAB (`+`) / Supplier Card -> `Modifier` | Active |
| Record Supplier Payment | `RecordSupplierPaymentActivity` | Supplier Details -> `Enregistrer un paiement` | Active |
| Add Stock Purchase | `AddStockPurchaseActivity` | Supplier Details -> `Ajouter du stock` | Active |
| Supplier Picker Sheet | `SupplierPickerBottomSheet` | Add/Edit Product -> Select supplier | Active |

## E. Documents (Bon de commande, Factures, Reçus)
| Screen / Component | Class / Layout | Navigation Path | Status |
|---|---|---|---|
| Documents Hub | `DocumentsHubFragment` | Bottom Nav -> `Bon / Facture` | Active |
| Bon de commande List | `SalesInvoicesFragment` | Documents Hub -> Tab `Bon de commande` | Active |
| Create / Edit Bon de commande | `CreateSalesInvoiceActivity` | Bon de commande FAB (`+`) / Card 3-dot -> `Modifier` | Active |
| Bon de commande Details | `SalesInvoiceDetailsActivity` | Bon card -> `Voir` | Active |
| Factures (Tax Invoices) List | `TaxInvoicesFragment` | Documents Hub -> Tab `Factures` | Active |
| Factures Standalone List | `TaxInvoicesActivity` | Drawer -> `Factures` | Active |
| Create / Edit Facture | `CreateTaxInvoiceActivity` | Factures FAB (`+`) / Card 3-dot -> `Modifier` | Active |
| Facture Details | `TaxInvoiceDetailsActivity` | Facture card -> `Voir` | Active |
| Invoice Preview / Full Preview | `InvoicePreviewActivity`, `InvoiceFullPreviewActivity` | Facture / Bon -> `Aperçu` / `PDF` | Active |
| Invoice Design Editor | `InvoiceDesignEditorActivity` | Facture Preview -> `تخصيص التصميم` | Active |
| Invoice Designer / Templates | `InvoiceDesignerActivity`, `SavedTemplatesActivity`, `InvoiceTemplateSelectionActivity` | Drawer -> `Modèles de factures` | Active |
| Invoice Settings | `InvoiceSettingsActivity` | Invoice workflow settings | Active |
| Document Filters & Sort | `SalesInvoicesFilterBottomSheet`, `SalesInvoicesSortBottomSheet` | Documents Hub -> `Filtres` / `Tri` | Active |
| Paper & Layout Sheets | `PaperConfigBottomSheet`, `TaxInvoiceLayoutBottomSheet` | Invoice Preview / Editor | Active |
| Purchase Receipts List | `PurchaseReceiptsFragment` | Drawer -> `Reçus d’achat` | Active |
| Add / View Purchase Receipt | `AddInvoiceActivity`, `InvoiceViewerActivity` | Purchase Receipts FAB (`+`) / Tap receipt | Active |

## F. Backup & Editor Overlays
| Screen / Component | Class / Layout | Navigation Path | Status |
|---|---|---|---|
| Backup Dashboard | `BackupActivity` | Drawer -> `Sauvegarde` | Active |
| Backup History & Trash | `BackupHistoryActivity` | Backup -> `Historique et corbeille` | Active |
| Restore Backups Sheet | `RestoreBackupsBottomSheet` | Backup -> `Restaurer` | Active |
| Editor Bottom Sheets & Dialogs | `EditorColorPickerDialog`, `EditorElementPropertiesSheet`, `EditorTextPropertiesSheet`, `EditorShapePropertiesSheet`, `EditorImagePropertiesSheet`, `EditorTablePropertiesSheet`, `EditorLayersBottomSheet`, `EditorTemplatesBottomSheet`, `EditorDynamicFieldPickerSheet`, `EditorTextEditDialog` | Invoice Design Editor | Active |
