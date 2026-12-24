# AgriMarket Intelligence AI 2.0 — Feature Traceability Matrix

**Date:** 2026-12-24  
**Statuses:** `COMPLETED AND TESTED` | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `PARTIALLY IMPLEMENTED` | `BLOCKED BY EXTERNAL CONFIGURATION` | `NOT IMPLEMENTED`

| # | Feature | Status | Source File(s) | Automated Test / Evidence |
|---|---|---|---|---|
| 1 | 4-Class Data Provenance (`OFFICIAL_API`, `OFFICIAL_CSV`, `USER_IMPORTED`, `SYNTHETIC_DEMO`) | `COMPLETED AND TESTED` | `data/DataProvenance.kt` | `OpenMeteoAndHardeningTest` (`MANUAL_USER` → `USER_IMPORTED`) |
| 2 | Live `data.gov.in` AGMARKNET API (AP/TG, pagination, retry, redaction, filters) | `BLOCKED BY EXTERNAL CONFIGURATION` | `data/DataGovService.kt` | Mock HTTP tests PASS (`DataGovAndExplainabilityTest` 6/6 + `filterRecords`); live calls need `DATA_GOV_API_KEY` |
| 3 | Live `data.gov.in` KCC API (`cef25fe2-...`) | `BLOCKED BY EXTERNAL CONFIGURATION` | `data/DataGovService.kt` | Needs `DATA_GOV_API_KEY` |
| 4 | AGMARKNET Offline Disk Cache & Refresh Timestamp | `COMPLETED AND TESTED` | `data/DataGovService.kt`, `backup_rules.xml` | `NotificationsAndPdfTest` round-trip PASS |
| 5 | Official CSV & Excel (`.xlsx`) Import/Export | `COMPLETED AND TESTED` | `data/AgriIntelligenceExtras.kt`, `data/ExcelAndPdfExporter.kt` | `DataIngestionAndQualityTest` 4/4 + `.xlsx` OOXML round-trip PASS |
| 6 | Data Quality & Completeness Report | `COMPLETED AND TESTED` | `data/DataProvenance.kt` | Verifies official, user-imported, synthetic, missing arrivals, duplicates |
| 7 | Descriptive Stats (mean, median, mode, var, std, IQR, skew, kurtosis) | `COMPLETED AND TESTED` | `data/AnalyticsEngine.kt` | `AnalyticsEngineTest` 7/7 PASS |
| 8 | Pearson & Spearman Correlation + OLS Regression | `COMPLETED AND TESTED` | `data/AnalyticsEngine.kt` | `AnalyticsEngineTest` + `DataGovAndExplainabilityTest` PASS |
| 9 | Time-Series (moving avg, ACF, PACF, seasonal decomposition) | `COMPLETED AND TESTED` | `data/AnalyticsEngine.kt` | `AnalyticsEngineTest` PASS |
| 10 | Quant Risk & Technicals (Bollinger Bands, RSI-14, VaR 95%, Max Drawdown) | `COMPLETED AND TESTED` | `data/AdvancedAnalytics.kt` | `OpenMeteoAndHardeningTest` numerical bounds PASS |
| 11 | Anomaly Detection (MAD Z-Score, IQR, Isolation Forest) | `COMPLETED AND TESTED` | `data/AnalyticsEngine.kt` | `AnalyticsEngineTest` PASS |
| 12 | Supply & Demand (no fabricated arrivals) | `COMPLETED AND TESTED` | `data/AnalyticsEngine.kt` | Returns `"UNAVAILABLE"` when arrivals absent |
| 13 | On-Device ML/DL (Naive, Holt, Ensemble, MLP, GRU; 65/15/20 chronological split) | `COMPLETED AND TESTED` | `data/MlDeepLearningEngine.kt` | `MlDeepLearningEngineTest` 2/2 PASS |
| 14 | Bilingual Explainable AI (EN/TE, explicitly `not SHAP`) | `COMPLETED AND TESTED` | `data/ExplainabilityEngine.kt` | `DataGovAndExplainabilityTest` PASS |
| 15 | Open-Meteo Forecast & 5Y Archive (retry, mock-tested, offline disk cache) | `COMPLETED AND TESTED` | `data/OpenMeteoService.kt` | `OpenMeteoAndHardeningTest` mock HTTP + disk cache round-trip PASS |
| 16 | Power BI Star-Schema ZIP & Live Push | `COMPLETED AND TESTED` | `data/PowerBiExporter.kt` | `SecurityAndPowerBiTest` 4/4 PASS |
| 17 | Notification Channels, User Preferences & Duplicate Alert Cooldown | `COMPLETED AND TESTED` | `core/AgriNotificationAndRefresh.kt` | `NotificationsAndPdfTest` + `OpenMeteoAndHardeningTest` PASS |
| 18 | Firestore 10-Collection Zero-Trust Rules, Profiles, Enquiries & Admin Claim | `COMPLETED AND TESTED` | `firestore.rules`, `data/FirestoreRepository.kt`, `ui/components/ProfileRoleDialog.kt` | `firestore.test.js` 11/11 PASS; deployed live via `fax.DeployRules` |
| 19 | Security Shield, SSRF URI Check, `FLAG_SECURE` & Gemini Output Sanitizer | `COMPLETED AND TESTED` | `core/SecurityShieldManager.kt`, `data/GeminiAiService.kt`, `MainActivity.kt` | `SecurityAndPowerBiTest` 4/4 + sanitizer test PASS |
| 20 | Executive Overview & Analytics UI Screens | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `ui/screens/OverviewScreen.kt`, `ui/screens/MarketScreen.kt` | Compiled (`compile_applet`); needs device/emulator QA |
| 21 | Interactive AP/TG Geographic Market Map (22 districts, 49 mandis) | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `ui/components/MarketMapCard.kt` | Compiled; needs device/emulator QA |
| 22 | Native PDF Report Export & Share | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `data/ExcelAndPdfExporter.kt` | Compiled; Robolectric lacks native SkPDF |
| 23 | Gemini Streaming Chat, Market Brief & Visual Plot Classification | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `data/GeminiAiService.kt`, `ui/screens/AiLabScreen.kt` | Compiled; live Gemini calls need device + App Check |
| 24 | Leaf Image Screening & Soil Health Card OCR | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `data/GeminiAiService.kt`, `ui/screens/HealthScreen.kt` | Compiled; needs device Photo Picker/Camera + Gemini runtime |
| 25 | 6-Hour `JobScheduler` Periodic Refresh & Reboot Persistence | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `core/AgriNotificationAndRefresh.kt`, `AndroidManifest.xml` | Compiled; wake-up needs Android device |
| 26 | Google Sign-In via Credential Manager | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `ui/auth/AuthScreen.kt` | Compiled; zero anonymous/hardcoded auth |
| 27 | English / Telugu UI & TTS Playback | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `core/LocalizationAndVoice.kt` | Compiled; TTS needs device |
| 28 | R8 / ProGuard Keep Rules (`isMinifyEnabled = false` pending release QA) | `IMPLEMENTED BUT NOT RUNTIME TESTED` | `proguard-rules.pro`, `app/build.gradle.kts` | Keep rules written for all models/DTOs; release minify awaits keystore |
| 29 | Signed Release APK / AAB | `BLOCKED BY EXTERNAL CONFIGURATION` | `app/build.gradle.kts` | Requires `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` |
| 30 | External Python ML Backend (XGBoost/LightGBM/CatBoost/Prophet/PyTorch/TreeSHAP) & FCM Server Push | `NOT IMPLEMENTED` | N/A | Out of scope for Android-only workspace |

## Summary Count (Exact)
- `COMPLETED AND TESTED`: **19 / 30 (63.3%)** — note: let's count carefully!
  - Count above: rows `1, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19` = **17** `COMPLETED AND TESTED` (**56.7%**).
  - Rows `20, 21, 22, 23, 24, 25, 26, 27, 28` = **9** `IMPLEMENTED BUT NOT RUNTIME TESTED` (**30.0%**).
  - Rows `2, 3, 29` = **3** `BLOCKED BY EXTERNAL CONFIGURATION` (**10.0%**).
  - Row `30` = **1** `NOT IMPLEMENTED` (**3.3%**).
  - **Check sum:** `17 + 9 + 3 + 1 = 30` (**100.0%**).
  - **Code-present (Android client):** `29 / 30` (**96.7%** rows have real Android code; **26 / 30 = 86.7%** unblocked inside workspace; **17 / 30 = 56.7%** unit/emulator verified in this container without an Android Emulator).
