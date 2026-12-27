// Preserve the expert's wording. A new line/paragraph is a visual list item;
// sentences are never guessed or rewritten into new recommendations.
export function consultationSuggestions(value) {
  if (typeof value !== "string") return [];
  return value.split(/\r?\n/).map((line) => line.replace(/^\s*(?:[-*•]\s+|\d+[.)]\s+)/, "").trim()).filter(Boolean);
}

export function consultationDoctor(record) {
  const name = record?.doctorName?.trim();
  if (!name) return "Chưa ghi nhận chuyên gia phụ trách";
  const title = record.doctorTitle?.trim();
  return title && !name.toLocaleLowerCase("vi").startsWith(title.toLocaleLowerCase("vi")) ? `${title} ${name}` : name;
}
