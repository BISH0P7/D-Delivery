# D Delivery

**A cash-first delivery platform for Harare, Zimbabwe.**

D Delivery is an Android application for coordinating local deliveries between customers, drivers and operations staff. The project is built with Kotlin and Jetpack Compose. Customer, driver and operations access requires an authenticated account; there is no guest or offline sign-in mode. Room currently provides the app's local persistence layer, while Supabase Authentication handles account sign-in.

> **Project status:** Active development. The current application is a functional development foundation, not a claim of production certification. Review the deployment and security requirements below before serving real customers or processing real deliveries.

## Product direction

D Delivery is designed around a straightforward delivery journey:

1. A customer creates a delivery request and receives a route-based quote.
2. An approved driver can receive and accept available work.
3. Collection and delivery progress is recorded through controlled delivery states.
4. A recipient verifies handover using a one-time delivery code.
5. Operations staff review driver applications, settlements, disputes and operational settings.

The first release is cash-only. Digital payment processing is not represented as available.

## Main capabilities

### Customer
- Create delivery bookings and request route quotes.
- Select delivery categories and provide collection and recipient details.
- Follow delivery status and view booking history.
- Rate completed deliveries and raise disputes.

### Driver
- Submit a driver application and supporting documents.
- Manage availability and review delivery offers.
- Update delivery progress through permitted state transitions.
- Complete handovers using the verification process.
- Review settlement and ledger information.

### Operations and verification
- Review driver applications and vehicle-change requests.
- Review settlement submissions and audited ledger adjustments.
- Manage pricing configuration and operational disputes.
- Verify collection tokens and record verification outcomes.

Access to privileged operations must be configured and reviewed before production deployment. A UI role selector is not a substitute for server-enforced authorization.

## Authentication

The sign-in screen offers three explicit methods:

- **Google** — OAuth sign-in through the configured Supabase Auth project.
- **Email** — email and password sign-in, account creation and password recovery.
- **SMS** — phone-number verification using a one-time code.

Authentication methods only work when the corresponding provider is enabled and correctly configured in Supabase. SMS delivery may require a supported SMS provider and billing configuration. Google OAuth requires a correctly configured Google OAuth client and Supabase redirect URL.

The application must never contain a Supabase service-role key. Use only the publishable/anon client key and enforce authorization with appropriate backend policies.

## Technology

- **Android language:** Kotlin
- **Android UI:** Jetpack Compose and Material 3
- **Backend language:** Rust (Axum and Tokio) for performance-sensitive API and business services
- **Architecture:** ViewModel-driven UI with repository and domain layers
- **Persistence:** Room (local application data layer; not a guest/offline access mode)
- **Authentication:** Supabase Auth
- **Networking:** Retrofit and OkHttp
- **Async work:** Kotlin Coroutines and Flow
- **Build:** Gradle Kotlin DSL and version catalog
- **Tests:** JUnit, Robolectric and AndroidX Compose testing

## Project structure

```text
.
├── backend/
│   └── api/                       # Rust API foundation (Axum)
├── Cargo.toml                    # Rust workspace
├── app/
│   └── src/
│       ├── main/
│       │   ├── java/com/example/
│       │   │   ├── data/
│       │   │   │   ├── db/             # Room entities, DAO and database
│       │   │   │   ├── repository/     # Application data operations
│       │   │   │   └── supabase/       # Supabase authentication client
│       │   │   ├── domain/             # Models, rules, routes and utilities
│       │   │   ├── ui/
│       │   │   │   ├── components/     # Shared Compose components
│       │   │   │   ├── screens/        # Customer, driver, admin and auth UI
│       │   │   │   └── theme/          # Colour, typography and theme
│       │   │   └── MainActivity.kt
│       │   └── test/                   # Unit and UI-related tests
│       └── build.gradle.kts
├── gradle/
│   └── libs.versions.toml
├── .env.example
├── build.gradle.kts
└── settings.gradle.kts
```

## Requirements

- Android Studio with a compatible Android Gradle Plugin and JDK.
- Android SDK matching the project's configured compile SDK.
- A configured Supabase project for hosted authentication.
- Google OAuth and/or an SMS provider configured in Supabase if those methods are required.

## Configuration

1. Copy `.env.example` to `.env` in the project root.
2. Set the Supabase project URL and publishable/anon key:

   ```properties
   SUPABASE_URL=https://YOUR_PROJECT_REF.supabase.co
   SUPABASE_ANON_KEY=YOUR_PUBLISHABLE_OR_ANON_KEY
   ```

3. Configure Google and phone authentication providers in the Supabase dashboard.
4. For Google OAuth, configure the Android OAuth client and the Supabase Auth callback URL. Ensure the app's configured redirect handling matches the OAuth client setup.
5. Keep `.env`, service-role keys, signing credentials and other secrets out of Git.

The example file contains placeholders only. Do not replace them with real credentials in a committed change.

## Rust API foundation

The repository includes an initial Rust API service under `backend/api`:

- `GET /health` provides a basic process health response.
- `POST /v1/pricing/estimate` calculates an indicative USD delivery fee using integer cents and server-side environment configuration.
- Requests are bounded to a distance range and arithmetic uses checked integer operations.

Run it from the repository root after installing stable Rust:

```bash
DDELIVERY_BASE_FEE_CENTS=250 DDELIVERY_PER_KM_CENTS=100 DDELIVERY_MINIMUM_FEE_CENTS=300 cargo run -p ddelivery-api
```

The pricing values above are local development examples, not approved business rates. Configure real rates through deployment secrets/environment settings. This starter API is not yet connected to the Android client or Supabase, and the pricing route does not yet enforce user authentication, booking authorization, rate limiting or production-grade operational controls. Do not expose it as a production booking or financial authority until those controls and server-side Supabase authorization are implemented and tested.

## Continuous integration

GitHub Actions runs the Android unit-test suite and builds the debug APK on pushes to `main`, pull requests targeting `main`, and manual dispatch. A separate Rust workflow formats, tests and checks the API when backend files change. The Android workflow uploads the APK as a build artifact when both Android checks pass. See [Android CI](.github/workflows/android-ci.yml) and [Rust CI](.github/workflows/rust-ci.yml).

## Build and test

From the repository root:

### macOS / Linux

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

### Windows

```bat
gradlew.bat testDebugUnitTest
gradlew.bat assembleDebug
```

The debug APK is normally generated under:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Run the tests after changes to authentication, booking rules, delivery state transitions, driver settlement or verification logic. A successful local build does not by itself prove that live OAuth, SMS delivery, maps or production backend authorization are correctly configured.

## Design principles

- Keep the first screen focused on the next decision, not implementation details.
- Use clear labels and predictable navigation.
- Prefer consistent rounded controls, restrained colour and readable typography.
- Avoid decorative dashboards, fabricated activity and placeholder business data.
- Show loading, empty, error and success states honestly.
- Keep customer, driver and operations workflows distinct.

## Security posture and API keys

The Android client is an untrusted device. It may contain only public client configuration such as the Supabase publishable/anon key and project URL. Those values can be extracted from an APK and must never be treated as secrets. A Supabase service-role/secret key, database password, signing key, private OAuth secret or privileged provider credential must never be placed in Android resources, BuildConfig, source control, or the APK.

The current Supabase Auth client reads `SUPABASE_URL` and `SUPABASE_ANON_KEY` from build configuration. The anon/publishable key is intentionally public; its safety depends on strict Supabase Row Level Security and server-side authorization. The repository scan found no tracked `.env`, Google service-account JSON, keystore, PEM/private-key or obvious service-role-key file paths. Text searches of the default branch also returned no matches for `service_role`, `SUPABASE_SERVICE_ROLE`, `AIza` or `ghp_`. These checks do not prove that Git history, GitHub Actions secrets, deployment settings or external dashboards contain no exposed credentials. Rotate any credential that was ever committed or shared publicly.

The Android client now encrypts Supabase session values with an AES-GCM key held by Android Keystore, migrates the previous local session store on first load, and disables Android automatic backup. Local OTP preview has been removed, and customer navigation no longer exposes staff or shop-verification workspaces. Those workspaces remain disabled until trusted server-side role authorization is implemented.

**Security audit status:** a source-level review identified critical architecture gaps: privileged operations and delivery records still rely on a local Room repository, and the Rust pricing API currently has no authenticated caller identity, rate limiting or Supabase authorization. Hiding privileged screens is only a temporary client-side safety measure, not an authorization boundary. Do not use the current build for real identity documents, customer records, cash settlement or production deliveries until backend authorization and data isolation are implemented and independently tested.

## Security and production readiness

Before a public launch:

- Enforce customer, driver and administrator permissions in trusted backend code and database policies. Never rely on client-side role selection as an authorization boundary.
- Review Supabase Row Level Security policies and ensure users cannot read or modify another user's private records.
- Protect driver identity documents and evidence uploads with private storage, scoped access and retention rules.
- Add rate limits and abuse controls to OTP, authentication, booking and verification endpoints.
- Ensure delivery verification tokens are unpredictable, short-lived, single-use and checked atomically by trusted code.
- Make financial ledger writes idempotent and auditable; do not trust client-calculated balances.
- Review location permission, background tracking, consent and data-retention behaviour.
- Test online service failures, authentication expiry, retry handling, device loss and backup/restore.
- Complete privacy, terms, operational, incident-response and customer-support documentation.
- Perform security testing and a production build review before launch.

## Contributing

1. Create a feature branch.
2. Keep changes scoped and preserve existing business rules.
3. Add or update tests for behavioural changes.
4. Run `testDebugUnitTest` and `assembleDebug`.
5. Open a pull request describing the change, test evidence and any configuration requirements.

## License

No license file is currently included. Until a license is added, the repository should not be treated as granting general permission to redistribute or reuse the code.

---

**D Delivery** — Local deliveries, handled with care.
