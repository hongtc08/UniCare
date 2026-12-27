export const pendingResultMessage = "Đang chờ Phòng CTSV xác nhận kết quả";

export function canViewStudentResult(record) {
  return record?.ctsvVerified === true && record?.status === "COMPLETED";
}

// Fail closed for false, null or absent verification. Backend must enforce the
// same policy before sending data; this only prevents accidental UI disclosure.
export function studentVisibleResult(record) {
  if (canViewStudentResult(record)) return record;
  const metadata = ["id", "appointmentId", "checkupCode", "checkupType", "timelineCategory", "status", "shiftDate", "createdAt", "completedAt", "doctorName", "doctorId"];
  return { ...Object.fromEntries(metadata.filter((key) => record?.[key] != null).map((key) => [key, record[key]])), ctsvVerified: false };
}
