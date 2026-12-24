import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(__dirname, "..", "..");
const PROCUREMENT_ASSETS_DIR = path.join(REPO_ROOT, "app", "src", "main", "assets", "procurement");

export const UNSPECIFIED_MANDAL = "UNSPECIFIED";

/**
 * Parses a single RFC-4180 CSV line, supporting quoted fields and escaped quotes.
 * Mirrors ProcurementCsvParser.parseCsvLine in the Android client.
 */
export function parseCsvLine(line) {
  const result = [];
  let current = "";
  let inQuotes = false;

  for (let i = 0; i < line.length; i++) {
    const ch = line[i];
    if (ch === '"') {
      if (inQuotes && i + 1 < line.length && line[i + 1] === '"') {
        current += '"';
        i++;
      } else {
        inQuotes = !inQuotes;
      }
    } else if (ch === "," && !inQuotes) {
      result.push(current);
      current = "";
    } else {
      current += ch;
    }
  }
  result.push(current);
  return result;
}

function normalizeHeader(raw) {
  return String(raw || "")
    .replace(/^\uFEFF/, "")
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "");
}

function parseNumberSafe(raw) {
  if (raw == null) return null;
  const cleaned = String(raw).trim().replace(/,/g, "").replace(/₹/g, "");
  if (!cleaned || /^n\/?a$/i.test(cleaned) || cleaned === "-") return null;
  const n = Number(cleaned);
  return Number.isFinite(n) ? n : null;
}

function parseIntSafe(raw) {
  const n = parseNumberSafe(raw);
  return n === null ? null : Math.trunc(n);
}

function normalizeSeasonGroup(season) {
  const lower = String(season || "").trim().toLowerCase();
  if (lower.includes("kharif")) return "KHARIF";
  if (lower.includes("rabi")) return "RABI";
  return "OTHER";
}

function findCol(headers, aliases) {
  for (const alias of aliases) {
    const idx = headers.indexOf(alias);
    if (idx !== -1) return idx;
  }
  return -1;
}

function seasonDedupKey(r) {
  return `${r.district.trim().toUpperCase()}|${r.commodity.trim().toUpperCase()}|${r.season.trim().toUpperCase()}`;
}

function rbkDedupKey(r) {
  const qtyStr = r.qtyMts.toFixed(2);
  const amtStr = r.amountRs != null ? r.amountRs.toFixed(2) : "NA";
  return `${r.district.trim().toUpperCase()}|${r.mandal.trim().toUpperCase()}|${r.rbk.trim().toUpperCase()}|${r.season.trim().toUpperCase()}|${qtyStr}|${r.farmerParticipations}|${amtStr}`;
}

function formatReportingPeriod(seasons) {
  if (!seasons.length) return "Unavailable";
  if (seasons.length === 1) return seasons[0];
  return `${seasons[0]} – ${seasons[seasons.length - 1]}`;
}

export function parseSeasonCsvText(csvText) {
  const lines = csvText.split(/\r?\n/).filter((l) => l.trim().length > 0);
  if (lines.length < 2) return [];

  const headers = parseCsvLine(lines[0]).map(normalizeHeader);
  const iDistrict = findCol(headers, ["district"]);
  const iCommodity = findCol(headers, ["commodity", "crop"]);
  const iSeason = findCol(headers, ["season"]);
  const iQty = findCol(headers, ["qty", "qtymts", "quantity", "quantitymts"]);
  const iFarmers = findCol(headers, ["nooffarmers", "farmers", "farmercount"]);
  const iAmount = findCol(headers, ["amount", "amountrs", "value"]);

  if (iDistrict === -1 || iCommodity === -1 || iSeason === -1 || iQty === -1) {
    return [];
  }

  const rows = [];
  for (let i = 1; i < lines.length; i++) {
    const cols = parseCsvLine(lines[i]);
    const district = (cols[iDistrict] ?? "").trim();
    const commodity = (cols[iCommodity] ?? "").trim();
    const season = (cols[iSeason] ?? "").trim();
    const qtyMts = parseNumberSafe(cols[iQty]);
    if (!district || !commodity || !season || qtyMts === null) continue;

    rows.push({
      district,
      commodity,
      season,
      seasonGroup: normalizeSeasonGroup(season),
      qtyMts,
      farmerParticipations: iFarmers >= 0 ? (parseIntSafe(cols[iFarmers]) ?? 0) : 0,
      amountRs: iAmount >= 0 ? parseNumberSafe(cols[iAmount]) : null
    });
  }
  return rows;
}

export function parseRbkCsvText(csvText) {
  const lines = csvText.split(/\r?\n/).filter((l) => l.trim().length > 0);
  if (lines.length < 2) {
    return { records: [], rawRowsSeen: 0, duplicatesRemoved: 0, blankMandalRowsNormalized: 0 };
  }

  const headers = parseCsvLine(lines[0]).map(normalizeHeader);
  const iDistrict = findCol(headers, ["district"]);
  const iMandal = findCol(headers, ["mandal"]);
  const iRbk = findCol(headers, ["rbk", "rbkname"]);
  const iQty = findCol(headers, ["qtymts", "qty", "quantity"]);
  const iFarmers = findCol(headers, ["nooffarmers", "farmers"]);
  const iAmount = findCol(headers, ["amountrs", "amount"]);
  const iSeason = findCol(headers, ["season"]);

  if (iDistrict === -1 || iRbk === -1 || iQty === -1 || iSeason === -1) {
    return { records: [], rawRowsSeen: 0, duplicatesRemoved: 0, blankMandalRowsNormalized: 0 };
  }

  const unique = new Map();
  let rawRowsSeen = 0;
  let duplicatesRemoved = 0;
  let blankMandalRowsNormalized = 0;

  for (let i = 1; i < lines.length; i++) {
    const cols = parseCsvLine(lines[i]);
    const district = (cols[iDistrict] ?? "").trim();
    const rawMandal = iMandal >= 0 ? (cols[iMandal] ?? "").trim() : "";
    const rbk = (cols[iRbk] ?? "").trim();
    const season = (cols[iSeason] ?? "").trim();
    const qtyMts = parseNumberSafe(cols[iQty]);
    if (!district || !rbk || !season || qtyMts === null) continue;

    rawRowsSeen++;
    const mandal = rawMandal || UNSPECIFIED_MANDAL;
    if (!rawMandal) blankMandalRowsNormalized++;

    const rec = {
      district,
      mandal,
      rbk,
      qtyMts,
      farmerParticipations: iFarmers >= 0 ? (parseIntSafe(cols[iFarmers]) ?? 0) : 0,
      amountRs: iAmount >= 0 ? parseNumberSafe(cols[iAmount]) : null,
      season,
      seasonGroup: normalizeSeasonGroup(season)
    };

    const key = rbkDedupKey(rec);
    if (unique.has(key)) {
      duplicatesRemoved++;
    } else {
      unique.set(key, rec);
    }
  }

  return {
    records: Array.from(unique.values()),
    rawRowsSeen,
    duplicatesRemoved,
    blankMandalRowsNormalized
  };
}

export function deduplicateSeasonRecords(records) {
  const unique = new Map();
  let duplicatesRemoved = 0;
  for (const r of records) {
    const key = seasonDedupKey(r);
    if (unique.has(key)) {
      duplicatesRemoved++;
    } else {
      unique.set(key, r);
    }
  }
  return {
    records: Array.from(unique.values()),
    rawRowsSeen: records.length,
    duplicatesRemoved
  };
}

function sumNullableAmounts(rows) {
  const amounts = rows.map((r) => r.amountRs).filter((v) => v !== null && v !== undefined);
  return amounts.length > 0 ? amounts.reduce((acc, v) => acc + v, 0) : null;
}

export function buildProcurementDataset({
  seasonRecords,
  rbkRecords,
  duplicatesRemoved,
  blankMandalRowsNormalized,
  lastSyncEpochMs = Date.now()
}) {
  const cleanSeason = deduplicateSeasonRecords(seasonRecords).records;
  const cleanRbkMap = new Map();
  for (const r of rbkRecords) {
    const k = rbkDedupKey(r);
    if (!cleanRbkMap.has(k)) cleanRbkMap.set(k, r);
  }
  const cleanRbk = Array.from(cleanRbkMap.values());

  const seasonTotalQty = cleanSeason.reduce((s, r) => s + r.qtyMts, 0);
  const seasonTotalFarmers = cleanSeason.reduce((s, r) => s + r.farmerParticipations, 0);
  const seasonTotalAmount = sumNullableAmounts(cleanSeason);

  const rbkTotalQty = cleanRbk.reduce((s, r) => s + r.qtyMts, 0);
  const rbkTotalFarmers = cleanRbk.reduce((s, r) => s + r.farmerParticipations, 0);
  const rbkTotalAmount = sumNullableAmounts(cleanRbk);

  const seasonNames = Array.from(new Set(cleanSeason.map((r) => r.season))).sort();
  const rbkSeasonNames = Array.from(new Set(cleanRbk.map((r) => r.season))).sort();

  const uniqueMandals = new Set(cleanRbk.map((r) => `${r.district}|${r.mandal}`)).size;
  const uniqueRbks = new Set(cleanRbk.map((r) => `${r.district}|${r.mandal}|${r.rbk}`)).size;

  const overview = {
    seasonWiseQtyMts: seasonTotalQty,
    seasonWiseFarmerParticipations: seasonTotalFarmers,
    seasonWiseAmountRs: seasonTotalAmount,
    seasonWiseRecordCount: cleanSeason.length,
    seasonWiseDistrictCount: new Set(cleanSeason.map((r) => r.district)).size,
    commodityCount: new Set(cleanSeason.map((r) => r.commodity)).size,
    seasonCount: seasonNames.length,
    rbkQtyMts: rbkTotalQty,
    rbkFarmerParticipations: rbkTotalFarmers,
    rbkAmountRs: rbkTotalAmount,
    rbkRecordCount: cleanRbk.length,
    rbkDistrictCount: new Set(cleanRbk.map((r) => r.district)).size,
    mandalCount: uniqueMandals,
    uniqueRbkCount: uniqueRbks,
    reportingPeriod: formatReportingPeriod(seasonNames),
    rbkReportingPeriod: formatReportingPeriod(rbkSeasonNames),
    duplicatesRemoved,
    blankMandalRowsNormalized
  };

  // Season aggregates
  const bySeason = new Map();
  for (const r of cleanSeason) {
    if (!bySeason.has(r.season)) bySeason.set(r.season, []);
    bySeason.get(r.season).push(r);
  }
  const seasonAggregates = Array.from(bySeason.entries())
    .map(([season, rows]) => ({
      season,
      seasonGroup: rows[0].seasonGroup,
      qtyMts: rows.reduce((s, r) => s + r.qtyMts, 0),
      farmerParticipations: rows.reduce((s, r) => s + r.farmerParticipations, 0),
      amountRs: sumNullableAmounts(rows),
      recordCount: rows.length,
      districtCount: new Set(rows.map((r) => r.district)).size,
      commodityCount: new Set(rows.map((r) => r.commodity)).size
    }))
    .sort((a, b) => a.seasonGroup.localeCompare(b.seasonGroup) || a.season.localeCompare(b.season));

  // RBK grouped by district for enrichment
  const rbkByDistrict = new Map();
  for (const r of cleanRbk) {
    if (!rbkByDistrict.has(r.district)) rbkByDistrict.set(r.district, []);
    rbkByDistrict.get(r.district).push(r);
  }

  // District aggregates
  const districtAggregates = computeDistrictAggregates(cleanSeason, rbkByDistrict, seasonTotalQty);

  // Mandal aggregates
  const byMandal = new Map();
  for (const r of cleanRbk) {
    const key = `${r.district}||${r.mandal}`;
    if (!byMandal.has(key)) byMandal.set(key, []);
    byMandal.get(key).push(r);
  }
  const mandalAggregates = Array.from(byMandal.entries())
    .map(([key, rows]) => {
      const [district, mandal] = key.split("||");
      return {
        district,
        mandal,
        rbkCount: new Set(rows.map((r) => r.rbk)).size,
        recordCount: rows.length,
        qtyMts: rows.reduce((s, r) => s + r.qtyMts, 0),
        farmerParticipations: rows.reduce((s, r) => s + r.farmerParticipations, 0),
        amountRs: sumNullableAmounts(rows),
        seasons: Array.from(new Set(rows.map((r) => r.season))).sort()
      };
    })
    .sort((a, b) => b.qtyMts - a.qtyMts);

  // Commodity aggregates
  const byCommodity = new Map();
  for (const r of cleanSeason) {
    if (!byCommodity.has(r.commodity)) byCommodity.set(r.commodity, []);
    byCommodity.get(r.commodity).push(r);
  }
  const commodityAggregates = Array.from(byCommodity.entries())
    .map(([commodity, rows]) => {
      const qtyMts = rows.reduce((s, r) => s + r.qtyMts, 0);
      return {
        rank: 0,
        commodity,
        qtyMts,
        farmerParticipations: rows.reduce((s, r) => s + r.farmerParticipations, 0),
        amountRs: sumNullableAmounts(rows),
        districtCount: new Set(rows.map((r) => r.district)).size,
        seasonCount: new Set(rows.map((r) => r.season)).size,
        kharifQtyMts: rows.filter((r) => r.seasonGroup === "KHARIF").reduce((s, r) => s + r.qtyMts, 0),
        rabiQtyMts: rows.filter((r) => r.seasonGroup === "RABI").reduce((s, r) => s + r.qtyMts, 0),
        sharePct: seasonTotalQty > 0 ? (qtyMts / seasonTotalQty) * 100.0 : 0.0
      };
    })
    .sort((a, b) => b.qtyMts - a.qtyMts)
    .map((agg, idx) => ({ ...agg, rank: idx + 1 }));

  return {
    lastSyncEpochMs,
    source: "LIVE_API",
    seasonRecords: cleanSeason,
    rbkRecords: cleanRbk,
    rbkByDistrict,
    overview,
    seasonAggregates,
    districtAggregates,
    mandalAggregates,
    commodityAggregates
  };
}

function computeDistrictAggregates(seasonRows, rbkByDistrict, totalQtyOverride = null) {
  const totalQty = totalQtyOverride ?? seasonRows.reduce((s, r) => s + r.qtyMts, 0);
  const byDistrict = new Map();
  for (const r of seasonRows) {
    if (!byDistrict.has(r.district)) byDistrict.set(r.district, []);
    byDistrict.get(r.district).push(r);
  }
  return Array.from(byDistrict.entries())
    .map(([district, rows]) => {
      const rbkRows = rbkByDistrict.get(district) ?? [];
      const qtyMts = rows.reduce((s, r) => s + r.qtyMts, 0);
      return {
        rank: 0,
        district,
        qtyMts,
        farmerParticipations: rows.reduce((s, r) => s + r.farmerParticipations, 0),
        amountRs: sumNullableAmounts(rows),
        commodityCount: new Set(rows.map((r) => r.commodity)).size,
        seasonCount: new Set(rows.map((r) => r.season)).size,
        rbkCount: new Set(rbkRows.map((r) => `${r.mandal}|${r.rbk}`)).size,
        mandalCount: new Set(rbkRows.map((r) => r.mandal)).size,
        sharePct: totalQty > 0 ? (qtyMts / totalQty) * 100.0 : 0.0
      };
    })
    .sort((a, b) => b.qtyMts - a.qtyMts)
    .map((agg, idx) => ({ ...agg, rank: idx + 1 }));
}

export function loadBundledProcurementDataset(assetsDir = PROCUREMENT_ASSETS_DIR) {
  const primaryPath = path.join(assetsDir, "seasonwise_procurement.csv");
  const altPath = path.join(assetsDir, "seasonwise_procurement_alt.csv");
  const rbkPath = path.join(assetsDir, "rbk_wise_farmer_data.csv");

  const primaryText = fs.readFileSync(primaryPath, "utf8");
  const altText = fs.existsSync(altPath) ? fs.readFileSync(altPath, "utf8") : "";
  const rbkText = fs.readFileSync(rbkPath, "utf8");

  const seasonCombined = [
    ...parseSeasonCsvText(primaryText),
    ...(altText ? parseSeasonCsvText(altText) : [])
  ];
  const seasonMerge = deduplicateSeasonRecords(seasonCombined);
  const rbkParsed = parseRbkCsvText(rbkText);

  return buildProcurementDataset({
    seasonRecords: seasonMerge.records,
    rbkRecords: rbkParsed.records,
    duplicatesRemoved: seasonMerge.duplicatesRemoved + rbkParsed.duplicatesRemoved,
    blankMandalRowsNormalized: rbkParsed.blankMandalRowsNormalized
  });
}

export function filterDistricts(dataset, { commodity = "ALL", seasonGroup = "ALL" } = {}) {
  const comm = String(commodity || "ALL").trim();
  const sg = String(seasonGroup || "ALL").trim().toUpperCase();

  if (comm.toUpperCase() === "ALL" && sg === "ALL") {
    return dataset.districtAggregates;
  }

  const filtered = dataset.seasonRecords.filter((rec) => {
    const commOk = comm.toUpperCase() === "ALL" || rec.commodity.toLowerCase() === comm.toLowerCase();
    const sgOk = sg === "ALL" || rec.seasonGroup === sg;
    return commOk && sgOk;
  });

  return computeDistrictAggregates(filtered, dataset.rbkByDistrict);
}

export function queryRbks(
  dataset,
  { district = "ALL", mandal = "ALL", search = "", sort = "qty_desc", page = 1, pageSize = 30 } = {}
) {
  const dist = String(district || "ALL").trim();
  const mnd = String(mandal || "ALL").trim();
  const q = String(search || "").trim().toLowerCase();
  const sortKey = String(sort || "qty_desc").trim().toLowerCase();

  let filtered = dataset.rbkRecords.filter((r) => {
    if (dist.toUpperCase() !== "ALL" && r.district.toLowerCase() !== dist.toLowerCase()) return false;
    if (mnd.toUpperCase() !== "ALL" && r.mandal.toLowerCase() !== mnd.toLowerCase()) return false;
    if (q) {
      const hay = `${r.district} ${r.mandal} ${r.rbk} ${r.season}`.toLowerCase();
      if (!hay.includes(q)) return false;
    }
    return true;
  });

  filtered = [...filtered].sort((a, b) => {
    switch (sortKey) {
      case "farmers_desc":
        return b.farmerParticipations - a.farmerParticipations;
      case "amount_desc":
        return (b.amountRs ?? -1) - (a.amountRs ?? -1);
      case "name_asc":
        return a.rbk.localeCompare(b.rbk);
      case "qty_desc":
      default:
        return b.qtyMts - a.qtyMts;
    }
  });

  const safePage = Math.max(1, Number.parseInt(page, 10) || 1);
  const safePageSize = Math.min(5000, Math.max(1, Number.parseInt(pageSize, 10) || 30));
  const start = (safePage - 1) * safePageSize;
  const items = filtered.slice(start, start + safePageSize);

  return {
    items,
    totalCount: filtered.length,
    page: safePage,
    pageSize: safePageSize
  };
}

export function filterMandals(dataset, { district = "ALL" } = {}) {
  const dist = String(district || "ALL").trim();
  if (dist.toUpperCase() === "ALL") return dataset.mandalAggregates;
  return dataset.mandalAggregates.filter((m) => m.district.toLowerCase() === dist.toLowerCase());
}

export function buildReportSummary(dataset) {
  return {
    title: "APMARKFED Procurement Intelligence Report",
    generatedAtIso: new Date().toISOString(),
    reportingPeriod: dataset.overview.reportingPeriod,
    dataSource: "Live Shared Backend API",
    overview: dataset.overview,
    topDistricts: dataset.districtAggregates.slice(0, 10),
    topCommodities: dataset.commodityAggregates.slice(0, 10),
    seasonalTotals: dataset.seasonAggregates,
    aggregationNotes: [
      `Both attached season-wise CSVs were verified and deduplicated (${dataset.overview.duplicatesRemoved} exact duplicates removed).`,
      `Season-wise (${dataset.overview.seasonWiseDistrictCount} districts, ${dataset.overview.seasonCount} seasons) and RBK-wise (${dataset.overview.rbkDistrictCount} districts, ${dataset.overview.rbkReportingPeriod}) are separate reporting cuts and are never added together.`,
      "Farmer counts represent summed row-level participations (a farmer selling across multiple commodities or seasons may be counted in multiple rows).",
      `Blank mandal values (${dataset.overview.blankMandalRowsNormalized} RBK rows) are normalized to ${UNSPECIFIED_MANDAL}.`
    ]
  };
}
