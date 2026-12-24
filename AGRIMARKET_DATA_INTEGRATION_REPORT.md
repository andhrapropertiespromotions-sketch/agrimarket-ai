# AgriMarket Intelligence AI 2.0 — Data Integration Report

**Audit Date:** 2026-12-24

## 1. Provenance Classification (Fixed)
Every observation is explicitly classified as one of:
- `OFFICIAL_API` (`isOfficial = true`) — `data.gov.in` AGMARKNET (`9ef84268-d588-465a-a308-a864a43d0070`)
- `OFFICIAL_CSV` (`isOfficial = true`) — imported official CSV/XLSX spreadsheets
- `USER_IMPORTED` (`isOfficial = false`) — manual user Firestore observations (`MANUAL_USER`) — **bug fixed**: no longer misclassified as `OFFICIAL_API`
- `WEATHER_API` (`isOfficial = true`) — Open-Meteo Forecast & Historical Archive APIs
- `SYNTHETIC_DEMO` (`isOfficial = false`) — illustrative `REFERENCE_5Y_SERIES` baseline, never represented as official quotes

## 2. `data.gov.in` AGMARKNET & KCC (`DataGovService.kt`)
- **Pagination:** `offset`/`limit`/`total`/`maxPages` loop with fallback from `filters[state.keyword]` to `filters[state]`.
- **Filtering:** Supports Andhra Pradesh & Telangana state filtering plus newly added optional `commodityFilter`, `marketFilter`, and `dateFilterIso`, and pure helper `DataGovRepository.filterRecords(...)`.
- **Reliability & Security:** Exponential backoff on HTTP `429`/`500`/`502`/`503`/`504`/`IOException`, fail-fast on `401`/`403`, `.followRedirects(false)`, `sanitizeError(e, key)` key redaction, strict `parseOfficialDateToIso()` (skips invalid rows), deduplication, and non-fabricated optional arrivals (`Double?`).
- **Disk Cache:** `AgmarknetDiskCache` stores per-state JSON in app-private storage (excluded from backups/transfers).
- **Status:** `BLOCKED BY EXTERNAL CONFIGURATION` — live calls require `DATA_GOV_API_KEY` in the **AI Studio Secrets panel**.

## 3. Open-Meteo Weather Integration (`OpenMeteoService.kt`)
- **Upgraded in this pass:**
  - Explicit OkHttp timeouts (15s connect / 20s read) and `.followRedirects(false)`.
  - Exponential-backoff retries for transient HTTP `429`/`5xx`/`IOException`.
  - Injectable base URLs enabling local `HttpServer` unit tests.
  - `OpenMeteoDiskCache` persisting current/7-day forecasts (`weather_forecast_*.json`) and 5-year daily archives (`weather_archive_*.json`), excluded from cloud backup/device transfer.
  - Explicit `fromCache` and `fetchedAtEpochMs` metadata passed into Gemini context (`Live Forecast` vs `Cached Forecast`).
- **Verified Tests (`OpenMeteoAndHardeningTest.kt`):** forecast parse + HTTP 503 retry, malformed JSON failure, archive parse skipping `null` temperature rows, and disk cache round-trip — **ALL PASS**.

## 4. CSV & Excel (`.xlsx`) Import/Export
- `DataIngestionAndQualityTest` (**4/4 PASS**) + `NotificationsAndPdfTest.xlsxExporter_roundTripsRealWorkbookThroughXlsxImporter` (**PASS**, valid `PK` OOXML ZIP re-imported accurately).
