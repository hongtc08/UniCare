import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import vm from "node:vm";

async function load(name, respond) {
  const calls = [];
  const invoke = (method) => async (...args) => {
    calls.push([method, ...args]);
    return { success: true, data: respond(...args) };
  };
  const axios = new vm.SyntheticModule(["default"], function () {
    this.setExport("default", { get: invoke("GET"), post: invoke("POST"), put: invoke("PUT") });
  });
  const source = await readFile(new URL(`../src/api/${name}.js`, import.meta.url), "utf8");
  const module = new vm.SourceTextModule(source);
  await module.link(() => axios);
  await module.evaluate();
  return { api: module.namespace[name], calls };
}

test("DASS results, AI retries and mood notes use the Sprint 7 contract", async () => {
  const { api, calls } = await load("mentalHealthApi", () => ({ id: 12, aiAnalysis: { isFallback: false } }));
  const signal = new AbortController().signal;
  const answers = Array(21).fill(0);
  await api.submit(answers);
  assert.equal((await api.result(12, signal)).aiAnalysis.isFallback, false);
  await api.reanalyze(12);
  await api.saveMood({ id: 7, moodLevel: 4, notes: " Hôm nay tốt hơn " });
  assert.deepEqual(calls, [
    ["POST", "/mental-health/dass21", { answers }],
    ["GET", "/mental-health/dass21/12", { signal }],
    ["POST", "/mental-health/dass21/12/reanalyze"],
    ["PUT", "/mental-health/mood-logs/7", { moodLevel: 4, notes: "Hôm nay tốt hơn", studyPressure: null, financialPressure: null, familyPressure: null, socialPressure: null, healthSleepPressure: null, futurePressure: null }],
  ]);
});

test("handbook sends topic and keyword and displays published articles", async () => {
  const published = { id: 1, title: "Giấc ngủ", status: "PUBLISHED" };
  const hidden = { id: 2, title: "Bản ẩn", status: "HIDDEN" };
  const { api, calls } = await load("handbookApi", (url) => url === "/handbooks" ? [published, hidden] : hidden);
  const signal = new AbortController().signal;
  assert.deepEqual(await api.list({ keyword: "giấc ngủ", topic: "SLEEP_HYGIENE" }, signal), [published]);
  assert.deepEqual(calls[0], ["GET", "/handbooks", { params: { keyword: "giấc ngủ", topic: "SLEEP_HYGIENE" }, signal }]);
  await assert.rejects(api.detail(2, signal), /Chưa tải được/);
});


test("mood API creates/edits all six aspect scores and can explicitly clear a previous score", async () => {
  const { api, calls } = await load("mentalHealthApi", () => ({ id: 12 }));
  const scores = { studyPressure: 1, financialPressure: 2, familyPressure: 3, socialPressure: 4, healthSleepPressure: 5, futurePressure: null };
  await api.saveMood({ moodLevel: 3, notes: " mẫu ", ...scores });
  await api.saveMood({ id: 12, moodLevel: 4, notes: "", ...scores, studyPressure: null });
  assert.deepEqual(calls[0], ["POST", "/mental-health/mood-logs", { moodLevel: 3, notes: "mẫu", ...scores }]);
  assert.equal(calls[1][0], "PUT");
  assert.equal(calls[1][2].studyPressure, null);
  for (const score of [0, 6, 1.5, "3", NaN]) {
    await assert.rejects(api.saveMood({ moodLevel: 4, studyPressure: score }), /số nguyên/);
  }
  assert.equal(calls.length, 2, "invalid scores never reach the server");
});
