import { Router } from "express";

const CACHE_TTL_MS = 5 * 60 * 1000;
const responseCache = new Map();

function getCached(key) {
  const entry = responseCache.get(key);
  if (!entry) return null;
  if (Date.now() - entry.ts > CACHE_TTL_MS) {
    responseCache.delete(key);
    return null;
  }
  return entry.data;
}

function setCached(key, data) {
  responseCache.set(key, { ts: Date.now(), data });
}

function redactKey(text, key) {
  if (!key) return text;
  return String(text).split(key).join("[REDACTED]");
}

/**
 * Optional server-side proxy for data.gov.in (AGMARKNET & KCC) and Open-Meteo
 * so web & mobile clients can share cached responses without exposing DATA_GOV_API_KEY.
 */
export function createMarketProxyRouter() {
  const router = Router();

  router.get("/markets/agmarknet", async (req, res) => {
    const apiKey = process.env.DATA_GOV_API_KEY?.trim();
    if (!apiKey || apiKey === "YOUR_DATA_GOV_API_KEY") {
      return res.status(503).json({
        error: "DATA_GOV_API_KEY is not configured on the backend server."
      });
    }

    const state = String(req.query.state || "Andhra Pradesh").trim();
    const limit = Math.min(1000, Math.max(1, Number.parseInt(req.query.limit, 10) || 100));
    const offset = Math.max(0, Number.parseInt(req.query.offset, 10) || 0);
    const cacheKey = `agmarknet:${state}:${limit}:${offset}`;

    const cached = getCached(cacheKey);
    if (cached) return res.json({ ...cached, fromCache: true });

    try {
      const url = new URL("https://api.data.gov.in/resource/9ef84268-d588-465a-a308-a864a43d0070");
      url.searchParams.set("api-key", apiKey);
      url.searchParams.set("format", "json");
      url.searchParams.set("limit", String(limit));
      url.searchParams.set("offset", String(offset));
      url.searchParams.set("filters[state.keyword]", state);

      const upstream = await fetch(url, { signal: AbortSignal.timeout(15000) });
      if (!upstream.ok) {
        return res.status(upstream.status).json({
          error: `Upstream AGMARKNET error (HTTP ${upstream.status})`
        });
      }
      const data = await upstream.json();
      const payload = {
        records: data.records ?? [],
        total: data.total ?? 0,
        fetchedAtEpochMs: Date.now(),
        fromCache: false
      };
      setCached(cacheKey, payload);
      return res.json(payload);
    } catch (err) {
      return res.status(502).json({
        error: redactKey(err?.message || "Failed to fetch AGMARKNET data", apiKey)
      });
    }
  });

  router.get("/markets/kcc", async (req, res) => {
    const apiKey = process.env.DATA_GOV_API_KEY?.trim();
    if (!apiKey || apiKey === "YOUR_DATA_GOV_API_KEY") {
      return res.status(503).json({
        error: "DATA_GOV_API_KEY is not configured on the backend server."
      });
    }

    const state = String(req.query.state || "ANDHRA PRADESH").trim();
    const limit = Math.min(500, Math.max(1, Number.parseInt(req.query.limit, 10) || 50));
    const cacheKey = `kcc:${state}:${limit}`;

    const cached = getCached(cacheKey);
    if (cached) return res.json({ ...cached, fromCache: true });

    try {
      const url = new URL("https://api.data.gov.in/resource/cef25fe2-9231-4128-8aec-2c948fedd43f");
      url.searchParams.set("api-key", apiKey);
      url.searchParams.set("format", "json");
      url.searchParams.set("limit", String(limit));
      url.searchParams.set("filters[StateName]", state);

      const upstream = await fetch(url, { signal: AbortSignal.timeout(15000) });
      if (!upstream.ok) {
        return res.status(upstream.status).json({
          error: `Upstream KCC error (HTTP ${upstream.status})`
        });
      }
      const data = await upstream.json();
      const payload = {
        records: data.records ?? [],
        total: data.total ?? 0,
        fetchedAtEpochMs: Date.now(),
        fromCache: false
      };
      setCached(cacheKey, payload);
      return res.json(payload);
    } catch (err) {
      return res.status(502).json({
        error: redactKey(err?.message || "Failed to fetch KCC data", apiKey)
      });
    }
  });

  router.get("/weather/forecast", async (req, res) => {
    const lat = Number.parseFloat(req.query.lat ?? "16.5062");
    const lon = Number.parseFloat(req.query.lon ?? "80.6480");
    if (!Number.isFinite(lat) || !Number.isFinite(lon)) {
      return res.status(400).json({ error: "Invalid lat/lon coordinates" });
    }

    const cacheKey = `weather:${lat.toFixed(3)}:${lon.toFixed(3)}`;
    const cached = getCached(cacheKey);
    if (cached) return res.json({ ...cached, fromCache: true });

    try {
      const url = new URL("https://api.open-meteo.com/v1/forecast");
      url.searchParams.set("latitude", String(lat));
      url.searchParams.set("longitude", String(lon));
      url.searchParams.set("current", "temperature_2m,relative_humidity_2m,precipitation,wind_speed_10m");
      url.searchParams.set("daily", "temperature_2m_max,temperature_2m_min,precipitation_sum");
      url.searchParams.set("timezone", "Asia/Kolkata");

      const upstream = await fetch(url, { signal: AbortSignal.timeout(15000) });
      if (!upstream.ok) {
        return res.status(upstream.status).json({
          error: `Upstream Open-Meteo error (HTTP ${upstream.status})`
        });
      }
      const data = await upstream.json();
      const payload = {
        ...data,
        fetchedAtEpochMs: Date.now(),
        fromCache: false
      };
      setCached(cacheKey, payload);
      return res.json(payload);
    } catch (err) {
      return res.status(502).json({
        error: err?.message || "Failed to fetch Open-Meteo forecast"
      });
    }
  });

  return router;
}
