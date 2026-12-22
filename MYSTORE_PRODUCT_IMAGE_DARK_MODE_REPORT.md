# MyStore — Adaptive Product Image Surfaces (Light & Dark Mode)

## 1. Root Cause of White Image Backgrounds
1. **Product Grid (`item_product_grid.xml`):** `fl_image_container` hardcoded `android:background="#FFFFFF"`.
2. **Product List, Product Details & Shared Image Containers (`bg_product_image_container.xml`):** Used `@color/product_img_bg`, which was set to `#FFFFFF` in both `values/colors.xml` and `values-night/colors.xml`.
3. **Favorite Button Overlay (`bg_showcase_fav_circle.xml`):** Hardcoded `#F2FFFFFF` and `?attr/themePrimaryLight`.
4. **Embedded Image Backgrounds:** Some product photos (e.g., UI screenshots or white-background packaging photos) have opaque white pixels inside the image file itself. Rather than running destructive automatic segmentation that could erase white product details (such as white clothing or packaging), original images are preserved intact using `centerInside` / `fitCenter`, while the surrounding container uses a comfortable dark-neutral surface.

## 2. Chosen Adaptive Image Surface Colors (`?attr/themeImageSurface`)

| Theme Preset | Light Mode (`values/themes.xml`) | Dark Mode (`values-night/themes.xml`) |
|---|---|---|
| **Ocean Blue** | `#F4F7FC` | `#26303D` (muted cool slate) |
| **Emerald Green** | `#F3F8F6` | `#23302D` (muted sage charcoal) |
| **Royal Violet** | `#F6F4FC` | `#2A2838` (muted slate-plum) |
| **Teal** | `#F3F8F8` | `#223032` (muted slate-teal) |
| **Terracotta** | `#FAF6F3` | `#302925` (muted warm charcoal) |
| **Ruby** | `#FAF4F6` | `#30262B` (muted warm-rose charcoal) |
| **Slate** | `#F4F6F9` | `#272F3A` (muted cool slate) |
| **Monochrome** | `#F5F5F6` | `#282B30` (neutral dark gray) |

- Fallback `@color/product_img_bg`: `#F5F7FA` (Light) / `#26303D` (Dark).
- Distinct from `@color/surface` (`#FFFFFF` Light / `#1B1E23` Dark) so the image container remains clearly framed without harsh pure-white glare in Dark Mode.

## 3. On-Device Visual Verification (`R92WC0ZV05Z`)
- **Product List (Dark Mode):** `visual_qa/before/dark_products_list.png` -> `visual_qa/after/dark_products_list.png`
- **Product Grid (Dark Mode):** `visual_qa/after/dark_products_grid.png`
- **Product Details (Dark Mode):** `visual_qa/before/phone_product_details.png` -> `visual_qa/after/dark_product_details.png`
- Verified across colorful packaging (`Product 1`), dark metallic photos (`براد`), white apparel, and UI screenshot thumbnails without cropping or loss of detail.
