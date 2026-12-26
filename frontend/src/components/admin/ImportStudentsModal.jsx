import { useMemo, useRef, useState } from "react";
import { createPortal } from "react-dom";
import {
  AlertTriangle,
  ArrowLeft,
  CheckCircle2,
  Download,
  FileSpreadsheet,
  Loader2,
  Plus,
  Trash2,
  Upload,
  X,
} from "lucide-react";
import { adminApi, errorMessage } from "../../api/adminApi";

const PREVIEW_COLUMNS = [
  { key: "studentCode", label: "MSSV *", width: "min-w-[110px]", placeholder: "24529001", maxLength: 10 },
  { key: "fullName", label: "Họ tên *", width: "min-w-[165px]", placeholder: "Nguyễn Văn An", maxLength: 100 },
  { key: "email", label: "Email", width: "min-w-[190px]", placeholder: "mssv@gm.uit.edu.vn", maxLength: 100 },
  { key: "phoneNumber", label: "SĐT", width: "min-w-[120px]", placeholder: "0901234567", maxLength: 15 },
  { key: "classCode", label: "Mã lớp", width: "min-w-[115px]", placeholder: "KTPM2024.3", maxLength: 10 },
  { key: "dateOfBirth", label: "Ngày sinh", width: "min-w-[115px]", placeholder: "yyyy-MM-dd", maxLength: 10 },
  { key: "gender", label: "Giới tính", width: "min-w-[88px]", placeholder: "Nam / Nữ", maxLength: 10 },
  { key: "facultyCode", label: "Mã khoa", width: "min-w-[95px]", placeholder: "KTPM", maxLength: 10 },
];

let localRowCounter = 1;
function makeLocalId() {
  localRowCounter += 1;
  return `preview-row-${localRowCounter}`;
}

function getClientRowWarning(row, allRows) {
  const studentCode = String(row.studentCode || "").trim();
  const fullName = String(row.fullName || "").trim();
  const email = String(row.email || "").trim().toLowerCase();

  if (!studentCode) return "MSSV không được để trống";
  if (/\s/.test(studentCode)) return "MSSV không được chứa khoảng trắng";
  if (studentCode.length > 10) return "MSSV không được vượt quá 10 ký tự";
  if (!fullName) return "Họ tên không được để trống";
  if (email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) return "Email không đúng định dạng";

  const codeUpper = studentCode.toUpperCase();
  const dupCode = allRows.some(
    (other) => other._id !== row._id && String(other.studentCode || "").trim().toUpperCase() === codeUpper,
  );
  if (dupCode) return `Trùng MSSV '${studentCode}' trong bảng`;

  if (email) {
    const dupEmail = allRows.some(
      (other) => other._id !== row._id && String(other.email || "").trim().toLowerCase() === email,
    );
    if (dupEmail) return `Trùng Email '${email}' trong bảng`;
  }

  return "";
}

/**
 * Modal Import danh sách tài khoản Sinh viên từ file Excel (.xlsx) (UC-10.B).
 * Hỗ trợ 3 bước: Chọn file -> Xem trước & tinh chỉnh trực tiếp -> Kết quả Import.
 */
export default function ImportStudentsModal(props) {
  if (!props.isOpen) return null;
  return <ImportStudentsModalContent {...props} />;
}

function ImportStudentsModalContent({ onClose, onImported }) {
  const fileInputRef = useRef(null);
  const [step, setStep] = useState("upload"); // "upload" | "preview" | "result"
  const [selectedFile, setSelectedFile] = useState(null);
  const [isDragging, setIsDragging] = useState(false);
  const [downloadingTemplate, setDownloadingTemplate] = useState(false);
  const [previewing, setPreviewing] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState("");
  const [previewRows, setPreviewRows] = useState([]);
  const [result, setResult] = useState(null);

  const rowStatuses = useMemo(() => {
    const map = new Map();
    for (const row of previewRows) {
      const clientIssue = getClientRowWarning(row, previewRows);
      const serverIssue = row._edited ? "" : row.errorReason || "";
      const issue = clientIssue || serverIssue;
      map.set(row._id, { valid: !issue, issue });
    }
    return map;
  }, [previewRows]);

  const previewSummary = useMemo(() => {
    let validCount = 0;
    let errorCount = 0;
    for (const row of previewRows) {
      if (rowStatuses.get(row._id)?.valid) validCount += 1;
      else errorCount += 1;
    }
    return { total: previewRows.length, validCount, errorCount };
  }, [previewRows, rowStatuses]);

  const loadPreviewForFile = async (file) => {
    if (!file) return;
    const lower = String(file.name || "").toLowerCase();
    if (!lower.endsWith(".xlsx")) {
      setError("Vui lòng chọn file Excel đúng định dạng .xlsx.");
      return;
    }
    setSelectedFile(file);
    setError("");
    setResult(null);
    setPreviewing(true);
    try {
      const data = await adminApi.previewImportStudentsExcel(file);
      const rows = Array.isArray(data?.rows) ? data.rows : [];
      if (rows.length === 0) {
        setError("File Excel không có dòng dữ liệu nào.");
        return;
      }
      setPreviewRows(
        rows.map((r, idx) => ({
          _id: makeLocalId(),
          _edited: false,
          rowNumber: r.rowNumber ?? idx + 2,
          studentCode: r.studentCode ?? "",
          fullName: r.fullName ?? "",
          email: r.email ?? "",
          phoneNumber: r.phoneNumber ?? "",
          classCode: r.classCode ?? "",
          dateOfBirth: r.dateOfBirth ?? "",
          gender: r.gender ?? "",
          facultyCode: r.facultyCode ?? "",
          valid: Boolean(r.valid),
          errorReason: r.errorReason ?? "",
        })),
      );
      setStep("preview");
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setPreviewing(false);
    }
  };

  const handleDrop = (e) => {
    e.preventDefault();
    setIsDragging(false);
    const file = e.dataTransfer?.files?.[0];
    loadPreviewForFile(file);
  };

  const handleDownloadTemplate = async () => {
    if (downloadingTemplate) return;
    try {
      setDownloadingTemplate(true);
      setError("");
      const blob = await adminApi.downloadImportTemplate();
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = "UniCare_Import_SinhVien_Template.xlsx";
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(url);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setDownloadingTemplate(false);
    }
  };

  const handleCellChange = (rowId, field, value) => {
    setPreviewRows((prev) =>
      prev.map((row) =>
        row._id === rowId ? { ...row, [field]: value, _edited: true } : row,
      ),
    );
  };

  const handleAddRow = () => {
    const nextNum =
      previewRows.reduce((max, r) => Math.max(max, Number(r.rowNumber) || 1), 1) + 1;
    setPreviewRows((prev) => [
      ...prev,
      {
        _id: makeLocalId(),
        _edited: true,
        rowNumber: nextNum,
        studentCode: "",
        fullName: "",
        email: "",
        phoneNumber: "",
        classCode: "",
        dateOfBirth: "",
        gender: "",
        facultyCode: "",
        valid: false,
        errorReason: "",
      },
    ]);
  };

  const handleDeleteRow = (rowId) => {
    setPreviewRows((prev) => prev.filter((row) => row._id !== rowId));
  };

  const handleConfirmImport = async () => {
    if (uploading || previewRows.length === 0) return;
    try {
      setUploading(true);
      setError("");
      const payload = previewRows.map((row) => ({
        rowNumber: row.rowNumber,
        studentCode: String(row.studentCode || "").trim(),
        fullName: String(row.fullName || "").trim(),
        email: String(row.email || "").trim(),
        phoneNumber: String(row.phoneNumber || "").trim(),
        classCode: String(row.classCode || "").trim(),
        dateOfBirth: String(row.dateOfBirth || "").trim(),
        gender: String(row.gender || "").trim(),
        facultyCode: String(row.facultyCode || "").trim(),
      }));
      const res = await adminApi.importStudentsRows(payload);
      setResult(res);
      setStep("result");
      if (Number(res?.successCount ?? 0) > 0) {
        onImported?.(res);
      }
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setUploading(false);
    }
  };

  const handleRetryFailedRows = () => {
    const errMap = new Map(
      (Array.isArray(result?.errors) ? result.errors : []).map((errItem) => [
        errItem.rowNumber,
        errItem.reason || "Dữ liệu không hợp lệ",
      ]),
    );
    const remaining = previewRows
      .filter((row) => errMap.has(row.rowNumber))
      .map((row) => ({
        ...row,
        _edited: false,
        valid: false,
        errorReason: errMap.get(row.rowNumber),
      }));
    setPreviewRows(remaining);
    setResult(null);
    setError("");
    setStep("preview");
  };

  const importErrors = Array.isArray(result?.errors) ? result.errors : [];

  return createPortal(
    <div
      className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-3 sm:p-4 bg-slate-900/45 backdrop-blur-sm"
      role="dialog"
      aria-modal="true"
      aria-labelledby="import-students-title"
    >
      <div
        className={`bg-white/95 backdrop-blur-xl rounded-2xl shadow-2xl border border-white/90 w-full max-h-[92dvh] flex flex-col overflow-hidden transition-all ${
          step === "preview" ? "max-w-[1180px]" : "max-w-2xl"
        }`}
      >
        {/* HEADER */}
        <div className="px-5 py-4 border-b border-slate-200/80 bg-gradient-to-r from-sky-50/90 via-white to-indigo-50/70 flex items-center justify-between gap-3 shrink-0">
          <div className="flex items-center gap-3 min-w-0">
            <div className="w-10 h-10 rounded-xl bg-emerald-100 text-emerald-700 border border-emerald-200/70 flex items-center justify-center shrink-0">
              <FileSpreadsheet className="w-5 h-5" />
            </div>
            <div className="min-w-0">
              <h2
                id="import-students-title"
                className="text-base font-bold text-slate-900 truncate"
              >
                {step === "preview"
                  ? "Xem trước & Tinh chỉnh danh sách Import"
                  : step === "result"
                  ? "Kết quả Import Sinh viên"
                  : "Import Tài khoản Sinh viên từ Excel"}
              </h2>
              <p className="text-xs text-slate-500 truncate">
                {step === "preview"
                  ? `${selectedFile?.name || "Danh sách"} · Chỉnh sửa trực tiếp hoặc xóa dòng lỗi trước khi tạo tài khoản (mật khẩu mặc định: UniCare@123)`
                  : "Hỗ trợ file .xlsx theo mẫu chuẩn 8 cột của UniCare (mật khẩu mặc định: UniCare@123)"}
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            disabled={uploading || previewing}
            className="w-9 h-9 text-slate-400 hover:text-slate-700 hover:bg-slate-200/60 rounded-xl flex items-center justify-center shrink-0 cursor-pointer"
            aria-label="Đóng"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* STEP 1: UPLOAD */}
        {step === "upload" && (
          <div className="p-5 space-y-4 overflow-y-auto flex-1 text-xs">
            <div className="p-3.5 rounded-xl bg-sky-50/80 border border-sky-200/80 flex flex-wrap items-center justify-between gap-3">
              <div className="space-y-0.5">
                <p className="font-bold text-sky-950">Bước 1: Tải file Excel mẫu (.xlsx)</p>
                <p className="text-[11px] text-sky-800">
                  Các cột chuẩn: MSSV, Họ tên, Email, SĐT, Mã lớp, Ngày sinh, Giới tính, Mã khoa.
                </p>
              </div>
              <button
                type="button"
                onClick={handleDownloadTemplate}
                disabled={downloadingTemplate}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 font-bold text-sky-700 bg-white border border-sky-300 hover:bg-sky-50 rounded-xl disabled:opacity-50 cursor-pointer"
              >
                {downloadingTemplate ? (
                  <Loader2 className="w-3.5 h-3.5 animate-spin" />
                ) : (
                  <Download className="w-3.5 h-3.5" />
                )}
                <span>Tải file mẫu .xlsx</span>
              </button>
            </div>

            <label
              htmlFor="import-students-file-input"
              onDragOver={(e) => {
                e.preventDefault();
                setIsDragging(true);
              }}
              onDragLeave={() => setIsDragging(false)}
              onDrop={handleDrop}
              className={`block p-8 rounded-2xl border-2 border-dashed text-center cursor-pointer transition-all ${
                isDragging
                  ? "border-sky-500 bg-sky-50/70"
                  : "border-slate-300 bg-slate-50/60 hover:border-sky-400 hover:bg-sky-50/30"
              } ${previewing ? "pointer-events-none opacity-75" : ""}`}
            >
              <input
                id="import-students-file-input"
                ref={fileInputRef}
                type="file"
                accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                disabled={previewing}
                onChange={(e) => {
                  const file = e.target.files?.[0];
                  e.target.value = "";
                  loadPreviewForFile(file);
                }}
                className="sr-only"
              />
              {previewing ? (
                <div className="space-y-2">
                  <Loader2 className="w-8 h-8 mx-auto text-sky-600 animate-spin" />
                  <p className="text-sm font-semibold text-slate-700">
                    Đang đọc &amp; kiểm tra file Excel để xem trước...
                  </p>
                </div>
              ) : (
                <>
                  <Upload className="w-8 h-8 mx-auto text-slate-400 mb-2" />
                  <p className="text-sm font-semibold text-slate-700">
                    Kéo thả file .xlsx vào đây hoặc bấm để chọn file
                  </p>
                  <p className="text-[11px] text-slate-500 mt-1">
                    Hệ thống sẽ mở bảng xem trước để bạn kiểm tra &amp; chỉnh sửa trước khi tạo tài khoản
                  </p>
                </>
              )}
            </label>

            {error && (
              <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 flex items-start gap-2 font-medium">
                <AlertTriangle className="w-4 h-4 text-rose-600 shrink-0 mt-0.5" />
                <span>{error}</span>
              </div>
            )}

            <div className="pt-3 border-t border-slate-100 flex items-center justify-end gap-2.5">
              <button
                type="button"
                onClick={onClose}
                disabled={previewing}
                className="px-4 py-2 font-semibold text-slate-600 hover:bg-slate-100 rounded-xl cursor-pointer"
              >
                Đóng
              </button>
            </div>
          </div>
        )}

        {/* STEP 2: EDITABLE PREVIEW TABLE */}
        {step === "preview" && (
          <div className="flex flex-col flex-1 min-h-0">
            <div className="px-5 py-3 border-b border-slate-100 bg-slate-50/70 flex flex-wrap items-center justify-between gap-3 shrink-0 text-xs">
              <div className="flex flex-wrap items-center gap-2">
                <span className="px-2.5 py-1 rounded-full bg-white border border-slate-200 font-semibold text-slate-700 tabular-nums">
                  Tổng số: {previewSummary.total}
                </span>
                <span className="px-2.5 py-1 rounded-full bg-emerald-50 border border-emerald-200 font-semibold text-emerald-700 tabular-nums">
                  Hợp lệ: {previewSummary.validCount}
                </span>
                <span
                  className={`px-2.5 py-1 rounded-full border font-semibold tabular-nums ${
                    previewSummary.errorCount > 0
                      ? "bg-rose-50 border-rose-200 text-rose-700"
                      : "bg-slate-50 border-slate-200 text-slate-500"
                  }`}
                >
                  Cần kiểm tra: {previewSummary.errorCount}
                </span>
              </div>

              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={handleAddRow}
                  disabled={uploading}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 font-semibold text-sky-700 bg-white border border-sky-200 hover:bg-sky-50 rounded-xl cursor-pointer disabled:opacity-50"
                >
                  <Plus className="w-3.5 h-3.5" />
                  <span>Thêm dòng</span>
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setStep("upload");
                    setError("");
                  }}
                  disabled={uploading}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 font-semibold text-slate-700 bg-white border border-slate-200 hover:bg-slate-100 rounded-xl cursor-pointer disabled:opacity-50"
                >
                  <ArrowLeft className="w-3.5 h-3.5" />
                  <span>Chọn file khác</span>
                </button>
              </div>
            </div>

            {error && (
              <div className="mx-5 mt-3 p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 flex items-start gap-2 text-xs font-medium shrink-0">
                <AlertTriangle className="w-4 h-4 text-rose-600 shrink-0 mt-0.5" />
                <span>{error}</span>
              </div>
            )}

            <div className="flex-1 overflow-auto p-4">
              {previewRows.length === 0 ? (
                <div className="p-10 text-center text-sm text-slate-500">
                  Chưa còn dòng dữ liệu nào. Bấm <strong>Thêm dòng</strong> hoặc <strong>Chọn file khác</strong>.
                </div>
              ) : (
                <div className="border border-slate-200/90 rounded-2xl overflow-x-auto bg-white">
                  <table className="w-full text-left border-collapse text-xs">
                    <thead>
                      <tr className="bg-sky-50/75 border-b border-slate-200 text-[11px] font-bold uppercase tracking-wider text-slate-600">
                        <th className="px-2.5 py-2.5 text-center w-12">Dòng</th>
                        {PREVIEW_COLUMNS.map((col) => (
                          <th key={col.key} className={`px-2 py-2.5 ${col.width}`}>
                            {col.label}
                          </th>
                        ))}
                        <th className="px-2.5 py-2.5 min-w-[165px]">Trạng thái</th>
                        <th className="px-2 py-2.5 text-center w-12">Xóa</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {previewRows.map((row) => {
                        const status = rowStatuses.get(row._id) || { valid: true, issue: "" };
                        return (
                          <tr
                            key={row._id}
                            className={
                              status.valid
                                ? "hover:bg-slate-50/70"
                                : "bg-rose-50/55 hover:bg-rose-50/80"
                            }
                          >
                            <td className="px-2.5 py-2 text-center font-mono text-slate-500 tabular-nums">
                              #{row.rowNumber}
                            </td>
                            {PREVIEW_COLUMNS.map((col) => (
                              <td key={col.key} className="px-1.5 py-1.5">
                                <input
                                  type="text"
                                  value={row[col.key]}
                                  maxLength={col.maxLength}
                                  placeholder={col.placeholder}
                                  aria-label={`${col.label} dòng ${row.rowNumber}`}
                                  onChange={(e) => handleCellChange(row._id, col.key, e.target.value)}
                                  className={`w-full h-8 px-2 rounded-lg border text-xs bg-white text-slate-800 focus:outline-none focus:ring-2 focus:ring-sky-500/20 focus:border-sky-500 ${
                                    status.valid ? "border-slate-200" : "border-rose-200"
                                  }`}
                                />
                              </td>
                            ))}
                            <td className="px-2.5 py-2">
                              {status.valid ? (
                                <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-emerald-50 border border-emerald-200 text-emerald-700 font-semibold whitespace-nowrap">
                                  <CheckCircle2 className="w-3 h-3 shrink-0" />
                                  <span>{row._edited ? "Đã sửa · Hợp lệ" : "Hợp lệ"}</span>
                                </span>
                              ) : (
                                <span
                                  className="inline-flex items-start gap-1 text-[11px] font-medium text-rose-700 leading-snug"
                                  title={status.issue}
                                >
                                  <AlertTriangle className="w-3.5 h-3.5 shrink-0 mt-0.5 text-rose-600" />
                                  <span className="line-clamp-2">{status.issue}</span>
                                </span>
                              )}
                            </td>
                            <td className="px-2 py-1.5 text-center">
                              <button
                                type="button"
                                onClick={() => handleDeleteRow(row._id)}
                                disabled={uploading}
                                aria-label={`Xóa dòng ${row.rowNumber}`}
                                className="p-1.5 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 cursor-pointer disabled:opacity-50"
                              >
                                <Trash2 className="w-3.5 h-3.5" />
                              </button>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            <div className="px-5 py-3.5 border-t border-slate-200/80 bg-slate-50/70 flex flex-wrap items-center justify-between gap-2.5 shrink-0 text-xs">
              <p className="text-slate-500">
                Các dòng hợp lệ sẽ được tạo độc lập; nếu có dòng lỗi phía server, các dòng đúng vẫn được lưu thành công.
              </p>
              <div className="flex items-center gap-2.5 ml-auto">
                <button
                  type="button"
                  onClick={onClose}
                  disabled={uploading}
                  className="px-4 py-2 font-semibold text-slate-600 hover:bg-slate-200/60 rounded-xl cursor-pointer"
                >
                  Hủy
                </button>
                <button
                  type="button"
                  onClick={handleConfirmImport}
                  disabled={previewRows.length === 0 || uploading}
                  className="inline-flex items-center gap-1.5 px-4 py-2 font-bold text-white bg-gradient-to-r from-[#0284c7] to-[#4f46e5] hover:brightness-105 rounded-xl shadow-sm disabled:opacity-50 cursor-pointer"
                >
                  {uploading ? (
                    <>
                      <Loader2 className="w-4 h-4 animate-spin" />
                      <span>Đang import...</span>
                    </>
                  ) : (
                    <>
                      <CheckCircle2 className="w-4 h-4" />
                      <span>Xác nhận Import ({previewRows.length} sinh viên)</span>
                    </>
                  )}
                </button>
              </div>
            </div>
          </div>
        )}

        {/* STEP 3: RESULT */}
        {step === "result" && result && (
          <div className="p-5 space-y-4 overflow-y-auto flex-1 text-xs">
            <div className="grid grid-cols-3 gap-3 text-center">
              <div className="p-3 rounded-xl bg-slate-50 border border-slate-200">
                <span className="text-[11px] text-slate-500 block">Tổng số dòng</span>
                <strong className="text-lg font-bold text-slate-900">
                  {result.totalRows ?? 0}
                </strong>
              </div>
              <div className="p-3 rounded-xl bg-emerald-50 border border-emerald-200">
                <span className="text-[11px] text-emerald-700 block">Thành công</span>
                <strong className="text-lg font-bold text-emerald-700">
                  {result.successCount ?? 0}
                </strong>
              </div>
              <div className="p-3 rounded-xl bg-rose-50 border border-rose-200">
                <span className="text-[11px] text-rose-700 block">Dòng lỗi</span>
                <strong className="text-lg font-bold text-rose-700">
                  {result.errorCount ?? importErrors.length}
                </strong>
              </div>
            </div>

            {Number(result.successCount ?? 0) > 0 && (
              <div className="p-3 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 flex items-center gap-2 font-medium">
                <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
                <span>
                  Đã tạo thành công {result.successCount} tài khoản sinh viên và tự động cập nhật bảng tài khoản.
                </span>
              </div>
            )}

            {importErrors.length > 0 && (
              <div className="border border-rose-200 rounded-xl overflow-hidden">
                <div className="px-3.5 py-2 bg-rose-50 border-b border-rose-200 font-bold text-rose-800">
                  Chi tiết các dòng lỗi ({importErrors.length})
                </div>
                <div className="max-h-52 overflow-y-auto">
                  <table className="w-full text-left border-collapse">
                    <thead>
                      <tr className="bg-slate-50 border-b border-slate-200 text-[11px] text-slate-500">
                        <th className="px-3 py-2 w-20">Dòng</th>
                        <th className="px-3 py-2 w-32">MSSV</th>
                        <th className="px-3 py-2">Lý do lỗi</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {importErrors.map((errItem, idx) => (
                        <tr key={`${errItem.rowNumber}-${idx}`}>
                          <td className="px-3 py-2 font-mono font-semibold text-slate-700">
                            #{errItem.rowNumber ?? "—"}
                          </td>
                          <td className="px-3 py-2 font-mono text-slate-700">
                            {errItem.studentCode || "—"}
                          </td>
                          <td className="px-3 py-2 text-rose-700">
                            {errItem.reason || "Dữ liệu không hợp lệ"}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            )}

            <div className="pt-3 border-t border-slate-100 flex items-center justify-end gap-2.5">
              {importErrors.length > 0 && (
                <button
                  type="button"
                  onClick={handleRetryFailedRows}
                  className="px-4 py-2 font-semibold text-sky-700 bg-sky-50 border border-sky-200 hover:bg-sky-100 rounded-xl cursor-pointer"
                >
                  Sửa các dòng lỗi ({importErrors.length})
                </button>
              )}
              <button
                type="button"
                onClick={onClose}
                className="px-4 py-2 font-bold text-white bg-slate-800 hover:bg-slate-900 rounded-xl cursor-pointer"
              >
                Hoàn tất
              </button>
            </div>
          </div>
        )}
      </div>
    </div>,
    document.body,
  );
}
