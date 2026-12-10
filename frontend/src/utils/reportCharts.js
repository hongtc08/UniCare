/**
 * Các helper thuần tính toán dữ liệu biểu đồ & xuất file báo cáo (FE2 - Sprint 9).
 */

const PERFORMANCE_STATUS_META = [
  { key: "completed", rateKey: "completedRate", label: "Hoàn tất", color: "#10b981", badgeClass: "bg-emerald-50 text-emerald-700 border-emerald-200" },
  { key: "confirmed", rateKey: null, label: "Đã xác nhận", color: "#2563eb", badgeClass: "bg-blue-50 text-blue-700 border-blue-200" },
  { key: "canceled", rateKey: "canceledRate", label: "Đã hủy", color: "#94a3b8", badgeClass: "bg-slate-100 text-slate-700 border-slate-200" },
  { key: "noShow", rateKey: "noShowRate", label: "Vắng mặt (No-Show)", color: "#e11d48", badgeClass: "bg-rose-50 text-rose-700 border-rose-200" },
];

/**
 * Tính toán các phân đoạn cho biểu đồ Donut SVG hiệu suất lịch hẹn.
 * Đảm bảo không bao giờ trả về NaN khi total = 0.
 */
export function buildDonutSegments(performance = {}, radius = 56) {
  const safePerf = performance || {};
  const counts = PERFORMANCE_STATUS_META.map((m) => Math.max(0, Number(safePerf[m.key] ?? 0) || 0));
  const computedSum = counts.reduce((acc, v) => acc + v, 0);
  const rawTotal = Number(safePerf.total ?? computedSum) || 0;
  const total = rawTotal > 0 ? rawTotal : computedSum;
  const circumference = 2 * Math.PI * radius;

  if (total <= 0) {
    return {
      total: 0,
      circumference,
      segments: PERFORMANCE_STATUS_META.map((m) => ({
        ...m,
        count: 0,
        rate: 0,
        length: 0,
        offset: 0,
      })),
    };
  }

  let accumulatedLength = 0;
  const segments = PERFORMANCE_STATUS_META.map((m, idx) => {
    const count = counts[idx];
    const explicitRate = m.rateKey && safePerf[m.rateKey] != null ? Number(safePerf[m.rateKey]) : null;
    const rate =
      explicitRate != null && Number.isFinite(explicitRate)
        ? Number(explicitRate.toFixed(1))
        : Number(((count / total) * 100).toFixed(1));
    const ratio = Math.min(1, Math.max(0, count / total));
    const length = Number((ratio * circumference).toFixed(3));
    const offset = Number((-accumulatedLength).toFixed(3));
    accumulatedLength += length;

    return {
      ...m,
      count,
      rate,
      length,
      offset,
    };
  });

  return {
    total,
    circumference: Number(circumference.toFixed(3)),
    segments,
  };
}

/**
 * Chuẩn hóa tỷ lệ % cho biểu đồ cột ngang/đứng, guard maxCount || 1 để tránh chia 0.
 */
export function buildBarScale(items = [], valueKey = "count") {
  const list = Array.isArray(items) ? items : [];
  const rawValues = list.map((item) => Math.max(0, Number(item?.[valueKey] ?? 0) || 0));
  const maxCount = Math.max(1, ...rawValues);

  return {
    maxCount: rawValues.some((v) => v > 0) ? maxCount : 0,
    items: list.map((item, idx) => {
      const value = rawValues[idx];
      const percent = value > 0 ? Number(((value / maxCount) * 100).toFixed(1)) : 0;
      return {
        ...item,
        value,
        percent,
      };
    }),
  };
}

/**
 * Tạo tên file xuất báo cáo chuẩn khớp bộ lọc.
 */
export function buildExportFilename(filters = {}, format = "excel") {
  const year = filters.year || new Date().getFullYear();
  const period =
    filters.periodType === "SEMESTER"
      ? `HK${filters.semester || 1}`
      : String(filters.month || 1).padStart(2, "0");
  const ext = format === "pdf" ? "pdf" : "xlsx";
  return `UniCare_BaoCao_${year}_${period}.${ext}`;
}

/**
 * Trích xuất thông báo lỗi từ phản hồi Axios (hỗ trợ cả trường hợp responseType: 'blob' trả JSON lỗi).
 */
export async function extractBlobErrorMessage(
  err,
  fallback = "Không xuất được báo cáo. Vui lòng thử lại."
) {
  const payload = err?.response?.data;
  if (typeof Blob !== "undefined" && payload instanceof Blob) {
    try {
      const text = await payload.text();
      if (text) {
        const parsed = JSON.parse(text);
        if (parsed?.message) return parsed.message;
      }
    } catch {
      // Bỏ qua nếu blob không phải JSON hợp lệ
    }
  }
  return err?.response?.data?.message || err?.message || fallback;
}
