import test from "node:test";
import assert from "node:assert/strict";
import { averagePressures, pressureValues } from "../src/utils/moodPressures.js";
import { canViewStudentResult, studentVisibleResult } from "../src/utils/studentResults.js";

test("aspect averages exclude missing legacy values instead of lowering them to zero", () => {
  const rows = averagePressures([{studyPressure:5, familyPressure:1}, {studyPressure:2,financialPressure:4}, {studyPressure:null,familyPressure:3}, {studyPressure:0,futurePressure:6}, {studyPressure:"5"}]);
  assert.equal(rows.length,6);
  assert.equal(rows[0].average,3.5);
  assert.equal(rows[0].count,2);
  assert.equal(rows[1].average,4);
  assert.equal(rows[2].average,2);
  assert.equal(rows[3].average,null);
  assert.ok(averagePressures([]).every(({average,count})=>average===null && count===0));
});

test("legacy and partial logs can be edited without inventing aspect scores", () => {
  assert.ok(Object.values(pressureValues(null)).every(value=>value===null));
  const draft=pressureValues({studyPressure:3,financialPressure:0,futurePressure:5});
  assert.equal(draft.studyPressure,3);
  assert.equal(draft.financialPressure,null);
  assert.equal(draft.futurePressure,5);
});

test("only explicitly verified completed results are visible; pending payload is metadata only", () => {
  const clinical={id:1,appointmentId:21,status:"COMPLETED",doctorName:"Chuyên gia kiểm thử",symptoms:"hidden",diagnosisNotes:"hidden",treatmentSuggestions:"hidden",schoolSupportSuggestion:"hidden",transferRecord:{id:5},prescriptions:[{id:8}],futureClinicalField:"hidden"};
  for (const ctsvVerified of [false,null,undefined,"true",1]) {
    const record={...clinical,ctsvVerified};
    assert.equal(canViewStudentResult(record),false);
    assert.deepEqual(studentVisibleResult(record), {id:1,appointmentId:21,status:"COMPLETED",doctorName:"Chuyên gia kiểm thử",ctsvVerified:false});
  }
  assert.equal(canViewStudentResult({...clinical,status:"DRAFT",ctsvVerified:true}),false);
  const approved={...clinical,ctsvVerified:true};
  assert.equal(studentVisibleResult(approved),approved);
  assert.equal(canViewStudentResult(null),false);
});
