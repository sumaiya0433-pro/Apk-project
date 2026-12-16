# Sumaiya Telecom — Android Shop & Staff ERP

Native Android rewrite (Kotlin, Jetpack Compose, Material 3, Firebase) of the **Sumaiya Telecom** (Suranjana Cinema Gali, Nandigram) shop management platform.

## Core Modules
- **Authentication & Staff RBAC:** Google Sign-In via Jetpack `CredentialManager` with real-time owner vs. staff role resolution (`sumaiya_telecom_staff_links/{email}`).
- **Service & TC Service:** Pickup/Delivery and Submit/Collect repair tickets, due collection & Cashbook adjustment sync, 3×3 Canvas Pattern Lock, stock spare add-ins, WhatsApp/SMS notifications, and native PDF job slips.
- **Khata (Customer & Supplier):** `GAVE` / `GOT` / `RETURN` ledger entries, oldest-first settlement badges, stock item linking, WhatsApp reminders, and PDF statement export.
- **Stock & Cashbook:** Low-stock alerts, combo catalog sync, duplicate merge, opening/closing balance cash & UPI tracking, date-range PDF reports, and Owner PBKDF2 PIN lock protection.
- **Phone Deals, Orders, Notes, Staff & Finance:** Old/New IMEI phone billing, order status pipeline, staff attendance calendar & salary payouts, and owner Loans/Investments/Expenses.
- **Sumaiya Shop Copilot:** Built with Firebase AI Logic (`Firebase.ai`) and App Check to summarize live shop data and draft customer messages.
