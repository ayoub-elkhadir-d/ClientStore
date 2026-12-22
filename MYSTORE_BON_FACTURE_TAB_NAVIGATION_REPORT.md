# MyStore – Bon / Facture Top Tabs Redesign (Preserved Shared Header & Search)

## 1. Overview
Implemented the prominent segmented two-tab navigation bar (**Bon de commande** / **Factures**) in the Bon / Facture content area while strictly preserving `MainActivity`'s shared blue gradient header, wave boundary, and integrated search bar.

## 2. Preserved Shared Header & Search Bar
- **`app/src/main/res/layout/activity_main.xml`:** Completely untouched. The shared header (logo, title, notifications, menu, `WavyHeaderBackgroundView`, and `fl_header_search`) remains identical across all screens.
- **`app/src/main/java/com/client/mystore/MainActivity.java`:**
  - `switchSectionInternal` keeps `showSearch = true` for `R.id.nav_sales` and `R.id.nav_factures` with dynamic hint (`R.string.sales_search_hint` vs `R.string.factures_search_hint`).
  - `onDocumentsHubTabChanged(int)` updates `tvHeaderTitle`, `etSearch` hint, `fabAddProduct`, and drawer/bottom-nav selection when switching tabs.
  - `showDocumentSelectorPopup` and `popup_document_selector.xml` remain completely removed; tapping Bon / Facture in the bottom navigation opens `DocumentsHubFragment` directly.

## 3. Content Area Below the Header Wave
- **`app/src/main/res/layout/fragment_documents_hub.xml`:**
  - Contains ONLY the prominent segmented two-tab bar (`layout_documents_tab_bar`: `tab_bon_commande` and `tab_factures`) directly below the header wave, followed by `documents_tab_container` (which hosts `SalesInvoicesFragment` or `TaxInvoicesFragment` with its filter/sorting controls and date-grouped list).
  - No duplicate search field exists in the content area.
- **`app/src/main/java/com/client/mystore/fragments/DocumentsHubFragment.java`:**
  - Manages `SalesInvoicesFragment` (`TAB_BON_COMMANDE`) and `TaxInvoicesFragment` (`TAB_FACTURES`) independently via `getChildFragmentManager()`.
  - Forwards `onSearchQueryChanged(String)` from `MainActivity`'s shared header search bar to the active child fragment, and re-applies the active search query when switching tabs.
  - Delegates `onFabClicked()` directly to the active child fragment's creation workflow (`CreateSalesInvoiceActivity` or `CreateTaxInvoiceActivity`).

## 4. Static Verification Checklist
1. Shared header and wave boundary are unchanged.
2. Search bar remains inside the shared header (`fl_header_search`), with no duplicate search bar in `fragment_documents_hub.xml`.
3. Exactly two prominent segmented tabs (`Bon de commande`, `Factures`) appear immediately below the header wave.
4. Old bottom-navigation floating mini-menu is completely removed; bottom navigation opens Bon / Facture directly.
5. Filter and sorting controls appear below the tabs inside each independent child fragment.
6. `Factures` shows only `TaxInvoicesFragment`; `Bon de commande` shows only `SalesInvoicesFragment`.
7. FAB opens the active tab's creation workflow directly.
8. Arabic RTL and French LTR are supported.
9. Verified compilation and unit tests with `:app:assembleDebug :app:testDebugUnitTest --rerun-tasks`. No emulator, app installation, or Run/Debug was executed.
