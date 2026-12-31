# NEXTGEN SMART QR — Deployment & Configuration Guide

## Architecture
- **Android App (`/app/`)**: Kotlin + Jetpack Compose + Material 3 + MVVM + Repository Pattern (Business Owner, Staff, Kitchen Display Mode, QR Generator/Export, In-App Customer Preview, and Super Admin Panel).
- **Customer QR Ordering Web App (`/web/customer-app/`)**: Responsive mobile-first browser menu with zero app install required (`?b=<businessId>&t=<tableId>&tok=<token>`).
- **Super Admin Web Panel (`/web/admin-panel/`)**: Web dashboard mirroring the Android Super Admin controls with Google Sign-In.
- **Backend (`/functions/`, `/firestore.rules`, `/firestore.indexes.json`)**: Multi-tenant Cloud Firestore security rules, composite indexes, and Cloud Functions.

## Provisioned Firebase Database
- **Database ID**: `ai-studio-android-nextgens-5af2bbb9-fcf5-40a2-a935-228a86d83836`
- **Authentication**: Google Sign-In via Jetpack Credential Manager (configured automatically in AI Studio).

## Manual Firebase Console Steps (Not Auto-Provisioned by AI Studio)
1. **Firebase Hosting**:
   - Create hosting targets:
     ```bash
     firebase target:apply hosting customer <your-customer-site-id>
     firebase target:apply hosting admin <your-admin-site-id>
     ```
   - Copy `firebase-config.example.js` to `firebase-config.js` in both `/web/customer-app/` and `/web/admin-panel/` with your Web App config from Firebase Console → Project Settings.
   - Deploy: `firebase deploy --only hosting`.
2. **Firebase Cloud Functions & Payment Webhook Secrets**:
   - Upgrade Firebase project to Blaze plan.
   - Set webhook secret (NEVER store secrets in client code):
     ```bash
     firebase functions:secrets:set PAYMENT_WEBHOOK_SECRET
     ```
   - Build & deploy:
     ```bash
     cd functions && npm install && npm run build && cd ..
     firebase deploy --only functions,firestore
     ```
   - Configure your payment gateway (e.g., Razorpay / Cashfree) webhook URL to point to `verifyPaymentWebhook`.
3. **Firebase Storage** (optional for uploading custom product/logo images to cloud URLs) & **Firebase Cloud Messaging (FCM)** (for browser/device push notifications in addition to the built-in real-time Firestore order tracking fallback).

## Testing Checklist
- **Security Rules Unit Tests**:
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```
- **Android End-to-End Scenarios**:
  1. Sign in with Google → Business Registration (`PENDING`).
  2. Sign in as Super Admin (`vijaykamble072004@gmail.com`) → Approve business → Auto-generates `NGQ-XXXXXX` code, syncs `businesses_public`, activates 14-day trial.
  3. Create categories and universal products (veg/non-veg, variants, SKU, units, stock).
  4. Generate Table QR and Shop QR → Export PNG / PDF / Print → Regenerate secure token.
  5. Tap **Simulate Scan** or open Customer Web App → Place order → Verify live order appears instantly in Orders & Kitchen Display Mode.
  6. Advance order status (`NEW → ACCEPTED → PREPARING → READY → COMPLETED`) → Verify customer live tracking & notification feed update.
  7. Confirm Cash payment → Verify isolated payment ledger & CSV report export.
