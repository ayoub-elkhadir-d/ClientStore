# MyStore — Semantic Statistics Card Color System

## 1. Semantic Card Drawables
- `bg_kpi_blue.xml`: Semantic Info / Revenue / Sales (`#3B82F6` -> `#2563EB` -> `#1D4ED8`)
- `bg_kpi_teal.xml`: Semantic Success / Profit / Collected / Suppliers (`#10B981` -> `#059669` -> `#047857`)
- `bg_kpi_amber.xml`: Semantic Warning / Remaining / Low Stock / With Balance (`#FBBF24` -> `#F59E0B` -> `#EA580C`)
- `bg_kpi_violet.xml`: Semantic Count / Products / Invoices Count (`#8B5CF6` -> `#7C3AED` -> `#6D28D9`)
- `bg_kpi_rose.xml`: Semantic Danger / Outstanding Debt (`#F43F5E` -> `#E11D48` -> `#BE123C`)
- `bg_kpi_navy.xml`: Semantic Neutral Slate (`#334155` -> `#1E293B` -> `#0F172A`)

## 2. Screen Coverage
- **Home Dashboard (`fragment_dashboard.xml`)**:
  - Total Sales: `bg_kpi_blue`
  - Net Profit: `bg_kpi_teal`
  - Total Products: `bg_kpi_violet`
  - Low Stock / Alerts: `bg_kpi_amber`
- **Bon de commande / Invoices (`fragment_sales_invoices.xml`)**:
  - Total Amount: `bg_kpi_blue`
  - Collected: `bg_kpi_teal`
  - Invoice Count: `bg_kpi_violet`
  - Remaining Due: `bg_kpi_amber`
- **Suppliers (`fragment_suppliers.xml`)**:
  - Total Suppliers: `bg_kpi_teal`
  - Suppliers With Balance: `bg_kpi_amber`
  - Total Payable Balance: `bg_kpi_rose`
- **Supplier Details (`activity_supplier_details.xml`)**:
  - Total Goods (`bg_kpi_blue`), Total Paid (`bg_kpi_teal`), Remaining Balance (`bg_kpi_amber`), Linked Products (`bg_kpi_navy`).
