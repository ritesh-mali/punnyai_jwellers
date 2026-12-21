# AGENTS.md — Working Rules for PUNNYAI JEWELERS

1. **Plan & Approval Gate:** Before modifying application code, inspect the environment, write `docs/SPEC.md`, `AGENTS.md`, and `docs/PROGRESS.md`, and present an implementation plan and task list for user approval. After approval, proceed through all phases unless blocked by a real credential or business decision.
2. **Truthfulness & Zero Fabrication:**
   - Never invent real silver rates, purity defaults, stock numbers, HUIDs, GSTINs, store addresses, phone numbers, reviews, or credentials.
   - Label all sample/seed records clearly with `DEMO` (or `is_demo = true` + visible `DEMO` badge).
   - Never report a payment, refund, or shipment as successful without provider confirmation. Label all mock/fallback operations clearly as `SIMULATED`.
3. **No Dead Ends or Stubs:** No TODO stubs, dead buttons, lorem ipsum, broken images, or hardcoded products/statistics in UI components. Every page, button, filter, and form must connect to the real backend and database.
4. **Official Docs First:** Before implementing Razorpay or Shiprocket integrations, read their official documentation (via web search) and never invent endpoint paths, headers, or webhook payload schemas.
5. **Security & Secrets:**
   - All secrets live in environment variables (`.env` gitignored; `.env.example` committed with placeholders only).
   - Enforce RBAC (`ADMIN`, `STAFF`, `CUSTOMER`, `WHOLESALE_CUSTOMER`), ownership checks, input validation, upload validation, rate limiting, CORS, and audit logs.
   - Preserve raw request bodies for webhook HMAC signature verification.
6. **Domain Integrity:**
   - Purity and hallmark are always explicit per product (never assume 925 or BIS).
   - Server always computes/revalidates prices, coupons, tax, shipping, and stock.
   - Orders keep immutable price snapshots.
   - Use atomic/locked stock reservations to prevent overselling.
   - Creating a shipment does not mark an order as `SHIPPED`.
   - Archive products instead of hard-deleting them.
7. **Design Fidelity:**
   - Adhere strictly to the emerald/ivory/gold/maroon/silver/charcoal palette and Cormorant Garamond + Manrope typography.
   - Never use antique gold (`#C9A45C`) for small text on light backgrounds.
   - Support mobile-first (390px) and desktop (1440px), reduced motion, WebGL fallback, and i18n-ready keys.
8. **Verification Per Phase:**
   - Run builds and automated tests after each phase.
   - Verify UI flows in a real browser at both **390px** and **1440px**, checking console errors and failed network requests.
   - Capture screenshots and record status updates in `docs/PROGRESS.md`.
9. **Windows PowerShell Note:** Use `npm.cmd` (or `cmd /c npm ...`) if PowerShell execution policy blocks `npm.ps1`. MySQL 8.0 CLI is at `C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe`.
