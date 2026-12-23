# AgriMarket Intelligence AI 2.0 — Technology Stack Audit

**Audit Date:** 2026-12-23  
**Source Files Inspected:** `gradle/libs.versions.toml`, `app/build.gradle.kts`, `build.gradle.kts`, `settings.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/**/*.kt`

---

## 1. Requested Stack vs. Actual Workspace Stack

| Requested Category | Audit Checklist Item | Actually Installed & Used? | Actual Technology in Workspace |
|---|---|---|---|
| **Frontend** | React, TypeScript, Vite, Tailwind CSS | **NO** | **Native Android — Kotlin `2.4.21`, Jetpack Compose BOM `2026.06.01`, Material 3** |
| **Frontend Charts** | Web charting libraries | **NO** | **Custom Jetpack Compose `Canvas` charts** (`AgriCharts.kt`, `AdvancedCharts.kt`, `ChatVisualPlots.kt`, `MlDeepLearningView.kt`, `ScenarioLabView.kt`) |
| **Build System** | npm / Vite | **NO** | **Gradle Kotlin DSL** (`AGP 9.1.1`, `compileSdk 37`, `targetSdk 37`, `minSdk 24`, Java 11 target) |
| **Backend** | Node.js / Express / Python / FastAPI | **NO** | **Serverless BaaS (Firebase)** — direct client SDK calls, no custom backend server |
| **Database** | MongoDB Atlas | **NO** | **Firebase Firestore Enterprise** (named database ID configured in `firebase_applet_config.xml`) |
| **AI / ML Libraries** | Scikit-learn, XGBoost, LightGBM, CatBoost, PyTorch, TensorFlow, Statsmodels, Prophet | **NO** | **Pure-Kotlin on-device math implementations** (`MlDeepLearningEngine.kt`, `AnalyticsEngine.kt`, `AdvancedAnalytics.kt`, `FiveYearAnalytics.kt`) |
| **Generative AI** | Gemini API (direct key / function calling / embeddings) | **PARTIAL** | **Firebase AI Logic SDK (`firebase-ai`, BOM `35.1.0`)** with models `gemini-4-hydrogen` & `gemini-3.5-flash-lite` (no API key, no function calling, no embeddings) |

---

## 2. Installed Dependencies vs. Actually Used (from `app/build.gradle.kts`)

### Active & Verified Used in Code
| Dependency (Catalog Key) | Version | Where Used (Verified) |
|---|---|---|
| `androidx-core-ktx` | `1.18.0` | Core Android extensions, `ContextCompat` |
| `androidx-activity-compose` | `1.10.1` | `enableEdgeToEdge()`, `setContent`, `rememberLauncherForActivityResult` |
| `androidx-compose-bom` / `ui` / `graphics` / `material3` | `2026.06.01` | All UI screens, components, Canvas charts |
| `androidx-compose-material-icons-core` & `extended` | BOM | Icons across all screens |
| `androidx-lifecycle-runtime-ktx` / `viewmodel-compose` / `runtime-compose` | `2.8.7` | `AgriMarketViewModel`, `collectAsStateWithLifecycle`, `repeatOnLifecycle` |
| `androidx-datastore-preferences` | `1.1.7` | `core/LanguagePreferences.kt` |
| `kotlinx-coroutines-android` / `core` | `1.10.2` | Async flows, networking, AI streaming, security polling |
| `retrofit` / `converter-moshi` | `2.12.0` | `data/OpenMeteoService.kt` |
| `moshi-kotlin` / `ksp(moshi-kotlin-codegen)` | `1.15.2` | `@JsonClass(generateAdapter = true)` DTOs in `OpenMeteoService.kt` |
| `okhttp` | `4.10.0` | `data/DataGovService.kt`, `data/PowerBiExporter.kt` |
| `firebase-bom` | `35.1.0` | Firebase version alignment |
| `firebase-ai` | BOM | `data/GeminiAiService.kt`, `data/GeminiProToolsService.kt` |
| `firebase-firestore` | BOM | `data/FirestoreRepository.kt`, `data/FirestoreModels.kt` |
| `firebase-auth` | BOM | `ui/auth/AuthScreen.kt`, `MainActivity.kt`, `FirestoreRepository.kt` |
| `firebase-appcheck-debug` / `recaptcha` | BOM | `core/AppCheckHelper.kt` |
| `androidx-credentials` / `play-services` / `googleid` | `1.5.0` / `1.1.1` | Google Sign-In in `ui/auth/AuthScreen.kt` |
| `secrets-gradle-plugin` | `2.0.1` | Injects `BuildConfig.DATA_GOV_API_KEY` from `.env`/`.env.example` |
| `google-services` | `4.5.0` | Processes `app/google-services.json` |
| `junit` / `robolectric` / `androidx-core` / `androidx-junit` | `4.13.2` / `4.16.1` | Template tests in `app/src/test/` |

### Declared Active in `app/build.gradle.kts` But **Unused or Minimal**
| Dependency | Version | Audit Finding |
|---|---|---|
| `coil-compose` | `2.7.0` | Declared active; images in UI use local `painterResource` and decoded `Bitmap.asImageBitmap()` (verify no remote image URLs need Coil). |
| `logging-interceptor` | `4.10.0` | Declared active; **not attached** to any `OkHttpClient` builder in `DataGovService.kt`, `OpenMeteoService.kt`, or `PowerBiExporter.kt`. |

### Present in `libs.versions.toml` But **Commented Out** (Not Compiled)
- `accompanist-permissions` (`0.37.3`)
- `androidx-camera-camera2/core/lifecycle/view` (`1.5.0`) — app uses zero-permission `PickVisualMedia` instead
- `androidx-navigation-compose` (`2.8.9`) — app uses state-driven `selectedTab` switching
- `androidx-room-runtime/ktx/compiler` (`2.7.0`) — app uses Firestore + local CSV file cache + DataStore
- `play-services-location` (`21.3.0`) — app uses static district coordinates

---

## 3. Generative AI Configuration Audit
- **SDK:** `com.google.firebase.ai` (Firebase AI Logic, billed/proxied via App Check — **no client-side `GEMINI_API_KEY`**).
- **Exact Model IDs Used in Code:**
  - `gemini-4-hydrogen` (`ThinkingLevel.LOW` for chat/vision/tools, `ThinkingLevel.MEDIUM` for Deep NLP & Sell/Hold strategy)
  - `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL` for Fast chat, chart-intent JSON classification, translator, and automatic failover)
- **Structured JSON Outputs:** Implemented via `Schema.obj(...)` + `responseMimeType = "application/json"` for chart intent, leaf diagnosis, Soil Health Card OCR, produce grading, sell/hold advice, negotiation scripts, and advisory translation.
- **Function Calling / Tool Use:** **NOT IMPLEMENTED** (0 occurrences of `FunctionDeclaration` or `ToolConfig`).
- **Embeddings / Vector Search / RAG:** **NOT IMPLEMENTED** (grounding is performed by inserting summarized context into the prompt string via `buildGroundedContext()`).

---

## 4. Custom Typography & Assets
- Local bundled `.ttf` fonts under `app/src/main/res/font/`: `plus_jakarta_sans.ttf`, `space_grotesk.ttf`, `jetbrains_mono.ttf`.
- Bundled raster assets under `app/src/main/res/drawable/`: `ic_agrimarket_mark_1798045827133.jpg`, `img_auth_backdrop_1798045827686.jpg`, `img_crop_health_banner_1798045827025.jpg`, `img_hero_farm_1798045828151.jpg`.
- Adaptive launcher icons configured in `res/mipmap-anydpi-v26/` and `res/mipmap-*/`.
