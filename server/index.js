import path from "node:path";
import { fileURLToPath } from "node:url";
import compression from "compression";
import cors from "cors";
import express from "express";
import helmet from "helmet";
import { loadBundledProcurementDataset } from "./procurement/procurementStore.js";
import { createProcurementRouter } from "./procurement/procurementRoutes.js";
import { createMarketProxyRouter } from "./routes/marketProxyRoutes.js";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(__dirname, "..");
const PUBLIC_DIR = path.join(REPO_ROOT, "public");

export function createApp() {
  const app = express();
  const dataset = loadBundledProcurementDataset();
  const getDataset = () => dataset;

  app.disable("x-powered-by");
  app.use(
    helmet({
      contentSecurityPolicy: {
        directives: {
          defaultSrc: ["'self'"],
          scriptSrc: ["'self'", "'unsafe-inline'"],
          styleSrc: ["'self'", "'unsafe-inline'"],
          imgSrc: ["'self'", "data:"],
          connectSrc: ["'self'"]
        }
      }
    })
  );

  const corsOrigin = process.env.CORS_ORIGIN?.trim() || "*";
  app.use(
    cors({
      origin: corsOrigin === "*" ? true : corsOrigin.split(",").map((s) => s.trim())
    })
  );
  app.use(compression());
  app.use(express.json({ limit: "1mb" }));

  app.get("/healthz", (_req, res) => {
    res.json({
      status: "ok",
      service: "agrimarket-ai-backend",
      node: process.version,
      uptimeSeconds: Math.floor(process.uptime()),
      procurementLoaded: true,
      seasonRecords: dataset.overview.seasonWiseRecordCount,
      rbkRecords: dataset.overview.rbkRecordCount
    });
  });

  app.use("/api/procurement", createProcurementRouter(getDataset));
  app.use("/api", createMarketProxyRouter());

  app.use(express.static(PUBLIC_DIR));

  app.use((err, _req, res, _next) => {
    console.error("[server error]", err?.message || err);
    res.status(500).json({ error: "Internal server error" });
  });

  return app;
}

const isMainModule =
  process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url);

if (isMainModule) {
  const port = Number.parseInt(process.env.PORT || "10000", 10);
  const app = createApp();
  app.listen(port, "0.0.0.0", () => {
    console.log(`AgriMarket Intelligence AI 2.0 backend listening on port ${port}`);
  });
}
