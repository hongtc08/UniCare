/**
 * Validation rules cho Phiếu tư vấn tâm lý & Phiếu đề xuất khám chuyên sâu (FE2).
 * Đồng bộ với MedicalCheckupServiceImpl của Backend v2.2.
 */

export function isPsychologicalCheckup(checkupType) {
  if (!checkupType) return true;
  const upper = String(checkupType).trim().toUpperCase();
  return upper === "PSYCHOLOGICAL" || upper === "TU_VAN_TAM_LY" || upper === "TAM_LY";
}

export function normalizeCheckupType() {
  return "PSYCHOLOGICAL";
}

export function validateCheckupForm(formData = {}, isCompleting = false) {
  const errors = {};

  if (isCompleting) {
    if (!formData.symptoms || !formData.symptoms.trim()) {
      errors.symptoms = "Vui lòng nhập tình trạng / biểu hiện tâm lý trước khi hoàn tất";
    }
    if (!formData.diagnosisNotes || !formData.diagnosisNotes.trim()) {
      errors.diagnosisNotes = "Vui lòng nhập tóm tắt nội dung buổi tư vấn trước khi hoàn tất";
    }
    if (!formData.treatmentSuggestions || !formData.treatmentSuggestions.trim()) {
      errors.treatmentSuggestions =
        "Vui lòng nhập đề xuất hướng giải tỏa / hỗ trợ trước khi hoàn tất";
    }
  }

  return {
    isValid: Object.keys(errors).length === 0,
    errors,
  };
}

export function validateTransferForm(transferData = {}) {
  const errors = {};

  const targetHospital = transferData.targetHospital?.trim() || "";
  if (!targetHospital) {
    errors.targetHospital = "Vui lòng nhập tên cơ sở / bệnh viện chuyên khoa gợi ý";
  } else if (targetHospital.length > 150) {
    errors.targetHospital = "Tên cơ sở / bệnh viện gợi ý không được vượt quá 150 ký tự";
  }

  if (!transferData.currentCondition || !transferData.currentCondition.trim()) {
    errors.currentCondition = "Vui lòng nhập tình trạng tâm lý hiện tại của sinh viên";
  }

  if (!transferData.transferReason || !transferData.transferReason.trim()) {
    errors.transferReason = "Vui lòng nhập lý do đề xuất khám chuyên sâu";
  }

  return {
    isValid: Object.keys(errors).length === 0,
    errors,
  };
}
