# AgriMarket Intelligence AI 2.0 — Machine Learning & Data Science Validation Report

**Audit Date:** 2026-12-24

## 1. Data Science & Quantitative Modules Verified
- `data/AnalyticsEngine.kt` (`AnalyticsEngineTest` **7/7 PASS** + `DataGovAndExplainabilityTest` **PASS**):
  - Mean, median, mode, variance, std dev, IQR, skewness, kurtosis.
  - Pearson & Spearman correlation, OLS linear regression.
  - Moving averages, ACF, Durbin-Levinson PACF, additive seasonal decomposition.
  - Robust MAD Z-score, IQR outliers, pure-Kotlin Isolation Forest.
  - Supply-demand analysis returning `"UNAVAILABLE"` when official arrivals are absent.
- `data/AdvancedAnalytics.kt` (`OpenMeteoAndHardeningTest` **PASS**):
  - Bollinger Bands (`upperBand >= lowerBand`), SMA-7 / SMA-30, RSI-14 (`0..100`), VaR 95%, max drawdown (`>= 0`), percentiles (`p90 >= p10`), lag correlations, and 4×4 correlation matrix.

## 2. Forecasting & Deep Learning (`data/MlDeepLearningEngine.kt`)
- **Chronological Split:** Strict **65% Train / 15% Validation / 20% Test** (no shuffling, zero leakage).
- **Normalization:** Mean/std fit strictly on the **Train** split.
- **Ensemble Weights:** Inverse-RMSE² stacked weights fit strictly on the **Validation** split.
- **Models Actually Implemented in Kotlin:** Naive baseline, Ridge Regression (L2), Holt-Winters Double Exponential Smoothing, KNN Analogs (`k=5`), Gradient Boosted Decision Stumps (12 residual trees), 3-Layer MLP (LeakyReLU + Adam), GRU-style recurrent cell (`uz`/`uh` gates).
- **Short Series Safety:** `< 60` rows returns empty leaderboard with `"Insufficient Data"` — never invents accuracy.
- **Explainability (`data/ExplainabilityEngine.kt`):** Bilingual EN/TE explanations compare active RMSE vs Naive baseline, explicitly state validation permutation importance is **not SHAP**, and include correlation ≠ causation notices.

## 3. Honest Model Limitations
- **Not Implemented in This Android Repo:** XGBoost, LightGBM, CatBoost, Prophet, PyTorch, TensorFlow, Statsmodels, and TreeSHAP (require a separate Python backend).
- **Data Basis Caveat:** Until `DATA_GOV_API_KEY` or official CSV/XLSX datasets are provided, synthetic `REFERENCE_5Y_SERIES` rows drive baseline curves; validation metrics reflect algorithmic behavior, **not** live real-world AP/TG forecast accuracy.
