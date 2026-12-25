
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
// BHXH payload: card|name|birth|gender|address|provider|start|end|...
// Do not treat the date of birth or the five-year entitlement date as validity dates.
export function parseInsuranceCode(value) {
  const fields = String(value || "").trim().split("|").map((part) => part.trim());
  const cardNumber = fields[0]?.replace(/\s+/g, "").toUpperCase();
  const supportedCard = /^(?:\d{10}|\d{12}|[A-Z]{2}\d{13})$/.test(cardNumber);
  // Preserve an unusual card number in a structured BHYT payload for review.
  // Validation still blocks saving it; never truncate it or discard the other fields.
  if (!supportedCard && !(fields.length >= 8 && /^[A-Z]{2}\d{10,18}$/.test(cardNumber))) return {};
  const validFrom = normalizeInsuranceImageDate(fields[6]);
  const validUntil = normalizeInsuranceImageDate(fields[7]);
  return { cardNumber, ...(validFrom ? { validFrom } : {}), ...(validUntil && (!validFrom || validUntil >= validFrom) ? { validUntil } : {}) };
}

export function insuranceScanRegions(width, height) {
  const side = Math.floor(Math.min(width, height) / 2);
  if (side < 160) return [];
  const regions = [];
  const add = (x, y) => {
    x = Math.round(Math.max(0, Math.min(width - side, x)));
    y = Math.round(Math.max(0, Math.min(height - side, y)));
    if (!regions.some((region) => region.x === x && region.y === y)) regions.push({ x, y, size: side });
  };
  // Prefer the central upper area of phone screenshots, then overlapping tiles.
  add((width - side) / 2, side / 4);
  const yPositions = height > width * 1.5
    ? [Math.round((height - side) * 0.3), Math.round((height - side) * 0.5), Math.round((height - side) * 0.68)]
    : [0, (height - side) / 2, height - side];
  for (const y of yPositions) {
    for (const x of [0, (width - side) / 2, width - side]) add(x, y);
  }
  return regions;
}

export async function scanInsuranceImage(file) {
  const url = URL.createObjectURL(file);
  try {
    const [{ BrowserMultiFormatReader }, { DecodeHintType }] = await Promise.all([
      import("@zxing/browser"), import("@zxing/library"),
    ]);
    const reader = new BrowserMultiFormatReader(new Map([[DecodeHintType.TRY_HARDER, true]]));
    const image = new Image();
    image.src = url;
    await image.decode();
    const canvas = document.createElement("canvas");
    const context = canvas.getContext("2d");
    if (!context) throw new Error("Trình duyệt không hỗ trợ đọc ảnh QR.");
    const regions = [{ x: 0, y: 0, width: image.naturalWidth, height: image.naturalHeight },
      ...insuranceScanRegions(image.naturalWidth, image.naturalHeight).map(({ x, y, size }) => ({ x, y, width: size, height: size }))];
    for (const region of regions) {
      const scale = Math.min(1, 1800 / Math.max(region.width, region.height));
      canvas.width = Math.round(region.width * scale);
      canvas.height = Math.round(region.height * scale);
      context.drawImage(image, region.x, region.y, region.width, region.height, 0, 0, canvas.width, canvas.height);
      let result;
      try { result = reader.decodeFromCanvas(canvas); } catch { continue; }
      const parsed = parseInsuranceCode(result.getText());
      if (Object.keys(parsed).length) return parsed;
    }
    throw new Error("Chưa tìm thấy QR/mã vạch BHYT đọc được trong ảnh.");
  } finally { URL.revokeObjectURL(url); }
}
