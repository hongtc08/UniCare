import test from "node:test";
import assert from "node:assert/strict";
import { measurementNumber, formatMeasurement, bmiPosition } from "../src/utils/health-profile/measurements.js";
import { validateHealthDraft } from "../src/utils/health-profile/healthProfile.js";

test("missing, placeholder or malformed measurements never acquire units or BMI pointers", () => {
 for (const value of [null, undefined, "", "  ", "Chưa đo", "--", "NaN", "Infinity", NaN, Infinity, "170abc", 0, -1]) {
  assert.equal(measurementNumber(value), null);
  assert.equal(formatMeasurement(value, "cm"), "Chưa đo");
  assert.equal(bmiPosition(value), null);
 }
 assert.equal(formatMeasurement(" 170 ", "cm"), "170 cm");
 assert.equal(formatMeasurement("65.5", "kg"), "65,5 kg");
 assert.equal(bmiPosition(21), 40);
 assert.equal(bmiPosition(10), 8);
 assert.equal(bmiPosition(50), 92);
});

test("health validation rejects empty values, bounds and excessive precision in Vietnamese", () => {
 assert.deepEqual(validateHealthDraft({height:"170",weight:"65.5",bloodGroup:"O"}), {});
 for (const [height, weight] of [["", " "], ["301", "501"], ["-1", "Infinity"], ["170.55", "65.55"]]) {
  const errors=validateHealthDraft({height,weight});
  assert.ok(errors.height);assert.ok(errors.weight);
 }
 assert.ok(validateHealthDraft({height:"170",weight:"65",bloodGroup:"X"}).bloodGroup);
 assert.ok(validateHealthDraft({height:"170",weight:"65",allergies:"a".repeat(2001)}).allergies);
});
