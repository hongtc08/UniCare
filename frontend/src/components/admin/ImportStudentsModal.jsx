import { useState, useRef } from "react";
import { createPortal } from "react-dom";
import {
  FileSpreadsheet,
  Upload,
  Download,
  X,
  CheckCircle2,
  AlertTriangle,
  Loader2,
} from "lucide-react";
import { adminApi, errorMessage } from "../../api/adminApi";

/**
 * Modal Import danh sách tài khoản Sinh viên từ file Excel (.xlsx) (UC-10.B).
 */
export default function ImportStudentsModal(props) {
  if (!props.isOpen) return null;
  return <ImportStudentsModalContent {...props} />;
}

function ImportStudentsModalContent({ onClose, onImported }) {
  const fileInputRef = useRef(null);
  const [selectedFile, setSelectedFile] = useState(null);
  const [isDragging, setIsDragging] = useState(false);
  const [downloadingTemplate, setDownloadingTemplate] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState("");
  const [result, setResult] = useState(null);

  const handleFileSelect = (file) => {
    if (!file) return;
    const lower = String(file.name || "").toLowerCase();
    if (!lower.endsWith(".xlsx")) {
      setError("Vui lòng chọn file Excel đúng định dạng .xlsx.");
      return;
    }
    setSelectedFile(file);
    setError("");
    setResult(null);
  };

  const handleDrop = (e) => {
    e.preventDefault();
    setIsDragging(false);
    const file = e.dataTransfer?.files?.[0];
    handleFileSelect(file);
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

  const handleImportSubmit = async (e) => {
    e.preventDefault();
    if (uploading || !selectedFile) return;
    try {
      setUploading(true);
      setError("");
      const res = await adminApi.importStudentsExcel(selectedFile);
      setResult(res);
      if (Number(res?.successCount ?? 0) > 0) {
        onImported?.(res);
      }
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setUploading(false);
    }
  };

  const importErrors = Array.isArray(result?.errors) ? result.errors : [];

  return createPortal(
    <div
      className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
      role="dialog"
      aria-modal="true"
      aria-labelledby="import-students-title"
    >
      <div className="bg-white rounded-2xl shadow-xl border border-slate-200/90 max-w-2xl w-full max-h-[92vh] flex flex-col overflow-hidden">
        {/* HEADER */}
        <div className="px-5 py-4 border-b border-slate-100 bg-slate-50/80 flex items-center justify-between gap-3 shrink-0">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-emerald-100 text-emerald-700 flex items-center justify-center shrink-0">
              <FileSpreadsheet className="w-5 h-5" />
            </div>
            <div>
              <h2
                id="import-students-title"
                className="text-base font-bold text-slate-800"
              >
                Import Tài khoản Sinh viên từ Excel
              </h2>
              <p className="text-xs text-slate-500">
                Hỗ trợ file .xlsx theo mẫu chuẩn của UniCare (mật khẩu mặc định: UniCare@123)
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            disabled={uploading}
            className="p-1.5 text-slate-400 hover:text-slate-600 hover:bg-slate-200/60 rounded-lg"
            aria-label="Đóng"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* BODY */}
        <form
          onSubmit={handleImportSubmit}
          className="p-5 space-y-4 overflow-y-auto flex-1 text-xs"
        >
          {/* Bước 1: Tải file mẫu */}
          <div className="p-3.5 rounded-xl bg-blue-50/70 border border-blue-200/80 flex flex-wrap items-center justify-between gap-3">
            <div className="space-y-0.5">
              <p className="font-bold text-blue-950">Bước 1: Tải file Excel mẫu (.xlsx)</p>
              <p className="text-[11px] text-blue-800">
                Các cột chuẩn: MSSV, Họ tên, Email, SĐT, Mã lớp, Ngày sinh, Giới tính.
              </p>
            </div>
            <button
              type="button"
              onClick={handleDownloadTemplate}
              disabled={downloadingTemplate}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 font-bold text-blue-700 bg-white border border-blue-300 hover:bg-blue-50 rounded-lg disabled:opacity-50"
            >
              {downloadingTemplate ? (
                <Loader2 className="w-3.5 h-3.5 animate-spin" />
              ) : (
                <Download className="w-3.5 h-3.5" />
              )}
              <span>Tải file mẫu .xlsx</span>
            </button>
          </div>

          {/* Bước 2: Chọn / Kéo thả file */}
          <div
            onDragOver={(e) => {
              e.preventDefault();
              setIsDragging(true);
            }}
            onDragLeave={() => setIsDragging(false)}
            onDrop={handleDrop}
            onClick={() => fileInputRef.current?.click()}
            className={`p-6 rounded-xl border-2 border-dashed text-center cursor-pointer transition-colors ${
              isDragging
                ? "border-blue-500 bg-blue-50/70"
                : "border-slate-300 bg-slate-50/70 hover:border-blue-400"
            }`}
          >
            <input
              ref={fileInputRef}
              type="file"
              accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
              onChange={(e) => handleFileSelect(e.target.files?.[0])}
              className="hidden"
            />
            <Upload className="w-8 h-8 mx-auto text-slate-400 mb-2" />
            {selectedFile ? (
              <div className="space-y-1">
                <p className="text-sm font-bold text-emerald-700">
                  {selectedFile.name}
                </p>
                <p className="text-[11px] text-slate-500">
                  {(selectedFile.size / 1024).toFixed(1)} KB · Bấm để chọn file khác
                </p>
              </div>
            ) : (
              <div className="space-y-1">
                <p className="text-sm font-semibold text-slate-700">
                  Kéo thả file .xlsx vào đây hoặc bấm để chọn file
                </p>
                <p className="text-[11px] text-slate-400">Chỉ hỗ trợ định dạng .xlsx</p>
              </div>
            )}
          </div>

          {error && (
            <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 flex items-start gap-2 font-medium">
              <AlertTriangle className="w-4 h-4 text-rose-600 shrink-0 mt-0.5" />
              <span>{error}</span>
            </div>
          )}

          {/* Kết quả sau khi Import */}
          {result && (
            <div className="space-y-3 pt-1">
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
                  <div className="max-h-48 overflow-y-auto">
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
            </div>
          )}

          {/* FOOTER */}
          <div className="pt-3 border-t border-slate-100 flex items-center justify-end gap-2.5">
            <button
              type="button"
              onClick={onClose}
              disabled={uploading}
              className="px-4 py-2 font-semibold text-slate-600 hover:bg-slate-100 rounded-lg"
            >
              Đóng
            </button>
            <button
              type="submit"
              disabled={!selectedFile || uploading}
              className="inline-flex items-center gap-1.5 px-4 py-2 font-bold text-white bg-emerald-600 hover:bg-emerald-700 rounded-lg disabled:opacity-50 shadow-xs"
            >
              {uploading ? (
                <>
                  <Loader2 className="w-4 h-4 animate-spin" />
                  <span>Đang import...</span>
                </>
              ) : (
                <>
                  <Upload className="w-4 h-4" />
                  <span>Tiến hành Import</span>
                </>
              )}
            </button>
          </div>
        </form>
      </div>
    </div>,
    document.body
  );
}
