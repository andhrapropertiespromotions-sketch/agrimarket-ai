# APMARKFED Procurement Intelligence Module — Implementation Report

**Application:** AgriMarket AI (`com.aistudio.agrimarket.apxkrn`)  
**Scope:** Native Android (Kotlin + Jetpack Compose + Material 3) only — existing website, Firebase setup, and Home/Market/AI Lab/Health/Sell tabs preserved.

---

## 1. Datasets Verified & Deduplicated
Copied into `app/src/main/assets/procurement/` for offline/unconfigured-backend fallback:

| File | Raw Rows | Notes |
| --- | ---: | --- |
| `seasonwise_procurement.csv` | 97 | 12 columns (6 trailing empty commas stripped safely). |
| `seasonwise_procurement_alt.csv` | 97 | 6 columns; **100% duplicate** of `seasonwise_procurement.csv`. |
| `rbk_wise_farmer_data.csv` | 2,170 | 7 columns (`"Season "` trailing header space handled; 3 blank `Mandal` rows normalized to `UNSPECIFIED`; 57 rows share `(District, Mandal, RBK, Season)` with distinct qty/farmer/amount lots and are preserved). |

### Exact Verified Ground-Truth Totals
- **Season-wise (after deduplicating `97 + 97 → 97` unique rows; `97` duplicates removed):**
  - Total Quantity: **7,427,084.90 MTs**
  - Farmer-Commodity Participations (sum of rows, not deduplicated individual farmers): **179,862**
  - Total Amount: **₹16,665,811,336.75**
  - Coverage: **17 districts**, **13 commodities**, **6 seasons** (`Kharif-2020`, `Kharif-2021`, `Kharif-2022`, `Rabi 2019-20`, `Rabi 2020-21`, `Rabi 2021-22`)
- **RBK-wise (separate reporting cut — never added to Season-wise totals):**
  - Total Records: **2,170** unique rows (`3` blank mandals normalized to `UNSPECIFIED`)
  - Total Quantity: **2,304,141.55 MTs**
  - Farmer-RBK Participations (sum of rows): **54,569**
  - Total Amount: **₹4,503,635,782.50**
  - Coverage: **12 districts**, **290 mandals**, **1,886 unique `(District, Mandal, RBK)` keys**, **3 seasons** (`Kharif-2020`, `Rabi 2019-20`, `Rabi 2020-21`)

---

## 2. Backend API Integration
Implemented Retrofit/Moshi contract in `ProcurementApiService` matching all 7 shared backend endpoints:
- `GET api/procurement/overview`
- `GET api/procurement/seasonal`
- `GET api/procurement/districts` (`commodity`, `seasonGroup`)
- `GET api/procurement/rbks` (`district`, `mandal`, `search`, `sort`, `page`, `pageSize`)
- `GET api/procurement/mandals` (`district`)
- `GET api/procurement/commodities`
- `GET api/procurement/reports`

**Backend Status:** This workspace contains only the Android project (no REST server). `PROCUREMENT_API_BASE_URL` is declared as a placeholder in `.env.example` (no hardcoded URLs or keys). Until a shared backend URL is configured, the app transparently displays **`Official APMARKFED CSV (Bundled)`** and supports retry/offline disk caching when a backend URL is supplied.

---

## 3. Navigation & Native Compose Screens
Accessible via the TopAppBar menu (`APMARKFED PROCUREMENT`, `testTag("nav_procurement")`) on phones and the `NavigationRail` on wide screens (`testTag("rail_apmarkfed_procurement")`), with `BackHandler` returning cleanly to tabs:
- **A. Dashboard:** KPI tiles, separate RBK coverage card, Kharif vs Rabi Canvas donut chart, top 5 districts & commodities, freshness/source badge, aggregation disclaimer.
- **B. Season-wise:** Kharif/Rabi/All filter chips, seasonal bar chart, commodity comparison, per-season cards.
- **C. District-wise:** Commodity & season filters, ranked bar chart, district cards with share %, RBK/crop counts.
- **D. RBK-wise:** Live search, district & mandal filters, sorting (`QTY_DESC`, `FARMERS_DESC`, `AMOUNT_DESC`, `NAME_ASC`), lazy pagination (`30` per page with **Load more**).
- **E. Mandal-wise:** District selector, top mandals bar chart, RBK distribution & farmer participation cards.
- **F. Commodity Analysis:** Stacked Kharif vs Rabi horizontal distribution bars and per-crop analytics cards.
- **G. Procurement Reports:** Data provenance summary, PDF summary export (`PdfDocument`), aggregate text share intent, and admin-claim-gated CSV export & import (zero farmer PII).

---

## 4. Files Added & Modified
### New Files
- `app/src/main/assets/procurement/seasonwise_procurement.csv`
- `app/src/main/assets/procurement/seasonwise_procurement_alt.csv`
- `app/src/main/assets/procurement/rbk_wise_farmer_data.csv`
- `app/src/main/java/com/example/data/procurement/ProcurementModels.kt`
- `app/src/main/java/com/example/data/procurement/ProcurementCsvParser.kt`
- `app/src/main/java/com/example/data/procurement/ProcurementApiAndCache.kt`
- `app/src/main/java/com/example/ui/procurement/ProcurementViewModel.kt`
- `app/src/main/java/com/example/ui/procurement/ProcurementDashboardAndCharts.kt`
- `app/src/main/java/com/example/ui/procurement/ProcurementRbkMandalReports.kt`
- `app/src/main/java/com/example/ui/procurement/ProcurementScreen.kt`
- `app/src/test/java/com/example/ProcurementModuleTest.kt`

### Modified Files
- `app/src/main/java/com/example/MainActivity.kt` (TopAppBar switched to spacious left-aligned layout with `APMARKFED PROCUREMENT` menu item, `NavigationRail` item on tablets, `ProcurementViewModel` preload for AI assistant, `BackHandler`-backed screen route)
- `app/src/main/java/com/example/ui/AgriMarketViewModel.kt` (added `procurementSummary` appended into `buildGroundedContext()` with aggregate-only stats, zero PII)
- `app/src/main/java/com/example/core/LocalizationAndVoice.kt` (added English & Telugu strings for menu, tabs, KPIs)
- `app/proguard-rules.pro` (added R8 keep rules for `com.example.data.procurement.**` and `ProcurementApiService`)
- `.env.example` (documented optional `PROCUREMENT_API_BASE_URL` placeholder)

---

## 5. Offline, Sync, Security & AI Status
- **Offline Cache:** App-private `filesDir/procurement_cache.json` (excluded from cloud backups/device transfer via existing `backup_rules.xml` & `data_extraction_rules.xml`), preserving `lastSyncEpochMs`, source label, and zero duplicates.
- **Sync & Resilience:** OkHttp timeouts (15s/20s), redirects disabled, retry on transient `429`/`5xx`/`IOException`, graceful offline fallback, pull-to-refresh + explicit refresh button.
- **Security:** `grep` across `app/src/main` returned **0 matches** for anonymous auth, hardcoded credentials, or hardcoded URLs. CSV import and full raw CSV export are gated by Firebase custom claim `isAdminUser`. Zero farmer PII stored, cached, exported, or sent to Gemini.
- **AI Assistant:** `AgriMarketViewModel.buildGroundedContext()` now includes aggregate APMARKFED procurement stats (source, period, Kharif vs Rabi, highest district, highest commodity, top mandal/RBK participation, and explicit note never to sum Season-wise and RBK-wise).

---

## 6. Verification Results
- `compile_applet`: **PASS** (`Build succeeded - the applet is compiled`).
- `./gradlew :app:testDebugUnitTest --console=plain`: **PASS — 43/43 tests (0 failed, 0 skipped, 0 errors)**, including **8 new `ProcurementModuleTest` cases**:
  1. Deduplication (`97 + 97 → 97`) and exact verified ground-truth totals for both datasets.
  2. Search, district/mandal/commodity filters, sorting, and `UNSPECIFIED` mandals.
  3. Disk cache round-trip preserving timestamp, source, and exact row counts.
  4. Local `HttpServer` Retrofit test with transient `503` retry recovery and client-side dedup.
  5. Remote `500` error graceful offline fallback.
  6. Grounded AI summary content & PII-free assertions.
  7. Lossless CSV export round-trip (`97` season-wise & `2,170` RBK rows) and EN/TE strings.
  8. ViewModel pagination state & Robolectric Compose UI smoke render of `ProcurementDashboardPane`.
- **Limitations:** No Android Emulator or ADB is available in this container, so live device screenshots and SkPDF runtime rendering on hardware could not be captured. Configure `PROCUREMENT_API_BASE_URL` in the AI Studio Secrets panel once a shared backend REST service is deployed.
