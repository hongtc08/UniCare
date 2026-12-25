export function fromHealthResponse(data) {
  return {
    height: data?.height == null ? "" : String(data.height),
    weight: data?.weight == null ? "" : String(data.weight),
    bloodGroup: data?.bloodType ?? "",
    allergies: data?.allergies ?? "",
    conditions: data?.underlyingDiseases ?? "",
    vaccinations: data?.vaccinationHistory ?? "",
  };
}

export function toHealthRequest(profile) {
  return {
    height: Number(profile.height), weight: Number(profile.weight),
    bloodType: profile.bloodGroup || null,
    allergies: profile.allergies.trim(),
    underlyingDiseases: profile.conditions.trim(),
    vaccinationHistory: profile.vaccinations.trim(),
  };
}

export function validateHealthDraft(profile) {
  const errors = {};
  for (const [key, label, max, unit] of [["height", "Chiều cao", 300, "cm"], ["weight", "Cân nặng", 500, "kg"]]) {
    const raw = String(profile[key] ?? "").trim();
    const value = Number(raw);
    if (!raw) errors[key] = `Vui lòng nhập ${label.toLowerCase()}.`;
    else if (!Number.isFinite(value) || value < 0.1 || value > max) errors[key] = `${label} phải từ 0,1 đến ${max} ${unit}.`;
    else if (Math.abs(value * 10 - Math.round(value * 10)) > 1e-7) errors[key] = `${label} chỉ nhập tối đa một chữ số thập phân.`;
  }
  if (profile.bloodGroup && !["A", "B", "AB", "O"].includes(profile.bloodGroup)) errors.bloodGroup = "Vui lòng chọn nhóm máu hợp lệ.";
  for (const key of ["allergies", "conditions", "vaccinations"]) {
    if (String(profile[key] ?? "").length > 2000) errors[key] = "Nội dung không được vượt quá 2.000 ký tự.";
  }
  return errors;
}
