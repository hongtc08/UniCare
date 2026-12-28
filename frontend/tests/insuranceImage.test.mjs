import test from "node:test";
import assert from "node:assert/strict";
import { normalizeInsuranceImageDate, normalizeInsuranceExtraction } from "../src/utils/health-profile/insuranceImage.js";
import { fromInsuranceResponse, toInsuranceRequest, validateInsuranceDraft } from "../src/utils/health-profile/insurance.js";

test("OCR normalizes all five fields and maps them to the insurance save contract", () => {
  const fields = normalizeInsuranceExtraction({cardNumber:" sv 4790123456789 ",effectiveDate:"1/1/2026",expirationDate:"31/12/2026",initialHospital:" Trạm y tế ",issueAt:" BHXH TP.HCM "});
  assert.deepEqual(fields, {cardNumber:"SV4790123456789",validFrom:"2026-01-01",validUntil:"2026-12-31",initialProvider:"Trạm y tế",issuedAt:"BHXH TP.HCM"});
  const request = toInsuranceRequest(fields, 5);
  assert.equal(request.effectiveDate,"2026-01-01");
  assert.equal(request.issueAt,"BHXH TP.HCM");
  assert.equal(validateInsuranceDraft(fields), "");
});

test("OCR rejects unsupported lengths and malformed card numbers without truncating; keeps other readable fields", () => {
  for (const cardNumber of ["01234567890", "0123456789012", "SV4790123456789012", "invalid", 1234567890]) {
    const result = normalizeInsuranceExtraction({cardNumber,effectiveDate:"2026-01-01"});
    assert.equal(result.cardNumber, "");
    assert.equal(result.validFrom, "2026-01-01");
  }
  assert.equal(normalizeInsuranceExtraction({cardNumber:"1234567890"}).cardNumber, "1234567890");
});

test("missing VssID expiry and unreadable fields remain blank, never fabricated", () => {
  assert.deepEqual(normalizeInsuranceExtraction({cardNumber:"1234567890",expirationDate:null}), {cardNumber:"1234567890",validFrom:"",validUntil:"",initialProvider:"",issuedAt:""});
  assert.equal(normalizeInsuranceExtraction({effectiveDate:"2026-12-31",expirationDate:"2026-01-01"}).validUntil, "");
  assert.equal(normalizeInsuranceExtraction({initialHospital:{name:"Invalid type"}}).initialProvider, "");
});

test("date normalization rejects invalid calendar dates and accepts supported printed dates", () => {
  for (const value of ["01012026", "2026-01-01", "1/1/2026", "01-01-2026"]) assert.equal(normalizeInsuranceImageDate(value), "2026-01-01");
  for (const value of ["31022026", "2026-02-29", "not a date", ""]) assert.equal(normalizeInsuranceImageDate(value), "");
  assert.equal(normalizeInsuranceImageDate("29022024"), "2024-02-29");
});

test("saved card image survives response normalization and update payload", () => {
  const draft=fromInsuranceResponse({id:1,cardNumber:"1234567890",cardImageUrl:"https://example.org/card.jpg"});
  assert.equal(toInsuranceRequest(draft,5).cardImageUrl,draft.cardImageUrl);
});


test("backend-supported 10, 12 and 15-character codes survive OCR, validation and save without losing leading zeroes", () => {
  for (const cardNumber of ["0123456789", "012345678901", "SV4790123456789"]) {
    const draft = normalizeInsuranceExtraction({cardNumber,effectiveDate:"2027-01-01",expirationDate:"2027-12-31",initialHospital:"Trạm y tế kiểm thử",issueAt:"BHXH kiểm thử"});
    assert.equal(draft.cardNumber, cardNumber);
    assert.equal(validateInsuranceDraft(draft), "");
    assert.equal(toInsuranceRequest(draft, 5).cardNumber, cardNumber);
  }
  assert.equal(normalizeInsuranceExtraction({cardNumber:" 0123 4567 8901 "}).cardNumber, "012345678901");
});
