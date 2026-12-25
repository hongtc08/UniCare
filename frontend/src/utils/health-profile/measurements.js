export function measurementNumber(value) {
  if (!["number", "string"].includes(typeof value) || String(value).trim() === "") return null;
  const number = Number(value);
  return Number.isFinite(number) && number > 0 ? number : null;
}

export function formatMeasurement(value, unit) {
  const number = measurementNumber(value);
  return number == null ? "Chưa đo" : `${number.toLocaleString("vi-VN")} ${unit}`;
}

export function bmiPosition(value) {
  const number = measurementNumber(value);
  return number == null ? null : Math.min(Math.max(((number - 15) / 15) * 100, 8), 92);
}
