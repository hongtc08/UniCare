import { BHYT_CARD_PATTERN } from "./insurance.js";

export function normalizeInsuranceImageDate(value) {
  const text = String(value ?? "").trim();
  const isoMatch = text.match(/^(\d{4})-(\d{2})-(\d{2})$/);
  const localMatch = text.match(/^(\d{1,2})[/-](\d{1,2})[/-](\d{4})$/)
    || text.match(/^(\d{2})(\d{2})(\d{4})$/);
  if (!isoMatch && !localMatch) return "";
  const iso = isoMatch ? text : `${localMatch[3]}-${localMatch[2].padStart(2, "0")}-${localMatch[1].padStart(2, "0")}`;
  const date = new Date(`${iso}T00:00:00Z`);
  return Number.isFinite(date.getTime()) && date.toISOString().slice(0, 10) === iso ? iso : "";
}

export const insuranceImageFields = [
  { key: "cardNumber", label: "Mã số thẻ BHYT" },
  { key: "validFrom", label: "Ngày bắt đầu hiệu lực" },
  { key: "validUntil", label: "Ngày hết hạn" },
  { key: "initialProvider", label: "Nơi đăng ký KCB ban đầu" },
  { key: "issuedAt", label: "Nơi cấp, đổi thẻ" },
];

export function normalizeInsuranceExtraction(data = {}) {
  const text = (value) => typeof value === "string" ? value.trim() : "";
  const number = text(data.cardNumber).replace(/\s+/g, "").toUpperCase();
  const validFrom = normalizeInsuranceImageDate(data.effectiveDate);
  const validUntil = normalizeInsuranceImageDate(data.expirationDate);
  return {
    // Match the backend-supported formats and preserve leading zeroes verbatim.
    cardNumber: BHYT_CARD_PATTERN.test(number) ? number : "",
    validFrom,
    validUntil: validUntil && (!validFrom || validUntil >= validFrom) ? validUntil : "",
    initialProvider: text(data.initialHospital),
    issuedAt: text(data.issueAt),
  };
}
