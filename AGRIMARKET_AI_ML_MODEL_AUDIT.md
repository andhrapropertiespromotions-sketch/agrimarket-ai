# AgriMarket Intelligence AI 2.0 — AI / ML / DL Model Audit

**Audit Date:** 2026-12-23  
**Source Files Inspected:** `data/MlDeepLearningEngine.kt`, `data/AnalyticsEngine.kt`, `data/AdvancedAnalytics.kt`, `data/FiveYearAnalytics.kt`, `data/AgriSmartToolsEngine.kt`, `data/GeminiAiService.kt`, `data/GeminiProToolsService.kt`

> **Executive Summary:** All classical ML, deep learning, and statistical models in this project are **hand-written pure-Kotlin implementations** that train and evaluate on-device in memory. There are **NO** Python ML pipelines, **NO** external model-serving endpoints, and **NO** serialized/pre-trained model artifact files (`.pt`, `.pth`, `.pkl`, `.joblib`, `.onnx`, `.tflite`). By default, models train on the deterministic synthetic `REFERENCE_5Y_SERIES` unless the user imports official CSV data or supplies `DATA_GOV_API_KEY`.

---

## 1. Specifically Requested Models Checklist

| Requested Model / Method | Implemented? | Actual Status / Evidence |
|---|---|---|
| **ARIMA** | **NO** | 0 matches in codebase |
| **SARIMA / SARIMAX** | **NO** | 0 matches in codebase |
| **Prophet** | **NO** | 0 matches in codebase |
| **Random Forest** | **NO** | 0 matches in codebase |
| **XGBoost** | **NO** | 0 matches in codebase |
| **LightGBM** | **NO** | 0 matches in codebase |
| **CatBoost** | **NO** | 0 matches in codebase |
| **LSTM** | **NO** | 0 matches in codebase |
| **GRU** | **PARTIAL (Custom Lightweight)** | Hand-written 4-unit `GruCell` in `MlDeepLearningEngine.kt:547-611` (**caveat:** truncated update touches only `wOut`, `bOut`, `wh`, `wz` on the last timestep; recurrent matrices `uz` and `uh` are never updated!) |
| **Temporal Fusion Transformer (TFT)** | **NO** | 0 matches in codebase |
| **PatchTST** | **NO** | 0 matches in codebase |
| **N-BEATS / N-HiTS** | **NO** | 0 matches in codebase |
| **Isolation Forest** | **NO** | 0 matches in codebase (anomaly detection uses Z-score + IQR fences) |
| **SHAP** | **NO** | 0 matches in codebase (feature importance uses normalized L2 Ridge linear weights) |

---

## 2. Models ACTUALLY Implemented in Code

| Model | Algorithm / Family | Source File | Training / Fit | Dataset & Max Records | Features (9) | Split & Validation | Metrics Computed | Model Artifact File | Real vs Simulated |
|---|---|---|---|---|---|---|---|---|---|
| **Holt Damped Trend** | Double exponential smoothing (`α=0.42, β=0.14, φ=0.84`) | `data/AnalyticsEngine.kt:283-394` | Online recursive update (fixed hyperparameters) | Active `series.takeLast(180)` (min 14) | Univariate `modalPrice` | Chronological 72/28 walk-forward vs Naive & 7D MA | MAE, RMSE, sMAPE%, empirical interval coverage % | None (recomputed live) | Real math on synthetic baseline (unless CSV/live data loaded) |
| **5Y Seasonal + Damped Drift** | Multiplicative monthly seasonal index × damped CAGR | `data/FiveYearAnalytics.kt:55-147` | Closed-form averages | Up to 1,826 daily rows | `modalPrice`, month | Prior years train → latest year out-of-sample test | MAE, RMSE, sMAPE% | None | Real math on synthetic baseline (unless CSV/live data loaded) |
| **Ridge Regression (L2)** | Linear model, full-batch GD (`λ=0.08, epochs=180, lr=0.05`) | `data/MlDeepLearningEngine.kt:315-336` | On-device gradient descent | `series.takeLast(540)` → ~532 supervised rows | Lag-1, Lag-3, Lag-7, SMA-7, Arrivals, Rain, Temp, Sin(DOY), Cos(DOY) | Strict chronological 80% train / 20% holdout; fit-on-train Z-norm | MAE, RMSE, sMAPE%, R² | None | Real math; recursive multi-step forecast holds exog features constant |
| **Gradient Boosted Trees (Stumps)** | Additive boosting of **12 depth-1 decision stumps** (`lr=0.25`, 5 quantile splits/feature) | `data/MlDeepLearningEngine.kt:339-390` | On-device residual fitting | Same (`≤540` rows) | Same 9 features | Chronological 80/20 | MAE, RMSE, sMAPE%, R² | None | Real math (not XGBoost/LightGBM — depth-1 stumps only) |
| **KNN Analogs (`k=5`)** | Weighted Euclidean k-nearest neighbors | `data/MlDeepLearningEngine.kt:393-410` | Lazy lookup (feature weights 2.0 price / 0.7 exog) | Same (`≤540` rows) | Same 9 features | Chronological 80/20 | MAE, RMSE, sMAPE%, R² | None | Real math |
| **Holt-Winters Exp** | Grid-tuned double exponential smoothing (`α∈{0.25,0.45,0.65,0.8}, β∈{0.05,0.15,0.3}`) | `data/MlDeepLearningEngine.kt:413-454` | Grid search on train split SSE | Same (`≤540` rows) | Univariate `modalPrice` | Chronological 80/20 | MAE, RMSE, sMAPE%, R² | None | Real math (trend only; **no seasonal component** despite name) |
| **Stacked MLP (`9→12→6→1`)** | Dense feed-forward NN, LeakyReLU (`0.01`), 35 epochs, `lr=0.015` | `data/MlDeepLearningEngine.kt:457-544` | On-device sample-wise backprop (**Adam applied to output layer `w3/b3` only; vanilla SGD on hidden layers `w2/b2`, `w1/b1`**) | Same (`≤540` rows) | Same 9 features | Chronological 80/20 | MAE, RMSE, sMAPE%, R², MSE loss curve | None | Real math (comment/UI slightly overstates Adam scope) |
| **GRU Recurrent Cell (`h=4`)** | Single-layer gated recurrent cell (`seqLen=6`, 30 epochs, `lr=0.025`) | `data/MlDeepLearningEngine.kt:547-636` | On-device truncated last-step gradient update (**does not update `uz`/`uh` or backprop through earlier steps**) | Same (`≤540` rows) | Same 9 features × 6-step window | Chronological 80/20 | MAE, RMSE, sMAPE%, R², MSE loss curve | None | Real math (simplified educational cell, not production GRU/BPTT) |
| **Meta Ensemble (Blend)** | Inverse-RMSE² weighted average of the 6 base models | `data/MlDeepLearningEngine.kt:223-265` | Derived weights from holdout RMSE | Same (`≤540` rows) | Predictions of 6 models | **Caveat:** weights are computed using **test-split RMSE** (mild optimistic leakage on ensemble test score!) | MAE, RMSE, sMAPE%, R² | None | Real math; minor validation leakage should be fixed using a separate val split |
| **K-Means Market Regimes (`k=3`)** | Unsupervised Lloyd's K-Means (14 iterations, deterministic init) | `data/MlDeepLearningEngine.kt:639-703` | On-device clustering | `data.takeLast(180)` | Daily return %, arrivals, modal price (Z-norm) | Unsupervised | Cluster shares, mean price/return/arrivals | None | Real math |
| **Monte Carlo GBM** | Seeded Geometric Brownian Motion (1,000 paths, Box-Muller) | `data/AgriSmartToolsEngine.kt:159-219` | Parametric simulation from observed vol & drift | Active `series` summary stats | Current price, annualized vol %, drift %, MSP | Simulation | P10/P50/P90, P(>current), P(>MSP) | None | Simulation (clearly labeled) |
| **Z-Score + IQR Anomaly** | Statistical outlier rules (`|z|≥2.2`, `|z|≥1.65`, `1.5×IQR`) | `data/AnalyticsEngine.kt:187-216` | Non-parametric / parametric thresholds | Active `series.takeLast(180)` | `modalPrice` | Rule-based | `zScore`, severity flag | None | Real statistical detector (not ML) |

---

## 3. Technical Audit Notes for Independent Reviewer
1. **Test-Split Leakage in Ensemble Weighting:** In `MlDeepLearningEngine.kt:224-238`, `weights` are computed as `1 / test_rmse²` and then evaluated on the **same `testYActual`**. To obtain unbiased ensemble holdout metrics, split into train/val/test (e.g., 65/15/20) and fit weights on validation only.
2. **Feature-Weight vs. SHAP:** `featureImportance` (`MlDeepLearningEngine.kt:177-184`) reflects standardized linear Ridge coefficients only — it does not explain tree, MLP, or GRU predictions.
3. **GRU & MLP Training Precision:** Clearly document in UI/reports that MLP uses Adam on the output layer + SGD on hidden layers, and GRU uses a compact 4-unit cell with last-step update (not full BPTT with recurrent matrix gradients).
4. **No Automated ML Tests:** Zero unit tests verify convergence, gradient math, NaN safety, or holdout baseline comparisons (`Naive` benchmark is in `AnalyticsEngine`, **not** included in `MlDeepLearningEngine` leaderboard).
5. **Default Data Reality:** Because `.env` lacks `DATA_GOV_API_KEY`, out-of-the-box training runs on deterministic trigonometric synthetic data (`AgriReferenceData.buildFiveYearSeries`).
