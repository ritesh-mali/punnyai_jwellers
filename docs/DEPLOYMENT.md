# Deployment & Go-Live Checklist — PUNNYAI JEWELERS

## 1. Environment Variables
Set all secrets in your host environment (never commit `.env`):
- `APP_ENV=production`
- `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `DB_SSL_MODE=REQUIRED`
- `JWT_SECRET` (cryptographically random, >= 64 chars)
- `CORS_ALLOWED_ORIGINS` (exact production storefront domain, HTTPS)
- `SEED_DEMO_DATA=false` for production launch

## 2. Enabling Live External Services
- **Razorpay:** Set `RAZORPAY_MODE=test` (then `live`), `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, and `RAZORPAY_WEBHOOK_SECRET`. Configure webhook URL `https://<api-domain>/api/v1/webhooks/razorpay` for `payment.captured`, `order.paid`, and `payment.failed`.
- **Shiprocket:** Create a dedicated API user in Shiprocket Panel → Settings → API. Set `SHIPROCKET_MODE=live`, `SHIPROCKET_EMAIL`, `SHIPROCKET_PASSWORD`, `SHIPROCKET_PICKUP_LOCATION`, and `SHIPROCKET_WEBHOOK_TOKEN`. Point webhook to `https://<api-domain>/api/v1/webhooks/shiprocket`.
- **WhatsApp Cloud API:** Set `WHATSAPP_PHONE_NUMBER_ID` and `WHATSAPP_ACCESS_TOKEN`.
- **SMTP:** Set `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_FROM_EMAIL`.

## 3. Store & Legal Setup Before Launch
1. Open `/admin` → **Settings** and enter verified store name, GSTIN, address, phone, support email, shipping threshold, flat fee, and pickup pincode.
2. Open `/admin` → **Silver Rates** and publish the real daily 999 silver rate per gram.
3. Click **Remove All DEMO Products** in Admin Dashboard once real catalog SKUs and verified photography/GLB models are uploaded.
4. Review `/privacy`, `/terms`, `/shipping`, and `/returns` pages with legal counsel.
5. Verify HTTPS, automated MySQL backups, and log monitoring.
