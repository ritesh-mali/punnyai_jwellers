# PUNNYAI JEWELERS — Master Specification

**Tagline:** *"Crafted in Silver. Made for Generations."*

## 1. Purpose & Vision
A production-ready, fully working silver jewellery e-commerce website, admin panel, and backend for **retail and wholesale customers across India**. Designed to be demonstrated to a client with luxury aesthetics rooted in Indian tradition and complete end-to-end functionality.

## 2. Technology Stack

### Frontend (`frontend/`)
- React 18, TypeScript, Vite
- Tailwind CSS
- React Router
- TanStack Query
- Zustand
- Framer Motion, GSAP
- Three.js, React Three Fiber, Drei
- Lucide React icons

### Backend (`backend/`)
- Java 21 (see Environment Note in `PROGRESS.md` regarding installed JDK 17 vs 21)
- Spring Boot 3.x
- Spring Security, JWT, BCrypt
- Spring Data JPA / Hibernate
- MySQL 8
- Flyway migrations
- Maven
- Bean Validation (`jakarta.validation`)
- OpenAPI / Swagger UI (`springdoc-openapi`)

### External Services (env-var configured; safe SIMULATED fallback when keys absent)
- Razorpay (payments & refunds)
- Shiprocket (serviceability, rates, shipments, AWB, labels, manifests, pickup, tracking, cancellation, RTO)
- Cloudinary (images, video, GLB/3D assets)
- WhatsApp Cloud API (order/shipping notifications)
- Email / SMTP (transactional email)

All secrets must come from environment variables. Never commit secrets.

## 3. Design System & Theme Tokens
- **Deep emerald** `#0E3B34` — header, hero, footer
- **Dark emerald** `#081F1C` — hero gradient, dark sections
- **Warm ivory** `#FAF6EE` — page background
- **White** `#FFFFFF` — cards
- **Antique gold** `#C9A45C` — buttons with dark text, borders, accents on dark areas
- **Royal maroon** `#6E1F35` — sale tags, highlights, links on ivory
- **Silver** `#D9DCE1` — 3D highlights and dividers
- **Charcoal** `#1E1E1E` — body text
- **Contrast rule:** Never use antique gold for small text on light backgrounds.

### Typography & UX
- Headings: **Cormorant Garamond**
- Body: **Manrope**
- Luxury with Indian tradition; generous spacing, large product imagery, consistent cards, thin gold dividers.
- Full-screen emerald hero with 3D jewellery in warm studio light, one clear headline, and CTAs for **Shop Collection** and **Wholesale Enquiry**.
- Scroll reveals, card lift with second image on hover, smooth page and cart drawer transitions.
- Sticky header, search suggestions, mobile bottom navigation, skeleton loaders, toasts.
- Mobile-first. English now, structured with i18n keys ready for Marathi (`mr`) and Hindi (`hi`).

### Home Page Sections
1. Full-screen 3D Emerald Hero
2. Categories
3. Featured Products
4. Bestsellers
5. New Arrivals
6. Why Us
7. Purity Guide
8. Craftsmanship
9. Wholesale Banner / Enquiry CTA
10. Real Testimonials (hidden when none exist)
11. Social gallery/links
12. Newsletter signup
13. Footer

## 4. 3D Jewellery (React Three Fiber)
Built procedurally in code (no plain spheres or tori as stand-ins):
1. **Curb chain** — interlocking twisted oval links, instanced along a curve.
2. **Rope chain** — helically twisted strands.
3. **Rings** — lathed comfort-fit band, plus a prong-set solitaire with faceted stone.
4. **Payal** — fine double chain with slit ghungroo bells and gentle sway.
5. **Kada** — open cuff with rounded ends and engraved texture.
6. **Necklace** — draped chain with pendant and drops.
7. **Pooja diya** — ornate silver oil lamp.

### Material & Rendering Rules
- `metalness: 1`, `roughness: 0.12–0.25`, studio reflections (`<Environment>` / lightformers), soft shadows, gold rim light.
- Hero: floating necklace, rings, kada, and payal with mouse parallax and scroll animation.
- Product page: rotate and zoom. Show product's uploaded GLB if available; otherwise photos (or optional generic illustrative model clearly labeled **"Illustrative, not the actual product"**).
- `/dev/models` review page showing all procedural models with controls.
- Lazy-load 3D, cap device pixel ratio on mobile, honor `prefers-reduced-motion`, graceful static image fallback when WebGL is unavailable.

## 5. Storefront Pages & Features
Pages:
- Home (`/`)
- Shop (`/shop`)
- Category (`/category/:slug`)
- Product detail (`/product/:slug`)
- Collections (`/collections`, `/collections/:slug`)
- About (`/about`)
- Contact (`/contact`)
- Wholesale (`/wholesale`)
- Cart (`/cart` + slide-over drawer)
- Checkout (`/checkout`)
- Auth: Login (`/login`), Register (`/register`), Password Reset (`/reset-password`)
- Account: Profile (`/profile`), Addresses (`/addresses`), Wishlist (`/wishlist`), Orders (`/orders`), Order Detail (`/orders/:orderNumber`)
- Track Order (`/track-order`)
- Legal: Privacy (`/privacy`), Terms (`/terms`), Shipping (`/shipping`), Returns (`/returns`)
- Dev model review (`/dev/models`)

### Categories
Chains, Payal, Rings, Bracelets, Necklaces, Pooja Articles, Traditional Jewellery, Other.

### Filters
Category, price range, weight range, purity, hallmark, availability, new arrival, bestseller.

### Product Detail
Images, video, zoom, SKU, net/gross weight, purity, hallmark, HUID (only if verified), making & other charges breakdown, dimensions, size variants, stock status, delivery estimate (pincode check), related items, reviews, wishlist toggle.

### Cart
Persistent cart (guest local + authenticated server sync), coupons, shipping calculation, configurable tax. Server always revalidates price, discounts, tax, shipping, and stock.

## 6. Admin Panel (`/admin`)
- Dashboard with real sales, order, customer, stock, and payment figures.
- Manage: products (archive instead of delete), categories, images, 3D models, silver rates (+ history), purity definitions, inventory (raw / WIP / finished / damaged, movements, low-stock alerts), orders, shipping, payments, refunds, customers, wholesale (enquiries, approvals, docs, pricing, MOQ), coupons, reviews, content (CMS/banners/testimonials/FAQ/social), reports (CSV/Excel export), notifications, roles & users, settings (store, GST invoice config, tax, shipping, Razorpay/Shiprocket modes).
- One-click admin action to remove all `DEMO`-tagged seed products/data.

## 7. Business Rules
1. **Purity & Hallmark:** Entered per product. Never assume 925 or BIS.
2. **Dynamic Pricing Formula:**
   `metalCost = netWeightGrams * (fineness / 1000) * ratePerGram999`
   Add making charge, wastage, other charges, margin, tax, and shipping — configurable per product for **retail** and **wholesale**.
3. **Silver Rates:** Manual entry unless a provider is configured. Maintain full rate history. Orders store an **immutable price snapshot** so later rate changes never alter historical orders.
4. **Inventory & Reservations:** Timed stock reservations (`PENDING_PAYMENT` expiry), no overselling (pessimistic locking / atomic conditional updates), movement history, low-stock alerts, stock buckets (`RAW`, `WIP`, `FINISHED`, `DAMAGED`). If payment arrives after reservation expiry, recheck stock and flag the order/payment for refund if unavailable.
5. **Order Lifecycle:**
   `PENDING_PAYMENT` → `CONFIRMED` → `PROCESSING` → `PACKED` → `SHIPPED` → `IN_TRANSIT` → `OUT_FOR_DELIVERY` → `DELIVERED`, plus `PAYMENT_FAILED`, `CANCELLED`, `RETURN_REQUESTED`, `RETURNED`, `REFUND_PENDING`, `REFUNDED`, `PARTIALLY_REFUNDED`, `RTO_INITIATED`, `RTO_DELIVERED`, `FLAGGED_FOR_REFUND`.
   Validate every state transition and log who/when/why. **COD** follows its own validated path.
6. **Razorpay:** Read official docs before coding. Test mode first. Server-side order creation, HMAC signature verification, raw-body webhook signature verification, idempotent event processing (no duplicates), full and partial refunds. Label `SIMULATED` when keys are absent.
7. **Shiprocket:** Read official docs before coding. Serviceability, rates, courier choice, shipment creation, AWB, label, manifest, pickup, tracking, cancellation, RTO. **Creating a shipment does not mark the order as shipped.** Label `SIMULATED` when keys are absent.
8. **Notifications:** Account, order, payment, shipping, and refund events across Email / WhatsApp / In-app. Retry queue with backoff and idempotency keys (no duplicates).
9. **Wholesale:** Enquiry form, GSTIN + document upload, admin approval/rejection, MOQs, private wholesale pricing/tiers, dedicated order history.
10. **Reports & Invoices:** Sales, stock, payment, and shipping reports with CSV and Excel (`.xlsx`) export. Configurable GST invoice generation (printable/PDF-ready HTML/server PDF) without invented GSTIN/addresses.

## 8. Security & Quality
- Roles: `ADMIN`, `STAFF`, `CUSTOMER`, `WHOLESALE_CUSTOMER`
- Ownership checks on all user-scoped resources (orders, addresses, wishlist, cart, wholesale docs).
- Rate limiting on auth, checkout, enquiries, and webhooks (as appropriate).
- CORS allowlist & CSRF strategy documented and enforced (stateless Bearer JWT + strict Origin/SameSite for cookies if used).
- Strict file upload validation (extension, MIME/magic bytes, size limits).
- Audit logs for admin actions, rate updates, order status changes, refunds, and wholesale approvals.
- Responsive (390px mobile, tablet, 1440px desktop), accessible (ARIA, keyboard nav, contrast), SEO-friendly (titles, meta, semantic HTML, JSON-LD).
- Loading, empty, and error states on every view.
- Automated tests: auth, pricing, stock concurrency, orders, payments, webhooks, shipping, and wholesale access (with provider mocks).

## 9. Working Demo & Verification
- Every page, button, filter, and form connected to the real backend and MySQL database.
- Seed `DEMO` products across all 8 categories, clearly labeled `DEMO`, removable in one admin action.
- End-to-end proven journey:
  1. Register customer
  2. Browse & filter catalog
  3. Add to cart
  4. Apply coupon
  5. Checkout
  6. Pay (Razorpay test mode, or `SIMULATED` without keys)
  7. View order in Admin
  8. Create `SIMULATED` shipment
  9. Update status through fulfillment
  10. Track order as customer
- Silver rate update proof: change 999 silver rate → product prices update dynamically while existing order snapshot stays unchanged.
- Click-test links/buttons, fix console errors and failed network requests.

## 10. Delivery Structure
- `frontend/`
- `backend/`
- `database/`
- `docs/`
- `README.md`
- `.gitignore`
- `.env.example`
- One command to start everything (`start.ps1` / `start.sh` or `npm` script)
- Demo logins configured via local environment settings
- Screenshots (390px & 1440px) + demo recording
- Honest list of what is still `SIMULATED`
