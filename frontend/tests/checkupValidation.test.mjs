import test from "node:test";
import assert from "node:assert/strict";
import {
  validateCheckupForm,
  validateTransferForm,
  normalizeCheckupType,
} from "../src/utils/checkupValidation.js";

test("validateCheckupForm allows empty fields in DRAFT mode", () => {
  const emptyForm = {
    checkupType: "PSYCHOLOGICAL",
    symptoms: "",
    diagnosisNotes: "",
    treatmentSuggestions: "",
  };

  const result = validateCheckupForm(emptyForm, false);
  assert.equal(result.isValid, true);
  assert.equal(Object.keys(result.errors).length, 0);
});

test("validateCheckupForm requires symptoms, diagnosisNotes, and treatmentSuggestions in COMPLETED mode", () => {
  const invalidForm = {
    checkupType: "PSYCHOLOGICAL",
    symptoms: "   ",
    diagnosisNotes: "",
    treatmentSuggestions: "  ",
  };

  const result = validateCheckupForm(invalidForm, true);
  assert.equal(result.isValid, false);
  assert.ok(result.errors.symptoms);
  assert.ok(result.errors.diagnosisNotes);
  assert.ok(result.errors.treatmentSuggestions);

  const missingTreatment = {
    checkupType: "PSYCHOLOGICAL",
    symptoms: "Lo âu kéo dài, khó ngủ trước kỳ thi",
    diagnosisNotes: "Tư vấn nhận diện tác nhân gây áp lực",
    treatmentSuggestions: "",
  };
  const missingResult = validateCheckupForm(missingTreatment, true);
  assert.equal(missingResult.isValid, false);
  assert.ok(missingResult.errors.treatmentSuggestions);

  const validForm = {
    checkupType: "PSYCHOLOGICAL",
    symptoms: "Lo âu kéo dài, mất ngủ nhẹ trước kỳ thi",
    diagnosisNotes: "Trao đổi định hướng giảm tải lịch học và điều chỉnh kỳ vọng",
    treatmentSuggestions: "Thực hành hít thở 4-7-8 mỗi tối, tái tư vấn sau 1 tuần",
  };

  const validResult = validateCheckupForm(validForm, true);
  assert.equal(validResult.isValid, true);
  assert.equal(Object.keys(validResult.errors).length, 0);
});

test("normalizeCheckupType always normalizes to PSYCHOLOGICAL in v2.2", () => {
  assert.equal(normalizeCheckupType("TU_VAN_TAM_LY"), "PSYCHOLOGICAL");
  assert.equal(normalizeCheckupType("PSYCHOLOGICAL"), "PSYCHOLOGICAL");
  assert.equal(normalizeCheckupType(), "PSYCHOLOGICAL");
});

test("validateTransferForm validates targetHospital, currentCondition and transferReason", () => {
  const invalid = validateTransferForm({});
  assert.equal(invalid.isValid, false);
  assert.ok(invalid.errors.targetHospital);
  assert.ok(invalid.errors.currentCondition);
  assert.ok(invalid.errors.transferReason);

  const tooLongHospital = validateTransferForm({
    targetHospital: "A".repeat(151),
    currentCondition: "Rối loạn giấc ngủ nặng",
    transferReason: "Cần đánh giá chuyên sâu",
  });
  assert.equal(tooLongHospital.isValid, false);
  assert.ok(tooLongHospital.errors.targetHospital);

  const valid = validateTransferForm({
    targetHospital: "Viện Sức khỏe Tâm thần",
    currentCondition: "Lo âu mức độ nặng, suy giảm tập trung kéo dài",
    transferReason: "Đề xuất thăm khám chuyên khoa Tâm thần để đánh giá chuyên sâu",
  });
  assert.equal(valid.isValid, true);
});
