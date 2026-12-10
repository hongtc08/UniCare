import test from "node:test";
import assert from "node:assert/strict";
import {
  buildDonutSegments,
  buildBarScale,
  buildExportFilename,
  extractBlobErrorMessage,
} from "../src/utils/reportCharts.js";

test("buildDonutSegments handles total = 0 safely without NaN", () => {
  const result = buildDonutSegments({
    total: 0,
    completed: 0,
    confirmed: 0,
    canceled: 0,
    noShow: 0,
  });

  assert.equal(result.total, 0);
  assert.equal(result.segments.length, 4);
  for (const seg of result.segments) {
    assert.equal(seg.count, 0);
    assert.equal(seg.rate, 0);
    assert.equal(seg.length, 0);
    assert.equal(seg.offset, 0);
    assert.ok(!Number.isNaN(seg.length));
    assert.ok(!Number.isNaN(seg.offset));
  }
});

test("buildDonutSegments computes segments and rates accurately for non-zero data", () => {
  const result = buildDonutSegments({
    total: 200,
    completed: 140,
    confirmed: 20,
    canceled: 24,
    noShow: 16,
    completedRate: 70,
    canceledRate: 12,
    noShowRate: 8,
  });

  assert.equal(result.total, 200);
  const completedSeg = result.segments.find((s) => s.key === "completed");
  const confirmedSeg = result.segments.find((s) => s.key === "confirmed");
  const noShowSeg = result.segments.find((s) => s.key === "noShow");

  assert.equal(completedSeg.rate, 70);
  assert.equal(confirmedSeg.rate, 10);
  assert.equal(noShowSeg.rate, 8);

  const sumLengths = result.segments.reduce((acc, s) => acc + s.length, 0);
  assert.ok(Math.abs(sumLengths - result.circumference) < 0.05);
});

test("buildBarScale handles empty arrays and all-zero counts safely", () => {
  assert.deepEqual(buildBarScale([]), { maxCount: 0, items: [] });

  const zeroScaled = buildBarScale([{ facultyName: "CNTT", count: 0 }]);
  assert.equal(zeroScaled.maxCount, 0);
  assert.equal(zeroScaled.items[0].percent, 0);

  const scaled = buildBarScale([
    { facultyName: "CNTT", count: 8 },
    { facultyName: "Kinh tế", count: 4 },
  ]);
  assert.equal(scaled.maxCount, 8);
  assert.equal(scaled.items[0].percent, 100);
  assert.equal(scaled.items[1].percent, 50);
});

test("buildExportFilename formats MONTH and SEMESTER filenames properly", () => {
  assert.equal(
    buildExportFilename({ periodType: "MONTH", year: 2026, month: 5 }, "excel"),
    "UniCare_BaoCao_2026_05.xlsx"
  );
  assert.equal(
    buildExportFilename({ periodType: "SEMESTER", year: 2026, semester: 2 }, "pdf"),
    "UniCare_BaoCao_2026_HK2.pdf"
  );
});

test("extractBlobErrorMessage extracts JSON message from Blob responses", async () => {
  const errorBlob = new Blob(
    [JSON.stringify({ success: false, message: "Không có dữ liệu trong học kỳ này." })],
    { type: "application/json" }
  );
  const msg = await extractBlobErrorMessage({ response: { data: errorBlob } });
  assert.equal(msg, "Không có dữ liệu trong học kỳ này.");

  const fallbackMsg = await extractBlobErrorMessage(
    { message: "Network Error" },
    "Lỗi mặc định"
  );
  assert.equal(fallbackMsg, "Network Error");
});
