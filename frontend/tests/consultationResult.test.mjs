import test from "node:test";
import assert from "node:assert/strict";
import { consultationSuggestions, consultationDoctor } from "../src/utils/consultationResult.js";
import { medicalDate } from "../src/components/medical-history/medicalHistoryDisplay.js";

test("recommendation bullets preserve the expert's text without guessing sentence boundaries", () => {
 assert.deepEqual(consultationSuggestions("1. Nghỉ giữa buổi học.\n\n- Giữ lịch ngủ.\r\n• Trao đổi với ThS. A khi cần."), ["Nghỉ giữa buổi học.","Giữ lịch ngủ.","Trao đổi với ThS. A khi cần."]);
 assert.deepEqual(consultationSuggestions("Hai câu. Cùng một đề xuất."), ["Hai câu. Cùng một đề xuất."]);
 assert.deepEqual(consultationSuggestions("  "), []);
 assert.deepEqual(consultationSuggestions(null), []);
});

test("expert identity keeps real titles and names, without inventing or duplicating them", () => {
 assert.equal(consultationDoctor({doctorName:" Nguyễn Minh Anh ",doctorTitle:" ThS. "}), "ThS. Nguyễn Minh Anh");
 assert.equal(consultationDoctor({doctorName:"ThS. Nguyễn Minh Anh",doctorTitle:"ThS."}), "ThS. Nguyễn Minh Anh");
 assert.equal(consultationDoctor({doctorName:"A"}), "A");
 assert.match(consultationDoctor({doctorTitle:"ThS."}), /Chưa ghi nhận/);
});

test("medical dates use full four-digit years and Vietnam time, including year rollover", () => {
 assert.equal(medicalDate("2026-12-29"), "29/12/2026");
 assert.equal(medicalDate("2026-12-31T18:00:00Z"), "01/01/2027");
 assert.match(medicalDate("2026-12-14T12:38:00Z",true), /19:38.*14\/12\/2026/);
 assert.equal(medicalDate("invalid"), "Chưa ghi nhận");
});
