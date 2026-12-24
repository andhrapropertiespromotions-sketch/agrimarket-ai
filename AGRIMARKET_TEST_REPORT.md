# AgriMarket Intelligence AI 2.0 — Test & Build Verification Report

**Updated Date:** 2026-12-24  
**Environment Limitations:** Cloud Linux build container with **no Android Emulator and no ADB**. Instrumented UI tests (`app/src/androidTest/`) and live end-to-end Android UI/Firebase/Gemini runtime checks **cannot** be executed here.

---

## 1. Executed Verification Commands & Exact Results

### A. Android Unit & Robolectric Tests
- **Command:** `./gradlew :app:testDebugUnitTest --console=plain`
- **Exit Code:** `0` (`BUILD SUCCESSFUL in 25s`, 33 actionable tasks: 7 executed, 26 up-to-date)
- **Test Suites Executed (19 / 19 PASSED, 0 failed, 0 errors, 0 skipped):**
  - `ExampleUnitTest` (1/1 passed — template smoke test)
  - `ExampleRobolectricTest` (1/1 passed — Robolectric context smoke test)
  - `AnalyticsEngineTest` (7/7 passed):
    - `descriptiveStats_computesCentralTendencySpreadAndShape` (mean, median, mode, variance, stdDev, IQR, skewness, kurtosis)
    - `spearmanAndSafeMape_handleMonotonicAndZeroActuals`
    - `acfPacfAndSeasonalDecompose_produceValidShapes` (including exact additive reconstruction)
    - `robustZScoreAndIsolationForest_flagInjectedPriceShock`
    - `supplyDemandAnalysis_returnsUnavailableWhenArrivalsMissing`
    - `supplyDemandAnalysis_detectsOversupplyWhenArrivalsHighAndPricesFall`
    - `forecastBundle_includesNaiveBaselineAndMetadata`
  - `MlDeepLearningEngineTest` (2/2 passed):
    - `trainAndEvaluate_guardsInsufficientHistory` (`< 60` rows)
    - `trainAndEvaluate_usesChronologicalThreeWaySplitAndReportsRequiredBaselines` (`65/15/20` split, Naive baseline, Val-fit Meta Ensemble, finite loss curves, non-empty validation permutation importance)
  - `DataIngestionAndQualityTest` (4/4 passed, `@RunWith(RobolectricTestRunner::class)` `@Config(sdk = [36])`):
    - `csvImporter_deduplicatesTracksMissingAndLeavesNullArrivalsUnfabricated` (**caught and fixed a real `dd-MMM-yyyy` parsing bug in `CsvImporter.normalizeDate`!**)
    - `xlsxExporterAndImporter_roundTripPreservesRowsAndMissingArrivals` (verifies `N/A` exports back as `null`)
    - `dataQualityAnalyzer_accuratelyLabelsDemoVsOfficialData`
    - `smartAlertEvaluator_emitsStaleAndDataQualityWarnings`
  - `SecurityAndPowerBiTest` (4/4 passed):
    - `isSafePowerBiUrl_allowsOnlyHttpsApiPowerBiHost` (blocks `http://`, `localhost`, `127.0.0.1`, `169.254.169.254`, `user:pass@`, `javascript:`, `data:`, `<script>`)
    - `powerBiSuggestedZipName_formatsScopeCorrectly`
    - `dataSourceTypeFromTag_mapsAllKnownSourcesAndDefaultsUnknown`
    - `buildFiveYearSeries_neverSubstitutesBaseArrivalsForLiveOrCsvRecords`

### B. Firebase Firestore Security Rules Tests (Local Emulator)
- **Command:** `firebase emulators:exec --only firestore "node --test firestore.test.js"`
- **Exit Code:** `0` (`duration_ms: 6238.95`)
- **Results:** **8 / 8 PASSED (0 failed, 0 cancelled, 0 skipped)** across **all 8 / 8 collections** in `firebase-blueprint.json` and `firestore.rules`:
  1. Unauthenticated users denied read/write on all AgriMarket collections — **PASS**
  2. Owner can list empty user-scoped subcollections — **PASS**
  3. `marketObservations` valid create/update, cross-user, ghost keys, future timestamp, min/max bounds — **PASS**
  4. `listings` create must be `'open'`, terminal `'sold'` lock — **PASS**
  5. `soilReports`, `insuranceDrafts`, `alerts` validation & update rules — **PASS**
  6. `cropCycles` active create status, owner isolation, valid season — **PASS**
  7. `farmExpenses` valid category, positive amount, owner isolation — **PASS**
  8. `buyerRequirements` verification status enum, owner isolation — **PASS**

### C. Debug APK Compilation (`compile_applet`)
- **Result:** `Build succeeded - the applet is compiled`

---

## 2. Real Bug Caught & Fixed During Testing
- **`CsvImporter.normalizeDate` (`app/src/main/java/com/example/data/AgriIntelligenceExtras.kt`)**: Previously returned `null` early on `parts[1].toIntOrNull()` before reaching the `dd-MMM-yyyy` month-name branch, silently rejecting official AGMARKNET portal CSV dates like `14-Dec-2025`. Fixed to fall back cleanly to `monthFromText(parts[1])`.

---

## 3. Tests NOT Executed (and Why)

| Test Category | Status | Reason |
|---|---|---|
| **Instrumented Android UI Tests** (`ExampleInstrumentedTest.kt`) | **NOT EXECUTED** | No Android emulator / ADB available in build container. |
| **Release Build / Signing (`assembleRelease`)** | **NOT EXECUTED** | Requires production upload keystore env vars (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`). |
| **Live `data.gov.in` Contract Test** | **NOT EXECUTED** | `DATA_GOV_API_KEY` secret is not configured in `.env` / Secrets panel. |
| **Live Gemini AI Evaluation Tests** | **NOT EXECUTED** | Requires live Firebase App Check runtime on Android device/emulator. |
| **Android Lint (`lintDebug`)** | **NOT EXECUTED** | Skipped per Android build verification guideline (uses `compile_applet` + unit/Robolectric tests). |
