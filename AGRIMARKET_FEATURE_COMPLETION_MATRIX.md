# AgriMarket Intelligence AI 2.0 — Feature Completion Matrix

**Status Legend:** `COMPLETED AND TESTED` | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `PARTIALLY IMPLEMENTED` | `BLOCKED BY EXTERNAL CONFIGURATION` | `NOT IMPLEMENTED`

| # | Feature / Module | Status | Primary Source File(s) | Verification |
|---|---|---|---|---|
| 1 | Executive Overview Dashboard | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `ui/screens/OverviewScreen.kt`, `ui/AgriMarketViewModel.kt` | Compiled (`compile_applet`); UI needs device/emulator |
| 2 | Live Mandi Price Intelligence (`data.gov.in` AGMARKNET) | `BLOCKED BY EXTERNAL CONFIGURATION` | `data/DataGovService.kt` | Mock HTTP pagination, 429/503 retry, 401 fail-fast, redaction, strict date parsing **tested** (6/6); live calls need `DATA_GOV_API_KEY` |
| 3 | Local AGMARKNET Disk Cache & Refresh Timestamp | `COMPLETED AND TESTED` | `data/DataGovService.kt` (`AgmarknetDiskCache`), `backup_rules.xml`, `data_extraction_rules.xml` | Robolectric save/load round-trip preserves `null` arrivals & `fromCache = true` |
| 4 | Official CSV & Excel (`.xlsx`) Import/Export | `COMPLETED AND TESTED` | `data/AgriIntelligenceExtras.kt`, `data/ExcelAndPdfExporter.kt` | `DataIngestionAndQualityTest` (4/4) + real `.xlsx` export/re-import round-trip (`NotificationsAndPdfTest`) |
| 5 | Native PDF Report Export | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `data/ExcelAndPdfExporter.kt` (`PdfReportExporter`) | Compiled; Robolectric lacks native SkPDF (`IllegalStateException: document is closed!`) — requires Android runtime |
| 6 | Data Quality & Provenance Tracking | `COMPLETED AND TESTED` | `data/DataProvenance.kt`, `data/AgriIntelligenceExtras.kt` | Verified non-fabrication of arrivals & `SYNTHETIC_DEMO` vs `OFFICIAL_API` labelling |
| 7 | Open-Meteo Live & 5-Year Historical Weather | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `data/OpenMeteoService.kt` | Compiled; live HTTP depends on device network |
| 8 | Descriptive Stats, Correlation, OLS, ACF, PACF, Seasonal Decomposition | `COMPLETED AND TESTED` | `data/AnalyticsEngine.kt` | `AnalyticsEngineTest` (7/7) + `DataGovAndExplainabilityTest` |
| 9 | Anomaly Detection (Robust MAD Z-Score, IQR, Isolation Forest) | `COMPLETED AND TESTED` | `data/AnalyticsEngine.kt` | `AnalyticsEngineTest` verified pure-Kotlin Isolation Forest & MAD Z-score |
| 10 | Supply & Demand Analysis (No Fabricated Arrivals) | `COMPLETED AND TESTED` | `data/AnalyticsEngine.kt` | Returns `"UNAVAILABLE"` when arrivals missing |
| 11 | On-Device Forecasting & Deep Learning (Naive, Holt, Ensemble, 3-Layer Adam MLP, GRU) | `COMPLETED AND TESTED` | `data/MlDeepLearningEngine.kt`, `ui/screens/MlDeepLearningView.kt` | `MlDeepLearningEngineTest` (2/2) — chronological 65/15/20 split, no leakage |
| 12 | Server-Side Python ML (XGBoost, LightGBM, CatBoost, Prophet, PyTorch, TreeSHAP) | `NOT IMPLEMENTED` | N/A | Android-only project; no external ML server configured |
| 13 | Bilingual Explainable AI (EN/TE, Not SHAP) | `COMPLETED AND TESTED` | `data/ExplainabilityEngine.kt`, `ui/components/ProfileRoleDialog.kt` | `DataGovAndExplainabilityTest` verified EN/TE output, Naive check, `"not SHAP"`, correlation ≠ causation |
| 14 | Gemini AI Assistant, Visual Plots & Auto-Viz | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `data/GeminiAiService.kt`, `data/ChatChartEngine.kt`, `ui/screens/AiLabScreen.kt` | Compiled with `<user_query>` boundary tags & last refresh metadata; live Gemini calls need signed-in device with App Check |
| 15 | Leaf Disease Screening & Soil Card Scan | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `data/GeminiAiService.kt`, `ui/screens/HealthScreen.kt` | Compiled; preliminary-screening disclaimer present; needs device camera/picker & Gemini runtime |
| 16 | Geographic Market Map (22 AP/TG Districts, 49 Mandis) | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `ui/components/MarketMapCard.kt` | Compiled; visual verification needs device/emulator |
| 17 | Power BI Star-Schema ZIP & Live Push | `COMPLETED AND TESTED` | `data/PowerBiExporter.kt` | `SecurityAndPowerBiTest` (4/4); `.followRedirects(false)` |
| 18 | Alerts, Channels & Runtime `POST_NOTIFICATIONS` | `COMPLETED AND TESTED` | `core/AgriNotificationAndRefresh.kt`, `MainActivity.kt` | Robolectric verified both channels created & Telugu title localization |
| 19 | Periodic Background Refresh (`JobScheduler`) | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `core/AgriNotificationAndRefresh.kt`, `AndroidManifest.xml` | 6h network-constrained periodic job with exponential backoff; uses `JobScheduler` (no `work-runtime-ktx` dep) |
| 20 | Push Notifications via FCM Server | `NOT IMPLEMENTED` | N/A | No FCM server backend in project |
| 21 | Google Sign-In via Credential Manager | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `ui/auth/AuthScreen.kt`, `MainActivity.kt` | Compiled; zero anonymous/hardcoded password auth |
| 22 | Farmer / Buyer Profile, Enquiries & Admin Custom Claim | `COMPLETED AND TESTED` | `data/FirestoreModels.kt`, `data/FirestoreRepository.kt`, `ui/components/ProfileRoleDialog.kt`, `firestore.rules` | Firestore emulator **11/11 PASS**, rules deployed via `fax.DeployRules`; admin claim must be assigned via Admin SDK |
| 23 | Security Shield & SSRF/FLAG_SECURE Hardening | `COMPLETED AND TESTED` | `core/SecurityShieldManager.kt`, `MainActivity.kt` | `SecurityAndPowerBiTest` (4/4); URI-based SSRF check + `FLAG_SECURE` |
| 24 | English / Telugu Localization & TTS | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `core/LocalizationAndVoice.kt` | Compiled; TTS voice playback needs Android device |
| 25 | Release Signed APK / AAB | `BLOCKED BY EXTERNAL CONFIGURATION` | `app/build.gradle.kts` | Debug builds & compiles cleanly; release signing requires external keystore env vars |
