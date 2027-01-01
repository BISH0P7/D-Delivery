# D Delivery Security Review

**Review type:** Source-level security review of the default branch  
**Review date:** 2027-01-01  
**Scope:** Android Kotlin/Compose client, Room persistence, Supabase Auth integration, Rust Axum API, repository workflows  
**Status:** In progress — not a penetration test or production security certification

## Executive summary

The repository contains no obvious committed service-role key or private credential file in the current default-branch tree. The tracked environment file is .env.example and contains placeholders. The Android app intentionally embeds the Supabase publishable/anon key through BuildConfig; this key is public by design and is not a secret. Security must be enforced by Supabase Row Level Security and trusted backend authorization.

The most important risk is architectural: delivery, verification, admin and financial operations are still implemented against a local Room database. Local role checks cannot protect real customer or financial data from a modified client. The Rust API currently exposes only a basic health endpoint and a public pricing estimate endpoint; it is not yet an authenticated business backend.

Do not use this build for real identity documents, customer data, payment settlement or production delivery operations until the critical server-side controls below are implemented and tested.

## Findings

### Critical — privileged operations are not server-authorized

**Evidence**
- app/src/main/java/com/example/ui/DDeliveryViewModel.kt
- app/src/main/java/com/example/data/repository/DDeliveryRepository.kt
- app/src/main/java/com/example/MainActivity.kt

The app previously allowed a client to select ADMIN and VERIFY workspaces and initialized its admin role as SUPER_ADMIN. Repository admin methods accept an admin ID and role from the caller and record them in local audit rows; they do not validate a server-issued staff claim. The local Room repository is not an authorization boundary.

**Mitigation committed**
- Customer navigation no longer advertises admin or shop-verification workspaces.
- The mode switcher exposes only customer and driver workspaces.
- The ViewModel rejects ADMIN and VERIFY workspace switches.
- Stored ADMIN/VERIFY modes are reset to CUSTOMER on startup.
- Client-selected admin role changes are ignored.

**Remaining work**
Implement staff and shopkeeper identities in Supabase, enforce permissions in PostgreSQL RLS and trusted RPC/Edge Function or Rust API handlers, and derive actor IDs/roles from verified access tokens. Never trust a client-supplied role or actor ID.

### High — cancellation and delivery transition actor checks

**Evidence**
- app/src/main/java/com/example/data/repository/DDeliveryRepository.kt

The local cancellation method previously accepted an actor role string and used the value ADMIN to bypass post-collection cancellation restrictions without proving administrator identity. Delivery status advancement also allowed non-DRIVER role values to bypass the assigned-driver check.

**Mitigation committed**
- Customer cancellation now checks that the delivery belongs to the customer account.
- Driver cancellation now checks that the driver is assigned to the delivery.
- Client-supplied ADMIN cancellation is rejected pending server authorization.
- Status advancement now requires the DRIVER actor type and matching assigned driver ID.

These checks reduce accidental local misuse. They do not replace server authorization.

### High — session tokens were stored in ordinary preferences

**Evidence**
- app/src/main/java/com/example/data/supabase/SupabaseAuthService.kt

Supabase access and refresh tokens were previously stored as plaintext SharedPreferences values.

**Mitigation committed**
- Added EncryptedSessionStore, using AES-GCM with an AES key held by Android Keystore.
- Added one-time migration from the previous plaintext session preference file, followed by clearing the old file.
- Session restoration now requires a matching, non-expired encrypted Supabase session; stale local account IDs are cleared.

**Remaining work**
- Add refresh-token rotation and revocation handling.
- Test Keystore invalidation, reinstall, device migration and logout behaviour on supported Android versions.
- Consider requiring fresh authentication for sensitive operations.

### High — local OTP was presented as phone verification

**Evidence**
- app/src/main/java/com/example/ui/DDeliveryViewModel.kt
- app/src/main/java/com/example/data/repository/DDeliveryRepository.kt
- app/src/main/java/com/example/ui/screens/CustomerScreen.kt

A local OTP test path generated a code on-device and displayed it in the UI. It could not establish control of a phone number and must not be treated as identity proof.

**Mitigation committed**
- Removed the local OTP preview and profile UI.
- Phone verification is directed to the Supabase-authenticated SMS flow.

**Remaining work**
Configure SMS provider-side rate limits, abuse prevention and phone-number lifecycle checks in Supabase.

### High — collection verification lacks trusted verifier identity

**Evidence**
- app/src/main/java/com/example/data/repository/DDeliveryRepository.kt
- app/src/main/java/com/example/ui/DDeliveryViewModel.kt

The local verification operation accepts a token and free-form location text without authenticating a shopkeeper account or proving that the verifier is authorized for the pickup location. Invalid-token attempts are not globally rate-limited. Local failed-attempt counters can be modified with the local database.

**Required fix**
Move token verification to a trusted server transaction. Authenticate the shopkeeper, validate their approved pickup location and role, bind the token to booking and assigned driver, expire it, rate-limit by account/device/IP, and atomically consume it exactly once. Record tamper-resistant audit events. Do not release parcels based on client-only verification.

### High — recipient OTP controls need server enforcement and expiry

**Evidence**
- app/src/main/java/com/example/data/db/Entities.kt
- app/src/main/java/com/example/data/repository/DDeliveryRepository.kt

The delivery entity stores a recipient OTP hash and an attempt counter, but no OTP expiry timestamp is represented in the delivery record. The local limit of five attempts is not enforceable against a modified client or database.

**Required fix**
Generate the recipient code on a trusted backend, store a keyed hash, set a short expiry, enforce a strict attempt limit and resend cooldown server-side, and consume the code atomically with completion. Never trust a client-provided completion flag.

### High — customer and driver records are local and not tenant-isolated

**Evidence**
- app/src/main/java/com/example/data/db/DDeliveryDao.kt
- app/src/main/java/com/example/data/repository/DDeliveryRepository.kt

Several DAO flows expose all local accounts, deliveries, documents, settlements, ledger entries, disputes and administrative actions. This is a single-device prototype data model, not a multi-user backend access-control model.

**Required fix**
Create Supabase tables with explicit ownership and tenant relationships. Enable RLS on every exposed table. Test cross-account and cross-role access with real JWTs. Keep identity documents in private storage with signed, short-lived access URLs and strict retention rules.

### High — Rust API is not production-protected

**Evidence**
- backend/api/src/main.rs

The current Rust API has no JWT validation, Supabase integration, request rate limiting, audit trail, or role/ownership checks. Its pricing endpoint is public and uses deployment environment values.

**Required fix**
Before adding booking or user data endpoints, validate Supabase JWTs, enforce role and resource ownership server-side, add rate limits and request-size limits, redact logs, use managed secrets, and add integration tests for unauthorized access and abuse. Keep service-role and database credentials on the server only.

### Medium — automatic Android backup could expose sensitive app data

**Evidence**
- app/src/main/AndroidManifest.xml

Automatic backup was enabled without explicit exclusions.

**Mitigation committed**
- Disabled Android automatic backup for this app. This reduces backup exposure but means local-only data may not be restored automatically after reinstall or device replacement. A secure, user-controlled backup design is still required if local data portability is desired.

### Medium — secret scanning

**Evidence**
- Current default-branch tree contains .env.example only; no obvious tracked .env, Google service-account JSON, keystore, PEM/private-key or credential file paths were found.
- Text searches for service_role, SUPABASE_SERVICE_ROLE, AIza and ghp_ returned no indexed matches.
- Added .github/workflows/secret-scan.yml using Gitleaks to scan full Git history on pushes and pull requests.

**Caveat**
A clean source scan cannot prove that no secret exists in GitHub Actions secrets, deployment settings, Supabase dashboards, external services or unindexed historical objects. Rotate any credential that was ever committed or shared publicly.

## API key handling

- SUPABASE_URL and SUPABASE_ANON_KEY are public client configuration. The anon/publishable key can be extracted from the APK and must be safe to expose.
- Never put a Supabase service-role/secret key, database password, signing key, private OAuth client secret or privileged provider credential in Android code, BuildConfig, resources or the APK.
- Store privileged credentials only in server-side secret management or protected deployment environment variables.
- RLS must be enabled and tested before any client uses the anon/publishable key to access user data.

## Verification status

- Source-level review completed for the files listed above.
- Gitleaks workflow was added; the first run passed. Follow-up runs after later commits are pending.
- GitHub Actions Android builds have previously failed before Gradle execution because the Android SDK manager could not find platforms;android-37. The workflow was updated to request the preview SDK channel; a successful Android build has not yet been confirmed.
- No dynamic penetration test or independent Daybreak/Codex Security scan was completed in this review.

## Release gate

Do not launch production until:
1. All privileged operations move behind verified server-side authorization.
2. Supabase RLS and storage policies pass cross-user access tests.
3. Collection and recipient verification are atomic, expiring, rate-limited server operations.
4. Ledger and settlement writes are idempotent, auditable and server-authoritative.
5. The Rust API validates JWTs and enforces resource ownership and rate limits.
6. Secret scanning and dependency scanning are green.
7. Android and Rust CI are green and security tests cover authorization failures.
8. A qualified independent security review is completed.
