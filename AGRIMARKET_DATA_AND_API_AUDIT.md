# AgriMarket Intelligence AI 2.0 — Dataset, API & Database Audit

**Audit Date:** 2026-12-23  
**Note:** No secret keys, tokens, database IDs, or credentials are printed in this report.

---

## 1. Datasets & Data Sources Audit

| Dataset / Source | File / Endpoint | Type | Rows / Size | Columns / Schema | Date Range | District / Crop Coverage | Missing Values / Duplicates / Quality Notes |
|---|---|---|---|---|---|---|---|
| **Baseline Reference Series** | `data/AgriReferenceData.kt` (`buildFiveYearSeries`) | **Synthetic / Deterministic Formula** (`REFERENCE_5Y_SERIES`) | ~1,826 rows per (district, mandi, crop) pair (generated on the fly; ~1.25M possible pair-days if materialized) | 12 fields (`date`, `state`, `district`, `market`, `crop`, `minPrice`, `maxPrice`, `modalPrice`, `arrivalsTonnes`, `rainfallMm`, `tempC`, `source`) | Rolling `today − 1825d` to `today` | **22 districts** (12 AP, 10 TG), **49 mandis** (27 AP, 22 TG), **14 commodities** | 0 missing, 0 duplicates (synthetic sine/cosine + drift + 3 hardcoded shock rules for Tomato, Onion, Dry Chilli). **NOT official mandi data.** |
| **GoI MSP Reference Table** | `data/AgriIntelligenceExtras.kt` (`MspReference`) | Static Reference (Hardcoded) | 8 rows | `cropName`, `mspPerQuintal`, `seasonLabel`, `sourceNote` | Indicative 2025–26/2026–27 | 8 of 14 commodities (Paddy, Maize, Cotton, Red Gram, Bengal Gram, Groundnut, Black Gram, Green Gram) | Explicitly labeled *"Indicative — verify latest rate at cacp.dacnet.nic.in"* |
| **Open-Meteo Live Forecast** | `data/OpenMeteoService.kt` (`GET v1/forecast`) | **Real Official External API** (no key required) | Current + 7 daily rows per call | `tempMax`, `tempMin`, `rainMm`, current temp/humidity/precip/wind | Today + 7 days | Any selected AP/TG district lat/lon (22 districts) | Real external data; falls back cleanly to UI error state when offline |
| **Open-Meteo 5Y Archive** | `data/OpenMeteoService.kt` (`GET v1/archive`) | **Real Official External API** (no key required) | ~1,824 daily rows per district | `date`, `tempMeanC`, `rainMm` | `today − 1825d` to `today − 2d` | Any selected AP/TG district lat/lon | Real historical weather; cached in memory (`archiveCache`), falls back to synthetic seasonal weather when offline |
| **data.gov.in AGMARKNET** | `data/DataGovService.kt` (`resource/9ef84268-d588-465a-a308-a864a43d0070`) | **Real Official Govt API (Credential-Gated)** | Up to 500–1,000 rows per request | `dateIso`, `state`, `district`, `market`, `commodity`, `variety`, `grade`, `minPrice`, `maxPrice`, `modalPrice` | Current daily feed | Filtered by `state` (AP or TG) | **Blocked out-of-the-box:** `.env` missing (`DATA_GOV_API_KEY` not configured). **Caveat:** Arrival volumes not returned; overlay sets `arrivalsTonnes = crop.baseArrivalsTonnes` (`AgriReferenceData.kt:383`) |
| **data.gov.in KCC Query Logs** | `data/DataGovService.kt` (`resource/cef25fe2-9231-4128-8aec-2c948fedd43f`) | **Real Official Govt API (Credential-Gated)** | Up to 100–500 rows per request | `id`, `state`, `district`, `block`, `crop`, `sector`, `category`, `queryType`, `queryText`, `answer`, `createdOn` | Current year/month with state/unfiltered fallback | Filtered by `state` | **Blocked out-of-the-box:** `.env` missing (`DATA_GOV_API_KEY` not configured). Advisory Q&A only, not prices |
| **User CSV Upload** | `data/AgriIntelligenceExtras.kt` (`CsvImporter`) | User-imported CSV (SAF) | Capped at **15,000 rows / 6 MB** | Flexible alias matching: date, state, district, market, commodity, variety, grade, min, max, modal | User-defined (`2000–2100`) | User-defined | Validates required cols, dates, `0 < modal ≤ 500000`, `min ≤ modal ≤ max`; caches locally in `filesDir/imported_agmarknet.csv`. **Caveat:** overlay substitutes `crop.baseArrivalsTonnes` (`AgriReferenceData.kt:417`) |
| **Excel Upload (`.xlsx`/`.xls`)** | N/A | **NOT IMPLEMENTED** | 0 | N/A | N/A | N/A | Only CSV (`OpenDocument`) is supported |
| **Uploaded Reference PDFs** | `public/assets/aistudio/` | Static attachment files | 3 files (630 KB total) | PDF / text | N/A | N/A | Present in workspace assets only; **not ingested or read by app code** |

---

## 2. External & Backend API Endpoints Audit

*(Note: There are **no custom REST backend routes** such as Express/FastAPI endpoints. All endpoints below are outbound client integrations.)*

| Method | Endpoint / Service | Source File | Purpose | Auth Requirement | DB Interaction | Implementation Status |
|---|---|---|---|---|---|---|
| `GET` | `https://api.open-meteo.com/v1/forecast` | `data/OpenMeteoService.kt:40,92` | 7-day weather forecast & current conditions | None | None (in-memory StateFlow) | **Connected (untested)** |
| `GET` | `https://archive-api.open-meteo.com/v1/archive` | `data/OpenMeteoService.kt:52,100` | 5-year daily temperature & rainfall archive | None | In-memory cache (`archiveCache`) | **Connected (untested)** |
| `GET` | `https://api.data.gov.in/resource/cef25fe2-9231-4128-8aec-2c948fedd43f` | `data/DataGovService.kt:57-58` | Kisan Call Centre (KCC) live farmer Q&A logs | `BuildConfig.DATA_GOV_API_KEY` | In-memory cache (`kccCache`) | **Implemented; key missing in `.env`** |
| `GET` | `https://api.data.gov.in/resource/9ef84268-d588-465a-a308-a864a43d0070` | `data/DataGovService.kt:57,59` | AGMARKNET live daily mandi prices | `BuildConfig.DATA_GOV_API_KEY` | In-memory cache (`agmarknetCache`) | **Implemented; key missing in `.env`** |
| `POST` | `https://api.powerbi.com/...` (user-supplied push URL) | `data/PowerBiExporter.kt:353-397` | Push single live tick JSON to Power BI Streaming Dataset | User URL key (strictly HTTPS `api.powerbi.com` allowlist) | Reads active snapshot | **Implemented; requires user push URL** |
| SDK | Firebase AI Logic (`gemini-4-hydrogen`, `gemini-3.5-flash-lite`) | `data/GeminiAiService.kt`, `data/GeminiProToolsService.kt` | Streaming chat, visual intent, executive brief, leaf/soil/produce vision, sell/hold, coach, translator | Firebase App Check | None (context via prompt string) | **Implemented (untested)** |
| SDK | Firebase Auth (`GoogleAuthProvider`) | `ui/auth/AuthScreen.kt` | Google Sign-In via Jetpack `CredentialManager` | Google ID Token | Issues `auth.uid` | **Implemented (untested)** |
| SDK | Firebase Firestore Enterprise | `data/FirestoreRepository.kt` | Real-time CRUD on 8 user-scoped collections | Firebase Auth (`uid == userId`) + App Check | Direct Cloud Firestore | **Implemented; rules tested 5/8** |
| External Intent | `https://pmfby.gov.in`, `https://pmkisan.gov.in`, `https://enam.gov.in`, `https://karshak.ap.gov.in`, `https://marketing.ap.gov.in`, `https://rythubandhu.telangana.gov.in`, `https://agri.telangana.gov.in`, `tel:18001801551` | `ui/screens/SellScreen.kt`, `data/AgriSmartToolsEngine.kt` | Open official farmer portals / helpline dialer | None | None | Link/dialer launch only |

---

## 3. Database Schema & Security Rules Audit (Firestore Enterprise)

Database config: `firebase.json` defines named Firestore Enterprise database (ID stored in `firebase_applet_config.xml`, redacted). Global default-deny rule active at `firestore.rules:6-8`.

| Collection Path | Model Class | In `firestore.rules`? | In `firebase-blueprint.json`? | Tested in `firestore.test.js`? | Notable Constraints |
|---|---|---|---|---|---|
| `/users/{userId}/marketObservations/{id}` | `MarketObservation` | Yes (L145) | Yes | **Yes** | `min ≤ max`, `modal > 0`, strict `sourceType` enum, immutable `createdAt` |
| `/users/{userId}/listings/{id}` | `ProduceListing` | Yes (L162) | Yes | **Yes** | Must create as `'open'`; terminal lock on `'sold'`/`'closed'` |
| `/users/{userId}/soilReports/{id}` | `SoilReport` | Yes (L184) | Yes | **Yes** | `ph ∈ [0,14]`, `ec ∈ [0,50]`, `moisturePct ∈ [0,100]` |
| `/users/{userId}/insuranceDrafts/{id}` | `InsuranceDraft` | Yes (L201) | Yes | **Yes** | `season` enum, `estimatedPremium ≤ sumInsured` |
| `/users/{userId}/alerts/{id}` | `PriceAlert` | Yes (L218) | Yes | **Yes** | `condition ∈ ['ABOVE','BELOW']`, `thresholdPrice > 0` |
| `/users/{userId}/cropCycles/{id}` | `CropCycle` | Yes (L235) | **No (Drift)** | **No (Untested)** | Must create as `'active'`, valid ISO `sowingDate` |
| `/users/{userId}/farmExpenses/{id}` | `FarmExpense` | Yes (L253) | **No (Drift)** | **No (Untested)** | `category` enum, `amount > 0` |
| `/users/{userId}/buyerRequirements/{id}` | `BuyerRequirement` | Yes (L270) | **No (Drift)** | **No (Untested)** | `verificationStatus` enum, `companyName`/`contactRef` lengths |

**Schema/Docs Drift Finding:** `firebase-blueprint.json` and `firestore.test.js` only cover the initial 5 collections and need updating to include `cropCycles`, `farmExpenses`, and `buyerRequirements`.

**Index Audit:** No `firestore.indexes.json` file exists because current queries use simple collection `.snapshots()` listeners without compound `where` + `orderBy` queries.

---

## 4. Gemini AI Audit Checklist
- **Integrated?** Yes, via Firebase AI Logic (`Firebase.ai.generativeModel(...)`) — **no raw REST calls or hardcoded keys**.
- **Models Configured:** `gemini-4-hydrogen` (LOW/MEDIUM thinking) and `gemini-3.5-flash-lite` (MINIMAL thinking + failover).
- **Live API Call Verified in This Audit?** **No** (no emulator/device runtime available during audit; App Check requires Android runtime).
- **Function Calling Implemented?** **No.**
- **Reads Real Database Directly?** Not via tools; `AgriMarketViewModel.buildGroundedContext()` injects active market state, Open-Meteo readings, and user-observation counts into the prompt text.
- **Anti-Hallucination Controls:** System instruction forbids inventing numbers; leaf screening & produce grader enforce `< 70%` confidence uncertainty gates; Soil OCR uses `-1` sentinel for unreadable fields. **Limitation:** Because default prices come from `REFERENCE_5Y_SERIES`, Gemini's grounded numbers are synthetic baseline values unless live/CSV data is loaded.
- **Error Handling:** Timeouts (25s primary / 35s fallback), transient HTTP/quota detection, failover to `gemini-3.5-flash-lite`, `CancellationException` rethrow.
