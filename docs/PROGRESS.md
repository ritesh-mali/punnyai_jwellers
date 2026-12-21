# PUNNYAI JEWELERS — Build Progress

**Status:** Delivered (Live E2E API verified; awaiting Chrome remote debugging for visual screenshots/recording & local MySQL `DB_PASSWORD` in `.env`)

## Environment Snapshot (2026-12-21)
- **OS:** Windows (PowerShell 5.1)
- **Node.js:** `v24.12.0` / **npm:** `11.6.2` (`npm.cmd`)
- **Java:** **Eclipse Temurin JDK 21.0.13.1 LTS** installed (`C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot`)
- **Maven:** Apache Maven `3.9.6`
- **MySQL:** `MySQL80` (`8.0.46`) running on port `3306`; password required in `.env` (never guessed).
- **Local Preview Profile:** `application-demo.yml` (H2 MySQL-mode) runs the live demo immediately. Production config (`application.yml`) targets MySQL 8 + Flyway (`V1__init_schema.sql`).

## Phase Checklist
- [x] **Phase 0:** Environment inspection, `docs/SPEC.md`, `AGENTS.md`, `docs/PROGRESS.md`, plan approved
- [x] **Phase 1:** Monorepo layout, Spring Boot 3.3 + Java 21 + Flyway MySQL 8 schema, JWT/BCrypt/RBAC, rate limiting, CORS, OpenAPI, React 18 + TS + Tailwind theme tokens, i18n shell
- [x] **Phase 2:** Procedural 3D jewellery models (curb chain, rope chain, comfort-fit band, solitaire ring, payal with slit ghungroo bells, engraved kada, teardrop necklace, pooja diya), `/dev/models` review lab, full-screen emerald hero, WebGL fallback, reduced motion
- [x] **Phase 3:** Storefront (all 13 home sections, shop/category/filters/search suggestions, product detail with 3D/GLB/illustrative label/specs/price breakdown/variants/pincode check/reviews/wishlist, cart drawer + page, checkout, auth, profile, addresses, orders, order detail, track order, wholesale, legal pages, clearly labeled `DEMO` data across all 8 categories)
- [x] **Phase 4:** Admin panel (`/admin` dashboard, products + archive + media/GLB upload, silver rates + history, inventory RAW/WIP/FINISHED/DAMAGED + alerts, orders/shipping/refunds, wholesale review, coupons, reviews moderation, notifications, settings, audit logs, one-click `DEMO` removal)
- [x] **Phase 5:** Dynamic pricing engine, immutable order snapshots, timed stock reservations with pessimistic locking, validated order state machine + COD path, GST printable invoices, CSV/Excel (`.xlsx`) reports
- [x] **Phase 6:** Razorpay integration (official docs verified, HMAC checkout & raw-body webhook verification, idempotency, full/partial refunds, `SIMULATED` mode)
- [x] **Phase 7:** Shiprocket integration (official docs verified, serviceability, adhoc order, AWB, label, manifest, pickup, cancel, RTO, never auto-marking `SHIPPED`, `SIMULATED` mode)
- [x] **Phase 8:** Notifications (Email/WhatsApp/In-app with retry & idempotency) & Wholesale portal (enquiry, GSTIN, doc upload, approval, MOQ, tier pricing)
- [x] **Phase 9:** Automated JUnit suite (6/6 passed), live 11-step E2E API verification (passed), Vite production build (passed), README, `.env.example`, `start.ps1`, `docs/DEPLOYMENT.md`

## Verified Bugs Caught & Fixed During Live E2E
- Fixed `LazyInitializationException` (HTTP 500) on `AdminController` shipment creation/actions, payments, refunds, wholesale, reviews, settings, silver rates, addresses, and notifications by mapping all entities to clean DTO maps in `ViewMapper.java`.
- Fixed `AdminPage.tsx` settings save endpoint (`/admin/settings`).

## Remaining Manual Verification Items
- **Visual browser check (390px & 1440px) + screenshots/recording:** Chrome remote debugging (`DevToolsActivePort`) was not active when the browser verifier connected. Enable it at `chrome://inspect/#remote-debugging` and ask me to run the visual screenshot walkthrough.
- **MySQL 8 live run:** Copy `.env.example` → `.env`, enter your local `MySQL80` password, run `database/init.sql`, and start with `.\start.ps1`.
