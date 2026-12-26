import { useState } from "react";
import { createPortal } from "react-dom";
import {
  AlertCircle,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Search,
  UserRound,
  X,
} from "lucide-react";
import Modal from "../Modal";
import GlassSelect from "../common/GlassSelect";
import { errorMessage } from "../../api/adminApi";

export function PageHeading({ title, description, action }) {
  return (
    <div className="page-heading">
      <div>
        <h1>{title}</h1>
        <p>{description}</p>
      </div>
      {action}
    </div>
  );
}

export function Feedback({ message, error = false }) {
  if (!message) return null;
  return (
    <div
      className={`feedback ${error ? "feedback-error" : "feedback-success"}`}
      role={error ? "alert" : "status"}
    >
      {error ? <AlertCircle size={18} /> : <CheckCircle2 size={18} />}
      <span>{message}</span>
    </div>
  );
}

export function SearchField({ value, onChange, placeholder }) {
  return (
    <label className="search-field">
      <Search size={18} />
      <input
        type="search"
        aria-label={placeholder}
        placeholder={placeholder}
        value={value}
        onChange={(event) => onChange(event.target.value)}
      />
    </label>
  );
}

export function DataTable({
  columns,
  records,
  loading,
  error,
  onRetry,
  emptyText = "Thử thay đổi từ khóa hoặc bộ lọc.",
  page,
  onPageChange,
  pageSize = 6,
}) {
  const totalPages = Math.max(1, Math.ceil(records.length / pageSize));
  const currentPage = Math.min(page, totalPages);
  const start = (currentPage - 1) * pageSize;

  if (loading)
    return (
      <div className="table-state" role="status">
        Đang tải dữ liệu…
      </div>
    );
  if (error)
    return (
      <div className="table-state">
        <Feedback error message={error} />
        <button className="button secondary" onClick={onRetry}>
          Thử lại
        </button>
      </div>
    );

  return (
    <>
      <p className="table-scroll-hint">
        Cuộn ngang bảng để xem đầy đủ và thao tác.
      </p>
      <div
        className="table-scroll"
        role="region"
        aria-label="Bảng dữ liệu, cuộn ngang để xem thêm"
        tabIndex={0}
      >
        <table className="w-full text-left border-collapse text-sm">
          <thead>
            <tr className="bg-slate-100/90 border-y border-slate-200/80">
              {columns.map((column) => (
                <th
                  key={column.key}
                  scope="col"
                  className="px-5 py-3.5 text-xs font-semibold uppercase tracking-wider text-slate-500 whitespace-nowrap"
                >
                  {column.label}
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {records.slice(start, start + pageSize).map((record) => (
              <tr key={record.id} className="hover:bg-slate-50/80 transition-colors">
                {columns.map((column) => (
                  <td key={column.key} className="px-5 py-3.5 text-sm text-slate-700 align-middle">
                    {column.render
                      ? column.render(record)
                      : record[column.key] || "—"}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {records.length === 0 && (
        <div className="table-state">
          <Search size={28} />
          <h3>Không tìm thấy dữ liệu</h3>
          <p>{emptyText}</p>
        </div>
      )}
      <div className="table-footer">
        <span>
          {records.length
            ? `${start + 1}–${Math.min(start + pageSize, records.length)}`
            : "0"}{" "}
          trên {records.length} bản ghi
        </span>
        <div className="pagination">
          <button
            className="icon-button"
            aria-label="Trang trước"
            disabled={currentPage === 1}
            onClick={() => onPageChange(currentPage - 1)}
          >
            <ChevronLeft size={18} />
          </button>
          <span>
            Trang {currentPage} / {totalPages}
          </span>
          <button
            className="icon-button"
            aria-label="Trang sau"
            disabled={currentPage === totalPages}
            onClick={() => onPageChange(currentPage + 1)}
          >
            <ChevronRight size={18} />
          </button>
        </div>
      </div>
    </>
  );
}

export function RecordForm({
  title,
  fields,
  initialValues,
  validate,
  onSave,
  onClose,
  submitLabel = "Lưu thay đổi",
  submitDisabled = false,
  note,
}) {
  const [values, setValues] = useState(initialValues);
  const activeFields = typeof fields === "function" ? fields(values) : fields;
  const [error, setError] = useState("");
  const [fieldErrors, setFieldErrors] = useState({});
  const [busy, setBusy] = useState(false);

  async function submit(event) {
    event.preventDefault();
    if (busy || submitDisabled) return;
    const cleaned = Object.fromEntries(
      Object.entries({
        ...values,
        ...Object.fromEntries(activeFields.map((field) => [field.name, values[field.name] ?? field.defaultValue ?? ""])),
      }).map(([key, value]) => [
        key,
        typeof value === "string" ? value.trim() : value,
      ]),
    );
    if (typeof validate === "function") {
      const nextFieldErrors = validate(cleaned, activeFields) || {};
      if (Object.keys(nextFieldErrors).length > 0) {
        setFieldErrors(nextFieldErrors);
        setError("Vui lòng kiểm tra lại các trường thông tin được đánh dấu.");
        return;
      }
      setFieldErrors({});
    }
    if (
      activeFields.some(
        (field) => !field.optional && !field.disabled && !String(cleaned[field.name] ?? "").trim(),
      )
    ) {
      setError("Vui lòng điền đầy đủ các trường bắt buộc.");
      return;
    }
    const invalidLength = activeFields.find((field) => !field.disabled && field.minLength && String(cleaned[field.name] ?? "").length < field.minLength);
    if (invalidLength) {
      setError(`${invalidLength.label} phải có ít nhất ${invalidLength.minLength} ký tự.`);
      return;
    }
    setBusy(true);
    setError("");
    try {
      await onSave(cleaned);
      onClose();
    } catch (cause) {
      setError(errorMessage(cause));
    } finally {
      setBusy(false);
    }
  }

  return createPortal(
    <div
      className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
      role="dialog"
      aria-modal="true"
      onClick={(e) => {
        if (e.target === e.currentTarget && !busy) onClose();
      }}
    >
      <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-xl w-full max-h-[92vh] flex flex-col overflow-hidden">
        <div className="px-6 py-4 bg-slate-50/90 border-b border-slate-200/80 flex items-center justify-between gap-3 shrink-0">
          <div className="flex items-center gap-3">
            <div className="w-9 h-9 rounded-xl bg-white border border-blue-100 text-blue-600 shadow-xs flex items-center justify-center shrink-0">
              <UserRound className="w-5 h-5" />
            </div>
            <h2 className="text-base font-bold text-slate-900 m-0">{title}</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={busy}
            className="w-9 h-9 text-slate-400 hover:text-slate-700 hover:bg-slate-200/60 rounded-lg flex items-center justify-center transition-colors disabled:opacity-50"
            aria-label="Đóng"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <form
          onSubmit={submit}
          noValidate={typeof validate === "function"}
          className="flex flex-col flex-1 min-h-0 overflow-hidden"
        >
          <div className="p-6 space-y-4 overflow-y-auto flex-1 min-h-0">
            {note && (
              <p className="p-3 rounded-xl bg-blue-50/70 border border-blue-100 text-xs text-blue-800 leading-relaxed m-0">
                {note}
              </p>
            )}
            <Feedback error message={error} />

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              {activeFields.map((field) => {
                const fieldErr = fieldErrors[field.name];
                const attributes = {
                  name: field.name,
                  id: `record-field-${field.name}`,
                  "aria-invalid": Boolean(fieldErr),
                  "aria-describedby": fieldErr ? `record-field-${field.name}-error` : undefined,
                  value: values[field.name] ?? field.defaultValue ?? "",
                  required: !field.optional && !field.disabled,
                  disabled: busy || field.disabled,
                  maxLength: field.maxLength || 500,
                  minLength: field.minLength,
                  onChange: (event) => {
                    const nextVal = event.target.value;
                    setValues((current) => ({
                      ...current,
                      [field.name]: nextVal,
                    }));
                    if (fieldErr) {
                      setFieldErrors((prev) => {
                        const copy = { ...prev };
                        delete copy[field.name];
                        return copy;
                      });
                    }
                  },
                  className: `w-full h-10 px-3 text-sm bg-white border rounded-xl text-slate-900 focus:outline-none focus:ring-2 disabled:bg-slate-100 disabled:text-slate-500 disabled:cursor-not-allowed ${
                    fieldErr
                      ? "border-rose-400 focus:border-rose-500 focus:ring-rose-500/20"
                      : "border-slate-300 focus:border-blue-600 focus:ring-blue-500/20"
                  }`,
                };
                return (
                  <label
                    className={`block ${field.multiline ? "sm:col-span-2" : ""}`}
                    key={field.name}
                  >
                    <span className="block text-xs font-semibold text-slate-700 mb-1.5">
                      {field.label}{" "}
                      {!field.optional && !field.disabled && (
                        <span className="text-red-500">*</span>
                      )}
                    </span>
                    {field.options ? (
                      <GlassSelect
                        id={attributes.id}
                        name={attributes.name}
                        value={attributes.value}
                        onChange={attributes.onChange}
                        disabled={attributes.disabled}
                        required={attributes.required}
                        aria-invalid={attributes["aria-invalid"]}
                        aria-describedby={attributes["aria-describedby"]}
                        className={`w-full h-10 ${fieldErr ? "border-rose-400" : ""}`}
                      >
                        {!field.hidePlaceholder && (
                          <option value="">Chọn {field.label.toLowerCase()}</option>
                        )}
                        {field.options.map((option) => (
                          <option key={option.value} value={option.value}>
                            {option.label}
                          </option>
                        ))}
                      </GlassSelect>
                    ) : field.multiline ? (
                      <textarea
                        {...attributes}
                        rows={3}
                        className="w-full p-3 text-sm bg-white border border-slate-300 rounded-xl text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600 disabled:bg-slate-100"
                      />
                    ) : (
                      <input {...attributes} type={field.type} autoComplete="off" />
                    )}
                    {fieldErr && (
                      <span id={`record-field-${field.name}-error`} role="alert" className="block mt-1 text-xs font-medium text-rose-600">
                        {fieldErr}
                      </span>
                    )}
                  </label>
                );
              })}
            </div>
          </div>

          <div className="px-6 py-4 bg-slate-50/80 border-t border-slate-200/80 flex items-center justify-end gap-2.5 shrink-0">
            <button
              type="button"
              className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl transition-colors disabled:opacity-50"
              disabled={busy}
              onClick={onClose}
            >
              Hủy
            </button>
            <button
              type="submit"
              className="h-10 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta transition-all disabled:opacity-50"
              disabled={busy || submitDisabled}
            >
              {busy ? "Đang lưu…" : submitLabel}
            </button>
          </div>
        </form>
      </div>
    </div>,
    document.body
  );
}

export function ConfirmAction({
  title,
  description,
  confirmLabel,
  onConfirm,
  onClose,
  danger = false,
}) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function confirm() {
    setBusy(true);
    setError("");
    try {
      await onConfirm();
      onClose();
    } catch (cause) {
      setError(errorMessage(cause));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal isOpen title={title} onClose={onClose} busy={busy}>
      <p className="confirmation-copy">{description}</p>
      <Feedback error message={error} />
      <div className="dialog-actions">
        <button
          className="button secondary"
          onClick={onClose}
          disabled={busy}
          autoFocus
        >
          Hủy
        </button>
        <button
          className={`button ${danger ? "danger" : "primary"}`}
          onClick={confirm}
          disabled={busy}
        >
          {busy ? "Đang xử lý…" : confirmLabel}
        </button>
      </div>
    </Modal>
  );
}
