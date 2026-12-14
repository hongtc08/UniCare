import test from "node:test";
import assert from "node:assert/strict";
import { insuranceCoverageByFaculty } from "../src/utils/reportMetrics.js";

test("faculty insurance coverage uses declared students and handles empty faculties", () => {
  assert.equal(insuranceCoverageByFaculty({ declaredCount: 75, totalStudents: 100 }), 75);
  assert.ok(Math.abs(insuranceCoverageByFaculty({ declaredCount: 1, totalStudents: 3 }) - 33.3333333333) < 1e-8);
  assert.equal(insuranceCoverageByFaculty({ declaredCount: 0, totalStudents: 0 }), 0);
});

test("missing or inconsistent faculty insurance data is not shown as zero coverage", () => {
  for (const row of [{}, { totalStudents: 100 }, { declaredCount: -1, totalStudents: 10 },
    { declaredCount: 11, totalStudents: 10 }, { declaredCount: 1, totalStudents: NaN }]) {
    assert.equal(insuranceCoverageByFaculty(row), null);
  }
});
