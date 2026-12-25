import test from "node:test";
import assert from "node:assert/strict";
import { insuranceScanRegions, normalizeInsuranceImageDate, parseInsuranceCode } from "../src/utils/health-profile/insuranceImage.js";
import { fromInsuranceResponse, toInsuranceRequest } from "../src/utils/health-profile/insurance.js";
test("BHYT QR reads validity dates without confusing birth and entitlement dates", () => {
 assert.deepEqual(parseInsuranceCode("SV4790123456789|Name|03/04/2004|2|Address|79001|01/01/2026|31/12/2026|01/01/2029"), {cardNumber:"SV4790123456789",validFrom:"2026-01-01",validUntil:"2026-12-31"});
});
test("barcode only fills its card number; invalid or unrelated codes do not fill the form", () => {
 assert.deepEqual(parseInsuranceCode("1234567890"), {cardNumber:"1234567890"});
 assert.deepEqual(parseInsuranceCode("https://example.org"), {});
 assert.deepEqual(parseInsuranceCode("1234567890|Name|01/01/2004|2|Address|79001|31/02/2026|31/12/2026"), {cardNumber:"1234567890",validUntil:"2026-12-31"});
});
test("saved card image survives response normalization and update payload", () => {
 const draft=fromInsuranceResponse({id:1,cardNumber:"1234567890",cardImageUrl:"https://example.org/card.jpg"});
 assert.equal(toInsuranceRequest(draft,5).cardImageUrl,draft.cardImageUrl);
});

test("QR accepts compact validity dates and ISO dates for date inputs", () => {
 for (const [start, end] of [["01012026", "31122026"], ["2026-01-01", "2026-12-31"], ["1/1/2026", "31/12/2026"], ["01-01-2026", "31-12-2026"]]) {
  assert.deepEqual(parseInsuranceCode(`1234567890|Name|01012004|2|Address|79001|${start}|${end}|01012030`), {cardNumber:"1234567890",validFrom:"2026-01-01",validUntil:"2026-12-31"});
 }
});
test("rejects invalid calendar dates and never uses birth or entitlement as validity", () => {
 assert.equal(normalizeInsuranceImageDate("31022026"), "");
 assert.equal(normalizeInsuranceImageDate("2026-02-29"), "");
 assert.equal(normalizeInsuranceImageDate("29022024"), "2024-02-29");
 assert.deepEqual(parseInsuranceCode("1234567890|Name|01012004|2|Address|79001|||01012030"), {cardNumber:"1234567890"});
 assert.deepEqual(parseInsuranceCode("1234567890|Name|01012004|2|Address|79001|31122026|01012026"), {cardNumber:"1234567890",validFrom:"2026-12-31"});
});

test("a structured QR with an unsupported 17-character card retains validity for review", () => {
 const code = "SV4790123456789012|Name|01/01/2004|2|Address|79 - 001|01/01/2027|-|11/12/2026|hash|-|1|01/09/2017|issuer|$";
 assert.deepEqual(parseInsuranceCode(code), {cardNumber:"SV4790123456789012",validFrom:"2027-01-01"});
 assert.deepEqual(parseInsuranceCode("SV4790123456789012"), {});
});
test("supports 12-digit VssID personal ID BHYT QR payload and encloses portrait QR area", () => {
 const code = "080206000179|TĂNG CHẤN HỒNG|05/01/2006|1|TP.HCM|79 - 036|01/01/2027|-|23/12/2026|hash|-|4|01/01/2022|TP.HCM|$";
 assert.deepEqual(parseInsuranceCode(code), {cardNumber:"080206000179",validFrom:"2027-01-01"});
 const regions = insuranceScanRegions(899, 2000);
 assert.ok(regions.length <= 10);
 assert.ok(regions.some(({x,y,size}) => x <= 260 && x + size >= 410 && y <= 1190 && y + size >= 1345));
});
test("screenshot scan windows stay bounded and include the upper central QR area", () => {
 const regions = insuranceScanRegions(1170,2532);
 assert.deepEqual(regions[0], {x:293,y:146,size:585});
 for (const [width,height] of [[1170,2532],[2532,1170],[800,800]]) {
  const boxes=insuranceScanRegions(width,height);
  assert.ok(boxes.length <= 10);
  assert.ok(boxes.every(({x,y,size})=>x>=0&&y>=0&&x+size<=width&&y+size<=height));
 }
 assert.deepEqual(insuranceScanRegions(200,200),[]);
});
