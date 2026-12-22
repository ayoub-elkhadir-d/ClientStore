# MyStore – Floating Segmented Tabs Redesign Report

## 1. Overview
Redesigned the top document navigation tabs on the Bon / Facture screen (`DocumentsHubFragment`) into a modern, floating pill-shaped segmented navigation component while preserving `MainActivity`'s shared blue gradient header, wave boundary, integrated search bar, and bottom navigation.

## 2. Modified & Updated Files
- **`app/src/main/res/drawable/bg_segmented_tabs_container.xml`**
  - Fully rounded pill outer container (`28dp` corner radius), `#FFFFFF` background, delicate `0.8dp` `#DBEAFE` stroke.
- **`app/src/main/res/drawable/bg_segmented_tab_active.xml`**
  - Royal-blue gradient pill (`#2563EB` → `#1D4ED8`) with `24dp` corner radius.
- **`app/src/main/res/drawable/bg_segmented_tab_inactive.xml`**
  - Transparent pill (`@android:color/transparent`, `24dp` corner radius) so the floating white container shows through cleanly.
- **`app/src/main/res/layout/fragment_documents_hub.xml`**
  - Floating segmented tab bar (`layout_documents_tab_bar`) with `4dp` elevation, `16dp` horizontal margin, `10dp` top margin directly below the header wave, and two equal-width segments (`tab_bon_commande` with `ic_receipt`, `tab_factures` with `ic_doc_tax_percent`).
  - Both labels use `12.5sp` bold, `maxLines="1"`, `ellipsize="end"`, supporting Arabic RTL and French LTR on narrow screens.
- **`app/src/main/java/com/client/mystore/fragments/DocumentsHubFragment.java`**
  - Applies `#FFFFFF` icon/label on the active royal-blue pill and `#2563EB` icon + `#1E3A8A` dark-blue label on the inactive segment with a subtle alpha transition.
  - Preserves independent `SalesInvoicesFragment` and `TaxInvoicesFragment` child fragments, shared-header search forwarding, and direct FAB creation workflow.

## 3. Static Verification Checklist
1. Floating pill-shaped segmented container (`28dp` radius, `4dp` elevation) replaces rectangular tab styling.
2. Both tabs (`Bon de commande`, `Factures`) have equal width (`layout_weight="1"`).
3. Active royal-blue pill vs. transparent inactive segment with blue icon and dark-blue text are clearly distinguishable.
4. Shared header, wave boundary, and search bar inside `MainActivity` remain completely untouched.
5. Filters and sorting remain below the tabs inside each independent child fragment.
6. Old bottom-navigation popup (`showDocumentSelectorPopup`) remains removed.
7. Verified compilation and unit tests with `:app:assembleDebug :app:testDebugUnitTest --rerun-tasks`. No emulator, app installation, or Run/Debug was executed.
