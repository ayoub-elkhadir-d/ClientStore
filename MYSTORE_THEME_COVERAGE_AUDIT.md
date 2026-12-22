# MyStore — Theme Coverage Audit

## 1. Reusable Styles, Selectors & Drawables Updated (`?attr/theme*`)
- **Styles & Color Selectors**: `res/values/styles_stitch.xml`, `res/values/themes.xml`, `res/values-night/themes.xml`, `res/color/selector_bottom_nav.xml`, `res/color/selector_input_stroke.xml`.
- **Headers & Waves**: `bg_header_rounded_bottom.xml`, `bg_header_waves.xml`, `bg_header_gradient_flat.xml`, `WavyHeaderBackgroundView.java`.
- **Buttons, Tabs, KPIs & Inputs**: `bg_btn_gradient_blue.xml`, `bg_kpi_blue.xml`, `bg_kpi_navy.xml`, `bg_segmented_tab_active.xml`, `bg_segmented_tabs_container.xml`, `bg_drawer_item_active.xml`, `bg_input_box.xml`, `bg_select_box.xml`, `ic_select_chevron.xml`.
- **Cards, Pills & Illustrations**: `bg_showcase_fav_circle.xml`, `bg_showcase_best_seller.xml`, `bg_status_pill_primary.xml`, `bg_doc_blue_pill_solid.xml`, `bg_doc_blue_pill_soft.xml`, `bg_doc_blue_pill_outline.xml`, `bg_facture_ribbon.xml`, `bg_facture_ribbon_notched.xml`, `ic_empty_bon_illustration.xml`, `ic_empty_products_illustration.xml`, `ic_empty_invoices_illustration.xml`, `ic_empty_suppliers_illustration.xml`.

## 2. Custom Views, Activities, Fragments & Adapters Updated (`ThemeManager`)
- **Custom Views**: `WavyHeaderBackgroundView.java`, `SerratedDocumentCardView.java`, `ShowcaseInfoWaveView.java`, `SalesProfitSplineChartView.java`, `InvoiceEditorCanvasView.java`.
- **Activities & Fragments**: `BaseActivity.java`, `MainActivity.java`, `SettingsActivity.java`, `ProductDetailsActivity.java`, `CreateTaxInvoiceActivity.java`, `InvoiceTemplateSelectionActivity.java`, `ProductsFragment.java`, `DocumentsHubFragment.java`, `DashboardFragment.java`.
- **Adapters & Helpers**: `ThemeAdapter.java`, `HeaderQuickChipAdapter.java`, `ProductAdapter.java`, `SalesInvoiceAdapter.java`, `TaxInvoiceAdapter.java`, `SupplierPurchaseAdapter.java`, `SupplierTransactionAdapter.java`, `CustomSelectDecorator.java`, `CustomSelectPopup.java`, `FormInputDecorator.java`, `ProductsViewModeBottomSheet.java`.
- **Layouts**: `activity_settings.xml`, `item_theme_card.xml`, `fragment_documents_hub.xml`, `activity_supplier_details.xml`, `activity_create_tax_invoice.xml`, `activity_backup.xml`.

## 3. Intentionally Retained Colors
- **Semantic Status Colors**: Red (`danger` / `stitch_error`), Green (`accent_green` / `stitch_secondary`), and Amber (`accent_orange` / `stitch_amber`) for success, warnings, and errors.
- **Product Color Lookup (`ProductDetailsActivity.COLOR_MAP`)**: `"أزرق"` / `"blue"` maps to `#2563EB` because it represents the physical color of a product.
- **User-Defined Invoice Templates & Color Picker (`EditorColorPickerDialog`, `FactureDefaultTemplateFactory`, `InvoicePdfGenerator`, `TaxInvoiceDocumentGenerator`)**: User-customized template colors and printable document presets are preserved so historical/custom invoice designs are not altered unexpectedly.
