import { Router } from "express";
import {
  buildReportSummary,
  filterDistricts,
  filterMandals,
  queryRbks
} from "./procurementStore.js";

/**
 * Creates the Express router for all 7 APMARKFED Procurement endpoints
 * matching ProcurementApiService in the Android app.
 */
export function createProcurementRouter(getDataset) {
  const router = Router();

  router.get("/overview", (_req, res) => {
    const ds = getDataset();
    res.json({
      overview: ds.overview,
      lastSyncEpochMs: ds.lastSyncEpochMs,
      source: ds.source
    });
  });

  router.get("/seasonal", (_req, res) => {
    const ds = getDataset();
    res.json({
      records: ds.seasonRecords,
      aggregates: ds.seasonAggregates,
      duplicatesRemoved: ds.overview.duplicatesRemoved
    });
  });

  router.get("/districts", (req, res) => {
    const ds = getDataset();
    const { commodity = "ALL", seasonGroup = "ALL" } = req.query;
    res.json({
      districts: filterDistricts(ds, { commodity, seasonGroup })
    });
  });

  router.get("/rbks", (req, res) => {
    const ds = getDataset();
    const {
      district = "ALL",
      mandal = "ALL",
      search = "",
      sort = "qty_desc",
      page = "1",
      pageSize = "30"
    } = req.query;

    res.json(
      queryRbks(ds, {
        district,
        mandal,
        search,
        sort,
        page,
        pageSize
      })
    );
  });

  router.get("/mandals", (req, res) => {
    const ds = getDataset();
    const { district = "ALL" } = req.query;
    res.json({
      mandals: filterMandals(ds, { district })
    });
  });

  router.get("/commodities", (_req, res) => {
    const ds = getDataset();
    res.json({
      commodities: ds.commodityAggregates
    });
  });

  router.get("/reports", (_req, res) => {
    const ds = getDataset();
    res.json({
      report: buildReportSummary(ds)
    });
  });

  return router;
}
