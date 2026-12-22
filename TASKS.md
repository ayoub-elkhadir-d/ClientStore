سن## **Prompt 1 – تحليل المشروع وتجهيز البنية**

ابدأ بهذا البرومبت فقط. لا تطلب منه بناء الواجهة أو تنزيل الخلفيات بعد. الهدف معرفة كيف يندمج النظام مع التطبيق دون تخريب الأجزاء الحالية.

# MyStore – Promotional Poster System: Phase 1 – Project Audit and Architecture Planning

You are working on the existing MyStore Android application.

We want to introduce a complete Promotional Product Poster Creation System.

The feature will allow the store owner to create attractive product advertisements as images and share them through WhatsApp.

This is Phase 1 ONLY.

Do not implement the complete feature yet. First inspect the existing project and prepare a detailed implementation architecture for the following phases.

## 1. Existing Project Constraints

- Android native application.
- Java only.
- XML layouts.
- SQLite database.
- No Kotlin.
- No Jetpack Compose.
- No Firebase.
- Preserve existing application architecture.
- Reuse existing product models, image storage, product details, theme system, and localization.
- Do not redesign unrelated screens.

## 2. Inspect Product Architecture

Identify:

- Product model and database schema.
- Product image storage and image-loading mechanism.
- Product Details screen.
- Products RecyclerView and adapter.
- Long-press selection mode.
- Contextual selection toolbar.
- Existing product actions and menus.
- Product price and purchase-price fields.
- Product category and description.
- Product stock information.
- Existing image picker implementation.
- Existing file storage and export mechanisms.

Determine the safest integration points for the new promotional poster feature.

## 3. Required Entry Points

The feature must be accessible through two locations:

### A. Product Details

Add a future action:

"Create Promotional Poster"

Arabic: إنشاء ملصق ترويجي

French: Créer une affiche promotionnelle

### B. Product Long-Press Selection

When the user long-presses a product and the contextual action toolbar appears, add:

"Create Promotional Poster"

Only create a poster for one selected product.

If multiple products are selected, either disable the action with a clear explanation or require the user to select exactly one product.

Do not accidentally generate a poster containing multiple products.

## 4. Plan the Complete Architecture

Design the future architecture around these modules:

1. Promotional Poster Entry Controller.
2. Poster Creation Wizard.
3. Product Image Selection.
4. Background Removal Service.
5. Background Library Manager.
6. Poster Template Library.
7. Poster Layout Engine.
8. Poster Editor.
9. Poster Preview.
10. Image Export Service.
11. WhatsApp Sharing Integration.

Use clear Java class responsibilities.

Avoid one large Activity containing all poster functionality.

Reuse existing application components whenever possible.

## 5. Background Removal Investigation

Investigate suitable background-removal technologies compatible with the existing Java Android application.

Evaluate:

- On-device processing.
- Offline availability.
- Processing speed.
- Output quality.
- Transparent PNG output.
- Memory consumption.
- Supported Android versions.
- Commercial usage and licensing.
- Model download size.
- Dependency compatibility.

Do not select a Flutter-only library or Kotlin-only implementation.

Prefer an on-device Java-compatible solution if it meets quality and performance requirements.

If a reliable on-device solution is unavailable, propose an optional cloud provider behind a replaceable Java interface.

Do not upload customer or product images without the user's explicit consent.

Never hardcode API keys.

## 6. Background Asset Strategy

Plan a background library containing at least 100 professionally selected backgrounds.

Organize them into categories such as:

- Minimal.
- Luxury.
- Technology.
- Fashion.
- Beauty.
- Food.
- Electronics.
- Home and Furniture.
- Natural.
- Colorful.
- Seasonal.
- Special Offers.
- Neutral Studio.

Plan how assets will be:

- Downloaded.
- License-checked.
- Categorized.
- Previewed.
- Cached.
- Stored locally.
- Updated.
- Deleted safely.

Do not scrape arbitrary websites or assume every image is free for commercial use.

Preserve source URL, author/source attribution where required, license information, and asset ID.

Prefer official APIs or explicitly licensed downloadable assets.

## 7. Poster Layout Architecture

The system must support:

- Portrait social-media poster.
- Square poster.
- Landscape poster.
- WhatsApp-friendly image output.
- High-resolution image export.

The layout engine must prevent overlapping elements.

It must calculate element positions dynamically based on:

- Product image dimensions.
- Product name length.
- Description length.
- Price formatting.
- Number of selected features.
- Selected background.
- Poster aspect ratio.

Do not hardcode a single fixed layout for all products.

## 8. Theme and Localization

The poster creator interface must support:

- Arabic RTL.
- French LTR.
- English LTR.
- All application themes.
- Light Mode.
- Dark Mode.

The generated poster itself should use its selected design style rather than blindly inheriting the application's dark screen background.

## 9. Deliverable

Create:

`MYSTORE_PROMOTIONAL_POSTER_ARCHITECTURE.md`

Include:

- Existing components inspected.
- Integration points.
- Proposed Java classes.
- Database/storage requirements.
- Background removal recommendation.
- Background library strategy.
- Licensing strategy.
- Performance considerations.
- Risks and dependencies.
- Implementation order for Phases 2–7.

Do not implement the feature in this phase.

Do not run the application.

At completion, present the architecture and any decisions that require approval before Phase 2.

## **Prompt 2 – مكتبة 100+ خلفية احترافية**

هنا نريد مكتبة فعلية، وليس مجرد ألوان أو صور تجريبية. يجب أن يستطيع المستخدم استعراض الخلفيات واختيارها دون إنترنت بعد تنزيلها.

# MyStore – Promotional Poster System: Phase 2 – Build a Professional Background Library

Implement the background library for the Promotional Poster feature.

This phase focuses ONLY on acquiring, organizing, downloading, storing, and browsing poster backgrounds.

Use the architecture and findings from Phase 1.

## 1. Target

Provide at least 100 professionally selected poster backgrounds.

The backgrounds must be suitable for product advertising and must leave enough visual space for:

- Product images.
- Product names.
- Prices.
- Short descriptions.
- Feature labels.
- Promotional badges.
- Store information.

Do not collect 100 random photographs.

Select backgrounds designed for product presentation.

## 2. Background Categories

Create a categorized library:

1. Minimal White.
2. Minimal Dark.
3. Luxury Black and Gold.
4. Blue Modern.
5. Green Natural.
6. Warm Beige.
7. Technology.
8. Electronics.
9. Fashion.
10. Beauty and Cosmetics.
11. Food and Drinks.
12. Home and Furniture.
13. Jewelry and Accessories.
14. Sports.
15. Seasonal Promotions.
16. Discount and Special Offers.
17. Studio Product Display.
18. Abstract Geometric.
19. Soft Gradients.
20. Neutral Textures.

Aim for at least five backgrounds per category, giving at least 100 backgrounds in total.

Avoid excessive visual noise.

## 3. Source and Licensing Requirements

Acquire backgrounds only from sources that explicitly allow the intended commercial use.

Investigate official download/API options from:

- Pexels.
- Unsplash.
- Pixabay.
- Other suitable licensed sources.

Important:

- Do not scrape websites.
- Do not bypass rate limits.
- Do not download assets with unclear licensing.
- Do not redistribute restricted assets.
- Respect source attribution requirements.
- Store licensing information with each asset.
- Keep source URLs and author information when available.

If an asset cannot legally be bundled or redistributed inside the application, do not include it in the bundled library.

Instead, provide a compliant download-on-demand mechanism where the source license permits the intended use.

Do not use unverified images merely to reach the number 100.

## 4. Download and Storage

Create a dedicated background library manager.

Requirements:

- Download backgrounds in batches.
- Display download progress.
- Support retry on failure.
- Avoid downloading duplicates.
- Verify image dimensions and file integrity.
- Generate thumbnails.
- Cache previews.
- Store selected backgrounds locally.
- Support offline use after download.
- Allow removing downloaded backgrounds safely.
- Preserve backgrounds already used by saved posters.

Do not store large original images directly in SQLite.

Use SQLite metadata and the application's existing file-storage architecture.

## 5. Background Metadata

Each background should have:

- Stable asset ID.
- Display name.
- Category.
- Image path.
- Thumbnail path.
- Width and height.
- Aspect ratio.
- Main color palette.
- Source.
- Author when available.
- License information.
- Download status.
- Creation/import date.

Support future background updates without breaking saved posters.

## 6. Background Browser UI

Build a professional background selection screen.

Include:

- Category tabs.
- Search.
- Filter.
- Downloaded-only filter.
- Background preview.
- Download indicator.
- Selected background indicator.
- Favorites.
- Recently used backgrounds.

Use a responsive grid.

Show clear image thumbnails.

Avoid loading full-resolution images into every grid cell.

Use the existing image-loading library if available.

## 7. Background Quality Rules

Reject backgrounds that:

- Are too small.
- Are corrupted.
- Have watermarks.
- Contain prominent text.
- Have excessive detail behind text areas.
- Are unsuitable for product advertisements.
- Have unclear licensing.

Provide a good balance between:

- Light backgrounds.
- Dark backgrounds.
- Neutral backgrounds.
- Colorful backgrounds.

## 8. Initial Library

Prepare at least 100 verified backgrounds if the available licensed sources permit it.

If fewer than 100 can be verified, report the actual number and the reason.

Never fill the library with duplicates or fake entries.

Create a bundled starter collection of original, locally generated abstract backgrounds if needed, ensuring they are original assets and not copied from protected designs.

## 9. Performance

- Generate thumbnails.
- Load images asynchronously.
- Cache previews.
- Avoid main-thread downloads.
- Avoid decoding full-resolution images in the RecyclerView.
- Keep scrolling smooth.
- Handle low storage.
- Handle network interruption.

## 10. Deliverables

Create:

- `MYSTORE_PROMOTIONAL_BACKGROUND_LIBRARY.md`
- `MYSTORE_BACKGROUND_ASSET_LICENSES.md`
- `MYSTORE_BACKGROUND_DOWNLOAD_TESTS.md`

Include:

- Number of verified assets.
- Category counts.
- Sources.
- License information.
- Storage size.
- Offline behavior.
- Screenshots of the background browser.

Do not implement the poster editor or background removal in this phase.

At completion, report the actual number of usable backgrounds, not the planned number.

## **Prompt 3 – إزالة خلفية المنتج تلقائياً**

هذه المرحلة مهمة جداً. لا نريد مجرد جعل الصورة شفافة بشكل سيئ؛ يجب أن تبقى حواف المنتج طبيعية، خصوصاً المنتجات التي تحتوي على أجزاء دقيقة أو شفافة.

# MyStore – Promotional Poster System: Phase 3 – Automatic Product Background Removal

Implement a dedicated product-image background-removal workflow.

Use Java and the existing Android image architecture.

The objective is to isolate the actual product from its original background and generate a transparent PNG suitable for promotional posters.

## 1. Image Source Selection

When the user creates a poster, offer two image-source choices:

- Use Existing Product Image.
- Choose Another Image.

The second option must open the Android image picker.

The user must never be forced to use the image already stored in the product record.

Preserve the original product image.

Never overwrite or delete the original image during background removal.

## 2. Automatic Background Removal

When the user selects an image:

1. Validate the image.
2. Correct its EXIF orientation.
3. Detect the main foreground product.
4. Remove the background.
5. Produce a transparent PNG.
6. Display the result.
7. Allow the user to accept or retry.

The operation must not block the UI thread.

Show progress and a clear processing state.

## 3. Processing Technology

Use the background-removal architecture approved in Phase 1.

Prefer a reliable on-device Java-compatible solution where available.

If model files need downloading:

- Show download progress.
- Explain that the model is required.
- Handle offline conditions.
- Avoid repeatedly downloading the same model.
- Cache model files safely.

If an optional cloud provider is used:

- Ask for explicit user consent before uploading an image.
- Explain that the image will be processed remotely.
- Do not embed secret API keys in the Android application.
- Keep the provider replaceable.

Do not introduce Flutter or Kotlin dependencies.

## 4. Edge Quality

Pay special attention to:

- Hair-like fine details where applicable.
- Transparent objects.
- Glass.
- Cables.
- Small accessories.
- Irregular product edges.
- White objects on white backgrounds.
- Dark products on dark backgrounds.

Implement suitable mask refinement:

- Edge smoothing.
- Feathering.
- Removal of background halos.
- Transparent-border trimming.
- Preservation of product details.

Do not apply excessive feathering that makes the product blurry.

## 5. User Controls

After processing, provide:

- Original image preview.
- Background-removed preview.
- Before/After comparison.
- Retry processing.
- Choose another image.
- Restore original image.
- Accept result.

If the result is poor, the user must be able to use the original image without background removal.

Do not force the user to accept a bad cutout.

## 6. Product Placement Preparation

The final transparent PNG must:

- Preserve aspect ratio.
- Have a clean transparent background.
- Be cropped to suitable subject bounds.
- Keep enough transparent padding for poster composition.
- Avoid stretching.
- Avoid unnecessary white borders.

Store the processed image as a separate asset.

Associate it with the poster project, not the original product record.

## 7. Image Processing Safety

- Handle large images without OutOfMemoryError.
- Use sampled decoding where appropriate.
- Process off the main thread.
- Clean temporary files.
- Preserve image orientation.
- Handle unsupported formats.
- Handle cancellation.
- Prevent duplicate processing.
- Never overwrite the original.

## 8. Tests

Test with:

- White product on white background.
- Dark product on dark background.
- Product on a busy background.
- Product with irregular edges.
- Product with transparent parts.
- Low-resolution image.
- Large image.
- User-selected replacement image.
- Offline device.

Capture Before/After screenshots.

Record quality failures rather than hiding them.

## 9. Deliverables

Create:

- `MYSTORE_PRODUCT_BACKGROUND_REMOVAL.md`
- `MYSTORE_IMAGE_CUTOUT_QUALITY.md`
- `MYSTORE_BACKGROUND_REMOVAL_TESTS.md`

Document:

- Selected processing engine.
- Model requirements.
- Processing time.
- Memory use.
- Supported formats.
- Quality limitations.
- Actual test results.

Do not implement the full poster editor in this phase.

## **Prompt 4 – واجهة إنشاء الملصق واختيار المعلومات**

هنا يبدأ المستخدم رحلته: يختار الصورة والخلفية، ثم يحدد ما يريد إظهاره. يجب ألا نفرض عليه جميع المعلومات.

# MyStore – Promotional Poster System: Phase 4 – Poster Creation Wizard and Dynamic Content Selection

Implement the complete Promotional Poster creation wizard.

The feature must be accessible from:

- Product Details screen.
- Product long-press contextual action toolbar.

Use the existing product ID to load product information.

Do not create duplicate product records.

## 1. Entry and Product Context

When the user selects "Create Promotional Poster":

- Open the poster creation workflow.
- Load the selected product's available information.
- Display the product name and current selling price.
- Allow changing the image source.
- Keep the original product record unchanged.

The workflow should guide the user through a few clear steps.

Suggested steps:

1. Product Image.
2. Poster Information.
3. Background and Style.
4. Preview and Customize.

Display a clear progress indicator.

Allow returning to previous steps without losing selections.

## 2. Product Image

Allow:

- Use existing product image.
- Choose another image from device.
- Remove background.
- Keep original background.
- Replace selected image.
- Reposition or crop the product.

Do not force background removal.

Recommend it when the image has a distracting background.

## 3. Information Selection

Create a dedicated information selection screen.

The user chooses exactly what appears on the poster.

Use selectable cards or checkboxes with a live preview.

### Core Information

- Product name.
- Selling price.
- Previous price.
- Discount percentage.
- Short description.
- Product category.
- Product code.

### Product Features

- Product properties.
- Color.
- Size.
- Dimensions.
- Material.
- Brand.
- Other existing product attributes.

Only show attributes that actually exist and have values.

Do not display empty or undefined fields.

### Promotional Information

Add optional fields:

- Special offer.
- Limited-time offer.
- Best seller.
- New product.
- Discount badge.
- Free gift.
- Limited stock.
- Custom promotional message.
- Custom call-to-action.

Do not invent promotional claims.

Only display "Limited Stock", "Best Seller", or similar claims when the user enables them or the corresponding data supports them.

### Delivery and Service Information

Provide optional selectable items:

- Free Delivery.
- Fast Delivery.
- Delivery Available.
- Easy Returns.
- Warranty.
- Secure Payment.
- Cash on Delivery.
- Customer Support.
- WhatsApp Contact.
- Store Location.

Important:\
These are optional promotional claims.

Do not automatically enable them.

The user must confirm that each claim is actually offered by the store.

### Store Information

Allow:

- Store name.
- Store logo.
- Phone number.
- WhatsApp number.
- Social media username.
- Website.
- Address.

Prepopulate available store information from Store Profile.

Allow hiding each field.

Do not expose private or unnecessary store information by default.

## 4. Price Handling

Allow selecting:

- Current selling price.
- Previous selling price.
- Discount amount.
- Discount percentage.

Validate prices.

Do not calculate fake discounts.

If the previous price is unavailable, hide it.

If no discount exists, do not display a crossed-out price or discount badge.

Use the existing currency settings.

## 5. Live Content Preview

Display a live poster preview.

Every selected field should appear in the preview.

Every deselected field should disappear.

Changes must update immediately.

Do not require rebuilding the entire wizard after every checkbox change.

## 6. Content Density and Overlap Prevention

This is a critical requirement.

Users may select many fields.

The layout engine must automatically adjust:

- Font sizes within sensible limits.
- Spacing.
- Element positions.
- Product image size.
- Information grouping.
- Poster height or composition.
- Number of rows.
- Badge placement.

Do not allow:

- Text over the product image unintentionally.
- Price covering product details.
- Badges overlapping titles.
- Store information colliding with feature labels.
- Content extending outside the canvas.
- Icons overlapping text.

When the selected information becomes too large:

- Reorganize the layout.
- Reduce decorative elements.
- Move secondary information into a compact section.
- Suggest hiding optional fields if necessary.

Never make essential price text unreadably small.

Show a clear warning if the selected content cannot fit.

## 7. Custom Text

Allow adding:

- A short promotional headline.
- A short subtitle.
- A call-to-action.
- Optional product notes.

Apply sensible character limits.

Support Arabic, French, and English text.

Preserve RTL/LTR direction.

## 8. Localization and Theme

The wizard UI must support all application languages and themes.

The poster content should use the language selected by the user, while custom text remains exactly as entered.

The poster's visual theme must be selected independently from the application screen theme.

## 9. Deliverables

Create:

- `MYSTORE_POSTER_CREATION_WIZARD.md`
- `MYSTORE_POSTER_CONTENT_OPTIONS.md`
- `MYSTORE_POSTER_DYNAMIC_LAYOUT_RULES.md`

Document:

- All supported fields.
- Default selections.
- Validation rules.
- Dynamic layout behavior.
- Screenshots of each wizard step.

Do not implement the full template editor in this phase.

## **Prompt 5 – Styles متعددة ومحرر احترافي**

هنا نريد تنوعاً حقيقياً في التصاميم، وليس تغيير لون الخلفية فقط. نحتاج مثلاً Minimal وLuxury وModern وProduct Studio وغيرها.

# MyStore – Promotional Poster System: Phase 5 – Professional Styles, Templates, and Poster Editor

Implement the poster design library and interactive editor.

Use the existing Java/XML architecture.

## 1. Design Styles

Provide a diverse collection of professionally designed poster styles.

At minimum:

1. Minimal Clean.
2. Modern Blue.
3. Luxury Black and Gold.
4. Elegant White.
5. Dark Technology.
6. Soft Beige.
7. Natural Green.
8. Fashion Editorial.
9. Beauty Premium.
10. Food Promotion.
11. Electronics Showcase.
12. Colorful Sale.
13. Product Studio.
14. Geometric Modern.
15. Seasonal Promotion.

Each style must have its own layout, typography, visual hierarchy, spacing, and composition.

Do not create 15 copies of the same template with different colors.

## 2. Template Selection

Display templates in a visual gallery.

Each template card must show:

- Full preview.
- Style name.
- Suitable product categories.
- Aspect ratio.
- Light/dark visual character.

Allow the user to preview a template before selecting it.

Templates must work with different product names, prices, descriptions, and product image proportions.

## 3. Product Image Composition

The product image must be the visual focus.

Support:

- Scale.
- Position.
- Rotation.
- Fit.
- Crop.
- Transparent cutout.
- Shadow.
- Optional outline.
- Optional soft glow.
- Background replacement.

Effects must be subtle and configurable.

Avoid excessive visual effects.

Do not distort the product.

Preserve its original aspect ratio.

## 4. Poster Editor

Create an editor with:

- Poster canvas.
- Live preview.
- Background selector.
- Template selector.
- Layers/elements list.
- Text properties.
- Image properties.
- Color controls.
- Alignment tools.
- Undo.
- Redo.
- Reset to template.

Allow selecting and repositioning editable elements.

Support resizing and alignment guides.

Do not make every background decorative element editable if that would complicate the experience.

## 5. Layout and Overlap Engine

This is one of the most important parts.

Create a layout validation system.

Each element must have:

- Bounding box.
- Position.
- Dimensions.
- Z-order.
- Visibility.
- Minimum readable font size.
- Safe-area constraints.

Validate:

- Text collision.
- Image collision.
- Price collision.
- Badge collision.
- Canvas overflow.
- Footer overlap.
- Store information overlap.

Some intentional overlap may be used for design effects, but it must be explicitly supported by the selected template.

Do not let important information accidentally overlap.

## 6. Adaptive Layout

Different products have different image shapes and information density.

The editor must support:

- Tall products.
- Wide products.
- Square products.
- Small transparent cutouts.
- Long product names.
- Large prices.
- Multiple promotional badges.
- Many selected features.

Adjust the composition intelligently.

Do not force all products into one fixed image size.

If a template cannot fit the selected content, suggest a more suitable template.

## 7. Poster Dimensions

Support:

- Portrait social-media poster.
- Square poster.
- Landscape poster.
- WhatsApp-friendly dimensions.
- Custom dimensions where supported.

Maintain high visual quality at export resolution.

Keep text and important elements inside safe margins.

## 8. Template Persistence

Save custom poster designs.

Store:

- Template ID.
- Selected background ID.
- Selected product image reference.
- Element positions.
- Text content.
- Selected information.
- Style settings.
- Canvas dimensions.

Use SQLite for metadata and the existing file storage for image assets.

Do not store full-resolution bitmap data directly in SQLite.

When a background asset is removed from the library, preserve a local copy for saved posters that depend on it.

## 9. Localization

Support Arabic RTL, French LTR, and English LTR.

Do not force RTL text into LTR layouts.

Keep prices and numerical values correctly ordered.

## 10. Deliverables

Create:

- `MYSTORE_POSTER_DESIGN_STYLES.md`
- `MYSTORE_POSTER_EDITOR_ARCHITECTURE.md`
- `MYSTORE_POSTER_LAYOUT_VALIDATION.md`
- `MYSTORE_POSTER_TEMPLATE_PERSISTENCE.md`

Provide screenshots of at least six substantially different design styles.

Do not implement WhatsApp sharing in this phase.

## **Prompt 6 – إنشاء الصورة ومشاركتها عبر WhatsApp**

بعد اكتمال التصميم، يجب أن يستطيع المستخدم إنتاج صورة فعلية بجودة عالية، وليس مجرد Screenshot للشاشة.

# MyStore – Promotional Poster System: Phase 6 – High-Quality Image Export and WhatsApp Sharing

Implement the final poster rendering, image export, saving, and sharing functionality.

Use the existing Android Java architecture.

## 1. Final Poster Rendering

Generate the poster as a real image from the poster document model.

Do not capture the Android editor screen as a screenshot.

The export renderer must reproduce:

- Background.
- Product image.
- Text.
- Prices.
- Promotional badges.
- Icons.
- Store information.
- Shadows and effects.
- Element positions.
- Typography.
- RTL/LTR layout.

The exported image must match the final editor preview.

## 2. Export Quality

Support:

- PNG with transparency when required.
- High-quality JPEG.
- WebP if supported by the existing export architecture.

Provide suitable output sizes for:

- WhatsApp sharing.
- Square social media.
- Portrait poster.
- Landscape poster.

Preserve image clarity.

Avoid pixelated text.

Use appropriate font rendering and anti-aliasing.

Do not upscale tiny source images excessively without warning.

## 3. Preview Before Export

Before saving or sharing, display a final preview.

Provide:

- Back to Edit.
- Save Image.
- Share.
- Share via WhatsApp.

Allow the user to return to the editor without losing changes.

## 4. Save Image

Save the generated poster through Android's supported media-storage mechanism.

Requirements:

- Use an appropriate application album or folder.
- Use a meaningful filename.
- Avoid overwriting unrelated images.
- Handle duplicate filenames safely.
- Request permissions only when required.
- Show clear success or failure feedback.

Do not save temporary preview images as final posters.

## 5. WhatsApp Sharing

Integrate with Android's standard sharing mechanisms.

Allow:

- Share through WhatsApp if installed.
- Share through Android Sharesheet if WhatsApp is unavailable.
- Choose an individual or group inside WhatsApp after opening its sharing interface.

Use a secure content URI with appropriate temporary read permissions.

Do not use insecure file:// URIs.

Do not attempt to send messages automatically.

The user must review and confirm the recipient and message inside WhatsApp.

## 6. Optional Message

Allow the user to create an accompanying message.

Suggested structure:

Product name.

Price.

Short promotional description.

Store contact information.

Keep the message editable.

Do not force the user to include it.

## 7. Error Handling

Handle:

- Insufficient storage.
- Failed image rendering.
- Missing product image.
- Unsupported fonts.
- Missing background asset.
- WhatsApp not installed.
- Sharing failure.
- Invalid poster dimensions.

Do not lose the saved poster project if export fails.

## 8. Performance

- Render off the main thread.
- Avoid memory-heavy full-resolution operations on the UI thread.
- Release temporary bitmap resources.
- Reuse cached assets safely.
- Avoid excessive memory allocations.
- Show progress for lengthy rendering.

## 9. Deliverables

Create:

- `MYSTORE_POSTER_EXPORT.md`
- `MYSTORE_POSTER_WHATSAPP_SHARING.md`
- `MYSTORE_POSTER_EXPORT_TESTS.md`

Document:

- Supported formats.
- Export resolutions.
- Storage behavior.
- WhatsApp sharing behavior.
- Actual test results.
- Screenshots of exported posters.

Do not perform automatic message sending.

## **Prompt 7 – الاختبار النهائي ومراجعة الجودة**

هذا أهم اختبار بعد تنفيذ المراحل الست. لا نريد أن يقول Antigravity إن كل شيء ممتاز دون فتح الواجهات وتجربة منتجات مختلفة ومقارنة الصور الناتجة.

# MyStore – Promotional Poster System: Phase 7 – Full End-to-End Testing and Visual Quality Audit

The Promotional Poster Creation System has been implemented.

Now perform a complete functional, visual, performance, and compatibility audit.

You are authorized to build, install, launch, and test the application on the connected Android device.

Do not claim success without actual testing and screenshots.

## 1. Entry Point Tests

Verify both entry points:

### Product Details

- Open a product.
- Select Create Promotional Poster.
- Verify the correct product is loaded.

### Product Long-Press

- Long-press a product.
- Verify the contextual toolbar appears.
- Select Create Promotional Poster.
- Verify the correct product is loaded.
- Verify the selection state does not cause duplicate poster creation.

## 2. Product Image Tests

Test:

- Existing product image.
- Alternative image selected from the phone.
- Background removal.
- Original image retained.
- Background removal cancelled.
- Background removal retried.
- Transparent PNG output.
- White product.
- Dark product.
- Irregular edges.
- Tall image.
- Wide image.
- Low-resolution image.

Verify that product images are not stretched, cropped incorrectly, or hidden behind decorative elements.

## 3. Background Library Tests

Verify:

- At least 100 actual usable backgrounds, if that number was achieved.
- Categories work.
- Search works.
- Favorites work.
- Preview works.
- Downloads work.
- Offline backgrounds remain available.
- Duplicate downloads are prevented.
- Missing or corrupted assets are handled correctly.
- License metadata is available.

Do not count duplicate files as separate backgrounds.

## 4. Content Selection Tests

Test all selectable information:

- Product name.
- Selling price.
- Previous price.
- Discount.
- Description.
- Category.
- Product attributes.
- Brand.
- Warranty.
- Delivery.
- Return policy.
- Secure payment.
- Cash on Delivery.
- Store logo.
- Store name.
- Store phone.
- WhatsApp number.
- Website.
- Promotional headline.
- Custom call-to-action.

Verify that disabled fields do not appear in the poster.

Verify that missing product attributes are not displayed.

Verify that promotional claims are never invented or automatically enabled.

## 5. Layout and Overlap Tests

Create posters using:

### Scenario A

Product image and price only.

### Scenario B

Long product name, price, and description.

### Scenario C

Product image, many features, delivery, warranty, and return policy.

### Scenario D

Long Arabic product name with Arabic promotional text.

### Scenario E

French and English content.

### Scenario F

A product with a tall image.

### Scenario G

A product with a wide image.

### Scenario H

A product with a small or low-resolution image.

For every scenario verify:

- No unintended overlapping.
- No text outside the canvas.
- No cropped price.
- No hidden product image.
- No unreadable text.
- No overlapping badges.
- No missing information.
- Appropriate image scaling.
- Correct RTL/LTR alignment.

## 6. Design Comparison

Select at least ten substantially different poster styles.

Generate posters using the same product and information.

Capture screenshots and compare:

- Visual hierarchy.
- Product prominence.
- Price visibility.
- Text readability.
- Background suitability.
- Spacing.
- Effects.
- Overall advertising quality.

Do not accept templates that are merely recolored duplicates.

Identify the strongest designs and the weakest designs.

## 7. Export Verification

For each selected design:

- Export PNG.
- Export JPEG.
- Save to device.
- Open exported image.
- Compare it against the editor preview.
- Verify text and image clarity.
- Verify no editor controls appear in the export.
- Verify the correct dimensions.
- Verify no content is cut off.

## 8. WhatsApp Verification

Test:

- WhatsApp installed.
- WhatsApp unavailable.
- Android Sharesheet fallback.
- Image URI access.
- Temporary read permission.
- Arabic accompanying message.
- French accompanying message.
- English accompanying message.

Verify that the poster is actually attached to the sharing intent.

Do not automatically send a message.

## 9. Device and Performance Tests

Test on the connected Android device.

Record:

- Android version.
- Device model.
- Processing time for background removal.
- Poster rendering time.
- Peak memory use if measurable.
- Image export time.
- Background library loading time.
- Scrolling performance.

Test:

- Large images.
- Low memory conditions.
- Offline mode.
- Interrupted downloads.
- Repeated poster creation.
- Repeated background removal.
- Navigation away from and back to the editor.

Look for crashes, memory leaks, and temporary file accumulation.

## 10. Localization and Themes

Test the poster creator interface in:

- Arabic RTL.
- French LTR.
- English LTR.

Test all existing application themes and both Light and Dark Modes.

The generated poster must preserve its selected poster style independently of the app's current Dark/Light screen appearance.

All displayed numeric values must use Western Arabic digits:

`0123456789`

## 11. Data Integrity

Verify:

- Original product images remain unchanged.
- Product prices remain unchanged.
- Product stock remains unchanged.
- No duplicate products are created.
- Saved poster projects reopen correctly.
- Custom templates remain available.
- Background assets used by saved posters remain accessible.
- Temporary files are cleaned up safely.

## 12. Required Final Report

Create:

1. `MYSTORE_PROMOTIONAL_POSTER_FINAL_QA.md`
2. `MYSTORE_POSTER_DESIGN_COMPARISON.md`
3. `MYSTORE_POSTER_DEVICE_PERFORMANCE.md`
4. `MYSTORE_POSTER_KNOWN_ISSUES.md`

Include:

- Every test executed.
- Pass/fail results.
- Actual background count.
- Number of usable templates.
- Before/after screenshots.
- Exported poster examples.
- Device details.
- Performance measurements.
- Failed tests.
- Remaining issues.

## 13. Final Visual Review

Select five different products from the actual test dataset.

Generate at least three different poster designs for each product.

This should produce at least 15 poster examples.

Inspect every image manually.

Reject any design with:

- Poor product isolation.
- Unreadable price.
- Incorrect text direction.
- Overlapping content.
- Excessive effects.
- Unbalanced layout.
- Distorted product image.

Provide a visual comparison sheet containing the 15 generated examples.

Do not automatically choose a winner. Present the results so the user can decide which styles should be improved or retained.

## STRICT CONSTRAINTS

- Java only.
- XML layouts.
- SQLite.
- No Firebase.
- No Kotlin.
- No Jetpack Compose.
- No fake test results.
- No invented background counts.
- No unlicensed assets.
- No destructive changes to actual product data.
- Preserve all existing business logic.
- Tax Invoice operations must never modify product stock.

At completion, provide a clear report of what actually works, what failed, and what needs refinement.

## **كيف سنعرف أن النتيجة ممتازة؟**

هذه هي النتيجة التي أريدك أن تراجعها بعد المرحلة السابعة:

[Product Photo Generator: Clone Background for Product Photos | PicWish](https://images.openai.com/static-rsc-4/qGuWkILeVbAXt0qNu-HMhwTRjVgyVOnVsre0DDjUstzcabpA2L9DS5XwmVUB2i6syJOAlF1IJ2Hf-gXeuyruasGn1jxObB4IpDK8MXarBOv1KpadJ6ykIl7grvWik7xyRAUpj5AZgNJ16_MA4WbDDom7tjGt49kRaZ7G5F-Tgk8?purpose=inline)

**Minimal**

منتج بارز ومعلومات قليلة.

[Transfer Poster Design for EviDenS de Beaute by lorand.peli | Design #5432940](https://images.openai.com/static-rsc-4/ipJJow5ozYIocykXHuwMbV0WYfCLqhuHKEd2kFVeAFvZ_0xpNEB0TMIYHlF0Z58im_Iv1Db2WR8DWSEqE3E3ZwDohmtvibLQQpdSCRVdfGYIHnO_MNtXTQShyRJTU7WaonlG3Ff0f0ApKO0iQ0OoH9BqntIxF9iiumvEQVwLIFg?purpose=inline)

**Luxury**

للمنتجات الفاخرة والعطور والإكسسوارات.

[Futuristic Apple Product - Social Media Design :: Behance](https://images.openai.com/static-rsc-4/IX4qDPxaV6oZkWot-fTTYl9O8R7_qYgySlQOF2Mns5Cdm1fSEICBL7jkd6O4KYDIgdK_hEyT0bmJMvQbx1zypyxYz-ZTK4LvIHkOjXqpAVZlvLnWp9wZR5VR72gIeRPe-_pN9M0M0za-nlekIKcNrypUVlPWxOlANAJ3GP51Gew?purpose=inline)

**Technology**

للإلكترونيات والتقنية.

[Organic Skincare Product Promotion Flyer Template](https://images.openai.com/static-rsc-4/BSyEETTj9_bgcpbDt3ZdsI0UW-WCV2FHFHLmjXntKm2dFENvZMCy1kcM8mE3JjCRYDkSQRIWaZBG_pjR5dXhgRFfDatkGf2zm0HIrhARyIYSxOL0daxAx84jTjDt6M6Ihm_aHDAuiIPsFC8yvgef7nN_nQaN0NRvFdcHom3iMbs?purpose=inline)

**Natural**

للمنتجات الطبيعية والغذائية.

**ملاحظتي التقنية الأهم:** لا تجعل تنزيل 100 خلفية شرطاً يضر بأداء التطبيق. اجعل هناك مجموعة أساسية محلية صغيرة وسريعة، وبقية المكتبة تُنزّل عند الطلب، مع الاحتفاظ بالخلفيات المستخدمة في الملصقات المحفوظة.

كذلك، لا أنصح باستخدام خدمة إزالة خلفية تتطلب دفعاً أو API Key قبل تقييم البدائل. وثائق إزالة الخلفية والخدمات المتاحة تختلف في دعم Java وAndroid، لذلك يجب أن يثبت Antigravity توافق الحل المختار قبل إضافة الاعتمادية للمشروع.&#x20;

[image](https://www.google.com/s2/favicons?domain=https://bybybg.com\&sz=32)

ByByBG+2



**طريقة العمل:** ابدأ بـ Prompt 1 فقط. بعد أن يسلّمك تقرير التحليل، انتقل إلى Prompt 2، وهكذا. لا تشغّل المراحل كلها مرة واحدة؛ فهذا سيساعدنا على اكتشاف الأخطاء مبكراً ومراجعة جودة كل مرحلة قبل الانتقال إلى التالية.