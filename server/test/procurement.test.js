import assert from "node:assert/strict";
import { after, before, describe, it } from "node:test";
import { createApp } from "../index.js";
import { loadBundledProcurementDataset } from "../procurement/procurementStore.js";

describe("APMARKFED Procurement Store & Express API", () => {
  let server;
  let baseUrl;

  before(async () => {
    const app = createApp();
    await new Promise((resolve) => {
      server = app.listen(0, "127.0.0.1", () => {
        const addr = server.address();
        baseUrl = `http://127.0.0.1:${addr.port}`;
        resolve();
      });
    });
  });

  after(async () => {
    if (server) {
      await new Promise((resolve) => server.close(resolve));
    }
  });

  it("matches exact verified deduplicated ground-truth totals", () => {
    const ds = loadBundledProcurementDataset();
    assert.equal(ds.overview.seasonWiseRecordCount, 97);
    assert.equal(ds.overview.duplicatesRemoved, 97);
    assert.equal(ds.overview.seasonWiseDistrictCount, 17);
    assert.equal(ds.overview.commodityCount, 13);
    assert.equal(ds.overview.seasonCount, 6);
    assert.ok(Math.abs(ds.overview.seasonWiseQtyMts - 7427084.9) < 0.01);
    assert.equal(ds.overview.seasonWiseFarmerParticipations, 179862);
    assert.ok(Math.abs(ds.overview.seasonWiseAmountRs - 16665811336.75) < 0.01);

    assert.equal(ds.overview.rbkRecordCount, 2170);
    assert.equal(ds.overview.blankMandalRowsNormalized, 3);
    assert.equal(ds.overview.rbkDistrictCount, 12);
    assert.equal(ds.overview.mandalCount, 290);
    assert.equal(ds.overview.uniqueRbkCount, 1886);
    assert.ok(Math.abs(ds.overview.rbkQtyMts - 2304141.55) < 0.01);
    assert.equal(ds.overview.rbkFarmerParticipations, 54569);
    assert.ok(Math.abs(ds.overview.rbkAmountRs - 4503635782.5) < 0.01);
  });

  it("serves /healthz and all 7 /api/procurement/* endpoints", async () => {
    const health = await fetch(`${baseUrl}/healthz`).then((r) => r.json());
    assert.equal(health.status, "ok");
    assert.equal(health.seasonRecords, 97);
    assert.equal(health.rbkRecords, 2170);

    const overview = await fetch(`${baseUrl}/api/procurement/overview`).then((r) => r.json());
    assert.equal(overview.source, "LIVE_API");
    assert.equal(overview.overview.seasonWiseRecordCount, 97);

    const seasonal = await fetch(`${baseUrl}/api/procurement/seasonal`).then((r) => r.json());
    assert.equal(seasonal.records.length, 97);
    assert.equal(seasonal.aggregates.length, 6);
    assert.equal(seasonal.duplicatesRemoved, 97);

    const districts = await fetch(`${baseUrl}/api/procurement/districts?seasonGroup=KHARIF`).then((r) => r.json());
    assert.ok(districts.districts.length > 0);
    assert.equal(districts.districts[0].rank, 1);

    const rbks = await fetch(`${baseUrl}/api/procurement/rbks?page=1&pageSize=30&sort=qty_desc`).then((r) => r.json());
    assert.equal(rbks.totalCount, 2170);
    assert.equal(rbks.items.length, 30);

    const mandals = await fetch(`${baseUrl}/api/procurement/mandals?district=ANANTHAPUR`).then((r) => r.json());
    assert.ok(mandals.mandals.length > 0);

    const commodities = await fetch(`${baseUrl}/api/procurement/commodities`).then((r) => r.json());
    assert.equal(commodities.commodities.length, 13);

    const reports = await fetch(`${baseUrl}/api/procurement/reports`).then((r) => r.json());
    assert.equal(reports.report.title, "APMARKFED Procurement Intelligence Report");
    assert.equal(reports.report.overview.seasonWiseRecordCount, 97);
  });

  it("returns 503 for data.gov.in proxy when DATA_GOV_API_KEY is unset", async () => {
    const res = await fetch(`${baseUrl}/api/markets/agmarknet`);
    assert.equal(res.status, 503);
    const body = await res.json();
    assert.match(body.error, /DATA_GOV_API_KEY/i);
  });
});
