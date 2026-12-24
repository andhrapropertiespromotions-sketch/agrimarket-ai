# AgriMarket Intelligence AI 2.0 — Security Audit

**Audit Date:** 2026-12-24

## 1. Authentication, Secrets & Credential Hygiene
- **Google Sign-In Only:** Jetpack Credential Manager (`GetSignInWithGoogleOption`) + Firebase Auth (`AuthScreen.kt`).
- **Static Scan (`app/src/main`):** **0 matches** for `signInAnonymously`, `signInWithEmailAndPassword`, `.apps.googleusercontent.com`, or hardcoded email/password credentials.
- **API Keys:** `DataGovRepository` uses `BuildConfig.DATA_GOV_API_KEY` from Secrets Gradle Plugin and redacts secrets in error strings (`[REDACTED]`, verified by HTTP `401` test).

## 2. Firestore Zero-Trust Security Rules
- **10/10 Collections Verified & Deployed:** `marketObservations`, `listings`, `soilReports`, `insuranceDrafts`, `alerts`, `cropCycles`, `farmExpenses`, `buyerRequirements`, `profile`, `enquiries`.
- **Emulator Test Run:** `firebase emulators:exec --only firestore "node --test firestore.test.js"` → **11/11 PASS** (0 failed, 0 undefined-property warnings).
- **Rules Strength Preserved:** No deployed rule was weakened. `isAdmin()` uses `request.auth.token.get('admin', false) == true`; users cannot self-promote to `admin` or self-verify accounts; terminal `sold`/`completed` locks enforced.

## 3. Transport, AI & Release Security Hardening
- **SSRF Validation:** `SecurityShieldManager.kt` strict `URI` check (`SecurityAndPowerBiTest` **4/4 PASS**).
- **Redirect Protection:** `.followRedirects(false)` enforced on `DataGovRepository`, `OpenMeteoRepository`, and `PowerBiExporter`.
- **AI Prompt & Output Hygiene:** `<user_query>` boundary tags + newly added `GeminiAiService.sanitizeAdvisoryOutput()` stripping `<script>`/`<iframe>`/`<object>`/`<embed>` tags and ensuring advisory disclaimers.
- **Backup Exclusions:** `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` exclude all app-private files (`imported_agmarknet.csv`, AGMARKNET caches, Open-Meteo caches) and shared preferences from cloud backup/device transfer.
- **R8 / ProGuard Rules (`app/proguard-rules.pro`):** Replaced empty template with explicit keep rules for all 10 Firestore models, Moshi/Retrofit Open-Meteo DTOs, Firebase AI/AppCheck, Credential Manager, and `AgriBackgroundRefreshJobService`. `isMinifyEnabled` stays `false` until release signing keystore and device QA confirm zero reflection regressions.
- **Screen Shield:** `FLAG_SECURE` toggle wired in `MainActivity.kt`.
- **Manifest Permissions:** Least-privilege (`INTERNET`, `POST_NOTIFICATIONS` runtime API 33+, `RECEIVE_BOOT_COMPLETED`, `BIND_JOB_SERVICE` non-exported). No broad storage permissions.

## 4. Residual Risks & External Actions
- Provision `{ admin: true }` custom claims server-side via Firebase Admin SDK only for trusted moderators.
- Test release R8/ProGuard build on real hardware once `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` are supplied.
- Crash reporting (e.g., Firebase Crashlytics) is **not** bundled in this project (`NOT IMPLEMENTED`); readable stack trace attributes are prepared in `proguard-rules.pro`.
