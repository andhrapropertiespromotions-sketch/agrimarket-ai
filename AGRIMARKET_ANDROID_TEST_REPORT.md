# AgriMarket Intelligence AI 2.0 — Android Test Report & Device QA Checklist

**Audit Date:** 2026-12-24  
**Environment:** Cloud Linux container (no Android Emulator or ADB). Robolectric pinned to `@Config(sdk = [36])`.

## 1. Automated Unit & Robolectric Tests
**Command:** `./gradlew :app:testDebugUnitTest --console=plain`  
**Result:** **BUILD SUCCESSFUL — 35/35 PASS** (0 failed, 0 skipped, 0 errors)

| Test Suite | Tests | Passed | Failed |
|---|---:|---:|---:|
| `AnalyticsEngineTest` | 7 | 7 | 0 |
| `DataGovAndExplainabilityTest` | 6 | 6 | 0 |
| `DataIngestionAndQualityTest` | 4 | 4 | 0 |
| `ExampleRobolectricTest` | 1 | 1 | 0 |
| `ExampleUnitTest` | 1 | 1 | 0 |
| `MlDeepLearningEngineTest` | 2 | 2 | 0 |
| `NotificationsAndPdfTest` | 3 | 3 | 0 |
| `OpenMeteoAndHardeningTest` | 7 | 7 | 0 |
| `SecurityAndPowerBiTest` | 4 | 4 | 0 |
| **Total** | **35** | **35** | **0** |

## 2. Firestore Emulator Security Rules Tests
**Command:** `firebase emulators:exec --only firestore "node --test firestore.test.js"`  
**Result:** **PASS — 11/11** (0 failed, 0 undefined-property warnings)

## 3. Build Check
- `compile_applet`: **PASS** (`Build succeeded - the applet is compiled`).
- Non-fatal deprecation warnings noted (`Icons.Rounded.ShowChart`, `Icons.Rounded.VolumeUp`, `centerAlignedTopAppBarColors`).

## 4. Physical Device QA Checklist (`NOT RUNTIME VERIFIED` in this container)
1. Google Sign-In via Credential Manager (AP/TG user account).
2. Dashboard Overview KPIs, crop/district/mandi selectors & Telugu toggle.
3. Live `data.gov.in` AGMARKNET prices (after setting `DATA_GOV_API_KEY`).
4. State, crop, market, and date filters + offline disk cache fallback.
5. Short-term forecast & ML/DL tab (Naive vs Ensemble/MLP/GRU + EN/TE explanation).
6. Analytics charts (Bollinger Bands, RSI-14, VaR, drawdown, ACF/PACF, heatmap).
7. Open-Meteo current, 7-day forecast, 5-year archive & offline cached banner.
8. Gemini AI chat, auto-plots, market brief & Telugu responses (with App Check).
9. Interactive AP/TG geographic map (tap pins across 22 districts / 49 mandis).
10. Runtime `POST_NOTIFICATIONS` prompt, notification channels, preferences & dedup cooldown.
11. `JobScheduler` 6-hour periodic background refresh & reboot persistence.
12. CSV & XLSX import/export (including malformed file handling & empty datasets).
13. Native `PdfDocument` report generation & sharing sheet (requires SkPDF on Android).
14. Camera / Photo Picker leaf screening & Soil Health Card OCR.
15. Profile & Role dialog (Farmer/Buyer profile save, Enquiries status lifecycle, terminal `completed` lock).
16. Airplane-mode offline operation across cached weather & mandi datasets.
17. Accessibility (48dp touch targets, TalkBack labels, font scaling).
