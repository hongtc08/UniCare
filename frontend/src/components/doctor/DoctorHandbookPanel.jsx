import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  AlertCircle,
  BookOpen,
  Check,
  CheckCircle2,
  ChevronDown,
  Clock3,
  ImagePlus,
  Loader2,
  PenSquare,
  Plus,
  RefreshCw,
  Send,
  XCircle,
} from "lucide-react";
import { handbookApi } from "../../api/handbookApi";
import {
  extractPlainExcerpt,
  uploadOrCompressHandbookImage,
} from "../../utils/handbookImageHelper";
import Modal from "../Modal";

const TOPIC_OPTIONS = [
  { value: "STRESS_MANAGEMENT", label: "Quản lý căng thẳng" },
  { value: "RELAXATION", label: "Thư giãn" },
  { value: "SLEEP_HYGIENE", label: "Cải thiện giấc ngủ" },
  { value: "ANXIETY_COPING", label: "Đối phó lo âu" },
  { value: "EMOTION_BALANCE", label: "Cân bằng cảm xúc" },
];

const TOPIC_LABEL_MAP = Object.fromEntries(TOPIC_OPTIONS.map((item) => [item.value, item.label]));

const STATUS_META = {
  PENDING: {
    label: "Chờ CTSV duyệt",
    badgeClass: "bg-amber-50 text-amber-800 border-amber-200",
    Icon: Clock3,
  },
  PUBLISHED: {
    label: "Đã xuất bản",
    badgeClass: "bg-emerald-50 text-emerald-700 border-emerald-200",
    Icon: CheckCircle2,
  },
  REJECTED: {
    label: "Bị từ chối",
    badgeClass: "bg-rose-50 text-rose-700 border-rose-200",
    Icon: XCircle,
  },
};

const FILTER_TABS = [
  { value: "ALL", label: "Tất cả" },
  { value: "PENDING", label: "Chờ duyệt" },
  { value: "PUBLISHED", label: "Đã xuất bản" },
  { value: "REJECTED", label: "Bị từ chối" },
];

const dateFormat = new Intl.DateTimeFormat("vi-VN", {
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
  timeZone: "Asia/Ho_Chi_Minh",
});

function getErrorMessage(error, fallback) {
  return (
    error?.response?.data?.message ||
    error?.message ||
    fallback
  );
}

const EMPTY_FORM = {
  title: "",
  topic: "STRESS_MANAGEMENT",
  coverImageUrl: "",
  content: "",
};

export default function DoctorHandbookPanel({ onChanged }) {
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [reloadKey, setReloadKey] = useState(0);
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [feedback, setFeedback] = useState(null);

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [formError, setFormError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [uploadingCover, setUploadingCover] = useState(false);
  const [uploadingInline, setUploadingInline] = useState(false);
  const [topicMenuOpen, setTopicMenuOpen] = useState(false);

  const coverInputRef = useRef(null);
  const inlineInputRef = useRef(null);
  const contentRef = useRef(null);
  const topicMenuRef = useRef(null);

  useEffect(() => {
    if (!topicMenuOpen) return undefined;
    const handlePointerDown = (event) => {
      if (!topicMenuRef.current?.contains(event.target)) {
        setTopicMenuOpen(false);
      }
    };
    const handleKeyDown = (event) => {
      if (event.key === "Escape") {
        event.stopPropagation();
        setTopicMenuOpen(false);
      }
    };
    document.addEventListener("pointerdown", handlePointerDown);
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("pointerdown", handlePointerDown);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, [topicMenuOpen]);

  const refreshArticles = useCallback(() => {
    setLoading(true);
    setError("");
    setReloadKey((prev) => prev + 1);
  }, []);

  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    handbookApi
      .listMine({}, controller.signal)
      .then((data) => {
        if (!active) return;
        setItems(Array.isArray(data) ? data : []);
        setError("");
      })
      .catch((err) => {
        if (!active || err?.name === "CanceledError" || err?.name === "AbortError") return;
        setError(getErrorMessage(err, "Chưa tải được danh sách bài viết của bạn."));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [reloadKey]);

  const counts = useMemo(() => {
    const result = { ALL: items.length, PENDING: 0, PUBLISHED: 0, REJECTED: 0 };
    for (const item of items) {
      if (item.status && Object.hasOwn(result, item.status)) {
        result[item.status] += 1;
      }
    }
    return result;
  }, [items]);

  const filteredItems = useMemo(() => {
    if (statusFilter === "ALL") return items;
    return items.filter((item) => item.status === statusFilter);
  }, [items, statusFilter]);

  function openCreateModal() {
    setEditing(null);
    setForm(EMPTY_FORM);
    setFormError("");
    setTopicMenuOpen(false);
    setModalOpen(true);
  }

  function openEditModal(article) {
    setEditing(article);
    setForm({
      title: article.title || "",
      topic: article.topic || "STRESS_MANAGEMENT",
      coverImageUrl: article.coverImageUrl || "",
      content: article.content || "",
    });
    setFormError("");
    setTopicMenuOpen(false);
    setModalOpen(true);
  }

  function closeModal() {
    if (submitting || uploadingCover || uploadingInline) return;
    setModalOpen(false);
    setEditing(null);
    setTopicMenuOpen(false);
    setFormError("");
  }

  async function handleCoverUpload(event) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) return;
    setFormError("");
    setUploadingCover(true);
    try {
      const uploaded = await handbookApi.uploadImage(file);
      const url = uploaded.secureUrl || uploaded.url;
      setForm((prev) => ({ ...prev, coverImageUrl: url }));
    } catch (err) {
      const raw = getErrorMessage(err, "");
      if (/cloudinary/i.test(raw)) {
        setFormError(
          "Backend local chưa cấu hình biến môi trường CLOUDINARY_* trong file .env để tải ảnh bìa. Bạn có thể dán trực tiếp đường dẫn ảnh https://... vào ô bên cạnh (hoặc dùng nút “Chèn ảnh minh họa” trong nội dung — sẽ tự nén lưu cục bộ).",
        );
      } else {
        setFormError(raw || "Tải ảnh bìa thất bại. Vui lòng thử lại hoặc dán đường dẫn ảnh.");
      }
    } finally {
      setUploadingCover(false);
    }
  }

  async function handleInlineUpload(event) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) return;
    setFormError("");
    setUploadingInline(true);
    try {
      let url;
      try {
        const uploaded = await handbookApi.uploadImage(file);
        url = uploaded.secureUrl || uploaded.url;
      } catch {
        url = await uploadOrCompressHandbookImage(file);
      }
      const snippet = `\n\n![Ảnh minh họa](${url})\n\n`;
      const textarea = contentRef.current;
      if (textarea && typeof textarea.selectionStart === "number") {
        const start = textarea.selectionStart;
        const end = textarea.selectionEnd;
        setForm((prev) => ({
          ...prev,
          content: prev.content.slice(0, start) + snippet + prev.content.slice(end),
        }));
      } else {
        setForm((prev) => ({ ...prev, content: `${prev.content}${snippet}` }));
      }
    } catch (err) {
      setFormError(getErrorMessage(err, "Chèn ảnh minh họa thất bại. Vui lòng thử lại."));
    } finally {
      setUploadingInline(false);
    }
  }

  async function handleSubmit(event) {
    event.preventDefault();
    const title = form.title.trim();
    const content = form.content.trim();
    const coverImageUrl = form.coverImageUrl.trim();

    if (!title) {
      setFormError("Vui lòng nhập tiêu đề bài viết.");
      return;
    }
    if (title.length > 200) {
      setFormError("Tiêu đề không được vượt quá 200 ký tự.");
      return;
    }
    if (!content) {
      setFormError("Vui lòng nhập nội dung bài viết.");
      return;
    }

    setFormError("");
    setSubmitting(true);
    const payload = {
      title,
      topic: form.topic,
      content,
      ...(coverImageUrl ? { coverImageUrl } : {}),
    };

    try {
      if (editing) {
        await handbookApi.updateMine(editing.id, payload);
        setFeedback({
          type: "success",
          text: `Đã cập nhật bài “${title}” và gửi lại Phòng CTSV duyệt.`,
        });
      } else {
        await handbookApi.createMine(payload);
        setFeedback({
          type: "success",
          text: `Đã gửi bài “${title}” thành công. Bài viết đang chờ Phòng CTSV phê duyệt trước khi xuất bản.`,
        });
      }
      setModalOpen(false);
      setEditing(null);
      refreshArticles();
      onChanged?.();
    } catch (err) {
      setFormError(getErrorMessage(err, "Chưa lưu được bài viết. Vui lòng kiểm tra lại và thử lại."));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="space-y-4">
      <div className="unicare-card p-4 sm:p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex flex-wrap items-center gap-1.5" role="group" aria-label="Lọc trạng thái bài viết">
          {FILTER_TABS.map((tab) => {
            const active = statusFilter === tab.value;
            return (
              <button
                key={tab.value}
                type="button"
                aria-pressed={active}
                onClick={() => setStatusFilter(tab.value)}
                className={`inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold border transition-all cursor-pointer ${
                  active
                    ? "bg-sky-50 text-sky-800 border-sky-300 shadow-xs"
                    : "bg-white/70 text-slate-600 border-slate-200/80 hover:bg-white hover:text-slate-900"
                }`}
              >
                <span>{tab.label}</span>
                <span
                  className={`px-1.5 py-0.5 rounded-full text-[11px] font-bold tabular-nums ${
                    active ? "bg-sky-600 text-white" : "bg-slate-100 text-slate-600"
                  }`}
                >
                  {counts[tab.value]}
                </span>
              </button>
            );
          })}
        </div>

        <div className="flex items-center gap-2 shrink-0">
          <button
            type="button"
            className="button secondary inline-flex items-center gap-1.5"
            onClick={refreshArticles}
            disabled={loading}
          >
            <RefreshCw size={15} className={loading ? "animate-spin" : ""} aria-hidden="true" />
            <span>Làm mới</span>
          </button>
          <button
            type="button"
            className="button primary inline-flex items-center gap-1.5"
            onClick={openCreateModal}
          >
            <Plus size={16} aria-hidden="true" />
            <span>Soạn bài mới</span>
          </button>
        </div>
      </div>

      {feedback && (
        <div
          role="status"
          className={`rounded-2xl border px-4 py-3 text-sm font-medium flex items-start gap-2.5 ${
            feedback.type === "success"
              ? "bg-emerald-50/90 border-emerald-200 text-emerald-800"
              : "bg-rose-50/90 border-rose-200 text-rose-800"
          }`}
        >
          <CheckCircle2 size={18} className="shrink-0 mt-0.5" aria-hidden="true" />
          <span className="flex-1">{feedback.text}</span>
          <button
            type="button"
            className="text-xs font-semibold underline opacity-80 hover:opacity-100 cursor-pointer"
            onClick={() => setFeedback(null)}
          >
            Đóng
          </button>
        </div>
      )}

      {loading ? (
        <div className="unicare-card p-8 flex items-center justify-center gap-2.5 text-slate-600 text-sm">
          <Loader2 size={18} className="animate-spin text-sky-600" aria-hidden="true" />
          <span>Đang tải danh sách bài viết của bạn…</span>
        </div>
      ) : error ? (
        <div className="unicare-card p-6 text-center space-y-3">
          <p className="text-sm text-rose-700 font-medium">{error}</p>
          <button type="button" className="button secondary" onClick={refreshArticles}>
            Thử lại
          </button>
        </div>
      ) : filteredItems.length === 0 ? (
        <div className="unicare-card p-10 text-center space-y-3">
          <div className="mx-auto w-12 h-12 rounded-2xl bg-sky-50 text-sky-600 flex items-center justify-center">
            <BookOpen size={22} aria-hidden="true" />
          </div>
          <h3 className="text-base font-bold text-slate-900">
            {items.length === 0 ? "Bạn chưa soạn bài viết cẩm nang nào" : "Không có bài viết ở trạng thái này"}
          </h3>
          <p className="text-sm text-slate-600 max-w-md mx-auto">
            {items.length === 0
              ? "Bài viết sau khi gửi sẽ chuyển sang Phòng CTSV kiểm duyệt trước khi hiển thị tới sinh viên."
              : "Chọn bộ lọc khác hoặc nhấn “Soạn bài mới” để gửi thêm nội dung."}
          </p>
          <div className="pt-1">
            <button type="button" className="button primary inline-flex items-center gap-1.5" onClick={openCreateModal}>
              <Plus size={16} aria-hidden="true" />
              <span>Soạn bài mới</span>
            </button>
          </div>
        </div>
      ) : (
        <ul className="grid gap-4">
          {filteredItems.map((article) => {
            const meta = STATUS_META[article.status] || STATUS_META.PENDING;
            const StatusIcon = meta.Icon;
            const excerpt = extractPlainExcerpt(article.content);
            const canEdit = article.status === "PENDING" || article.status === "REJECTED";
            const timestamp = article.publishedAt || article.reviewedAt;
            const formattedDate = timestamp ? dateFormat.format(new Date(timestamp)) : null;

            return (
              <li key={article.id} className="unicare-card p-4 sm:p-5">
                <div className="flex flex-col sm:flex-row gap-4">
                  {article.coverImageUrl && (
                    <img
                      src={article.coverImageUrl}
                      alt=""
                      loading="lazy"
                      className="w-full sm:w-40 h-32 sm:h-28 object-cover rounded-xl border border-slate-200/70 shrink-0 bg-slate-100"
                    />
                  )}
                  <div className="flex-1 min-w-0 space-y-2">
                    <div className="flex flex-wrap items-center gap-2">
                      <span
                        className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-semibold border ${meta.badgeClass}`}
                      >
                        <StatusIcon size={13} aria-hidden="true" />
                        <span>{meta.label}</span>
                      </span>
                      <span className="px-2.5 py-0.5 rounded-full text-xs font-medium bg-sky-50 text-sky-700 border border-sky-200/70">
                        {TOPIC_LABEL_MAP[article.topic] || article.topic}
                      </span>
                      {formattedDate && (
                        <span className="text-xs text-slate-500">
                          {article.status === "PUBLISHED" ? `Xuất bản ${formattedDate}` : formattedDate}
                        </span>
                      )}
                    </div>

                    <h3 className="text-base sm:text-lg font-bold text-slate-900 leading-snug">
                      {article.title}
                    </h3>

                    {excerpt && (
                      <p className="text-sm text-slate-600 line-clamp-2 leading-relaxed">
                        {excerpt}
                      </p>
                    )}

                    {article.status === "REJECTED" && article.rejectReason && (
                      <div className="rounded-xl bg-rose-50/90 border border-rose-200 px-3.5 py-2.5 text-sm text-rose-800 flex items-start gap-2">
                        <AlertCircle size={16} className="shrink-0 mt-0.5" aria-hidden="true" />
                        <div>
                          <strong className="font-semibold">Lý do Phòng CTSV từ chối: </strong>
                          <span>{article.rejectReason}</span>
                        </div>
                      </div>
                    )}

                    {canEdit && (
                      <div className="pt-1 flex justify-end">
                        <button
                          type="button"
                          className="button secondary inline-flex items-center gap-1.5"
                          onClick={() => openEditModal(article)}
                        >
                          <PenSquare size={15} aria-hidden="true" />
                          <span>
                            {article.status === "REJECTED"
                              ? "Chỉnh sửa & gửi duyệt lại"
                              : "Chỉnh sửa bài viết"}
                          </span>
                        </button>
                      </div>
                    )}
                  </div>
                </div>
              </li>
            );
          })}
        </ul>
      )}

      <Modal
        isOpen={modalOpen}
        onClose={closeModal}
        busy={submitting || uploadingCover || uploadingInline}
        title={editing ? "Chỉnh sửa bài viết cẩm nang" : "Soạn bài viết cẩm nang mới"}
        description="Bài viết sau khi gửi sẽ ở trạng thái Chờ Phòng CTSV duyệt trước khi xuất bản tới sinh viên."
        className="w-[min(760px,calc(100vw-24px))]"
      >
        <form onSubmit={handleSubmit} className="space-y-4">
          {formError && (
            <div
              role="alert"
              className="rounded-xl bg-rose-50 border border-rose-200 px-3.5 py-2.5 text-sm text-rose-700 font-medium flex items-start gap-2"
            >
              <AlertCircle size={16} className="shrink-0 mt-0.5" aria-hidden="true" />
              <span>{formError}</span>
            </div>
          )}

          {editing?.status === "REJECTED" && editing.rejectReason && (
            <div className="rounded-xl bg-amber-50 border border-amber-200 px-3.5 py-2.5 text-sm text-amber-900">
              <strong className="font-semibold">Góp ý từ Phòng CTSV: </strong>
              <span>{editing.rejectReason}</span>
            </div>
          )}

          <div className="grid sm:grid-cols-[minmax(0,1fr)_220px] gap-3.5">
            <label className="block space-y-1.5">
              <span className="text-sm font-semibold text-slate-800">Tiêu đề bài viết *</span>
              <input
                type="text"
                maxLength={200}
                value={form.title}
                onChange={(event) => setForm((prev) => ({ ...prev, title: event.target.value }))}
                placeholder="Ví dụ: 5 bước hít thở giúp giảm lo âu trước kỳ thi"
                className="w-full h-11 px-3.5 rounded-xl border border-slate-300/90 bg-white text-sm text-slate-900 focus:outline-none focus:border-sky-500 focus:ring-2 focus:ring-sky-500/20"
                required
              />
            </label>

            <div className="block space-y-1.5 relative" ref={topicMenuRef}>
              <span className="block text-sm font-semibold text-slate-800">Chủ đề *</span>
              <button
                type="button"
                aria-haspopup="listbox"
                aria-expanded={topicMenuOpen}
                onClick={() => setTopicMenuOpen((open) => !open)}
                className={`w-full h-11 px-3.5 rounded-xl border bg-white text-sm text-slate-900 flex items-center justify-between gap-2 transition-all cursor-pointer ${
                  topicMenuOpen
                    ? "border-sky-500 ring-2 ring-sky-500/20"
                    : "border-slate-300/90 hover:border-sky-400"
                }`}
              >
                <span className="truncate font-medium">
                  {TOPIC_LABEL_MAP[form.topic] || "Chọn chủ đề"}
                </span>
                <ChevronDown
                  size={16}
                  className={`shrink-0 text-slate-500 transition-transform duration-150 ${
                    topicMenuOpen ? "rotate-180 text-sky-600" : ""
                  }`}
                  aria-hidden="true"
                />
              </button>
              {topicMenuOpen && (
                <ul
                  role="listbox"
                  aria-label="Chọn chủ đề bài viết"
                  className="absolute left-0 right-0 top-[calc(100%+6px)] z-30 p-1.5 rounded-2xl border border-slate-200/90 bg-white/95 backdrop-blur-xl shadow-xl shadow-sky-900/10 space-y-0.5"
                >
                  {TOPIC_OPTIONS.map((option) => {
                    const selected = form.topic === option.value;
                    return (
                      <li key={option.value} role="option" aria-selected={selected}>
                        <button
                          type="button"
                          onClick={() => {
                            setForm((prev) => ({ ...prev, topic: option.value }));
                            setTopicMenuOpen(false);
                          }}
                          className={`w-full px-3 py-2.5 rounded-xl text-sm flex items-center justify-between gap-2 text-left transition-colors cursor-pointer ${
                            selected
                              ? "bg-sky-50 text-sky-800 font-semibold"
                              : "text-slate-700 hover:bg-slate-100/80 hover:text-slate-900"
                          }`}
                        >
                          <span>{option.label}</span>
                          {selected && <Check size={15} className="shrink-0 text-sky-600" aria-hidden="true" />}
                        </button>
                      </li>
                    );
                  })}
                </ul>
              )}
            </div>
          </div>

          <div className="space-y-1.5">
            <span className="text-sm font-semibold text-slate-800">Ảnh bìa (tùy chọn)</span>
            <div className="flex flex-col sm:flex-row gap-2.5">
              <input
                type="url"
                maxLength={500}
                value={form.coverImageUrl}
                onChange={(event) => setForm((prev) => ({ ...prev, coverImageUrl: event.target.value }))}
                placeholder="Dán đường dẫn ảnh hoặc tải ảnh lên…"
                className="flex-1 h-11 px-3.5 rounded-xl border border-slate-300/90 bg-white text-sm text-slate-900 focus:outline-none focus:border-sky-500 focus:ring-2 focus:ring-sky-500/20"
              />
              <input
                ref={coverInputRef}
                type="file"
                accept="image/*"
                hidden
                onChange={handleCoverUpload}
              />
              <button
                type="button"
                className="button secondary inline-flex items-center justify-center gap-1.5 shrink-0"
                disabled={uploadingCover}
                onClick={() => coverInputRef.current?.click()}
              >
                {uploadingCover ? (
                  <Loader2 size={15} className="animate-spin" aria-hidden="true" />
                ) : (
                  <ImagePlus size={15} aria-hidden="true" />
                )}
                <span>{uploadingCover ? "Đang tải…" : "Tải ảnh bìa"}</span>
              </button>
            </div>
            {form.coverImageUrl && (
              <img
                src={form.coverImageUrl}
                alt="Xem trước ảnh bìa"
                className="mt-2 h-36 w-full sm:w-64 object-cover rounded-xl border border-slate-200 bg-slate-100"
              />
            )}
          </div>

          <div className="space-y-1.5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <label htmlFor="doctor-handbook-content" className="text-sm font-semibold text-slate-800">
                Nội dung bài viết *
              </label>
              <div>
                <input
                  ref={inlineInputRef}
                  type="file"
                  accept="image/*"
                  hidden
                  onChange={handleInlineUpload}
                />
                <button
                  type="button"
                  disabled={uploadingInline}
                  onClick={() => inlineInputRef.current?.click()}
                  className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg text-xs font-semibold text-sky-700 bg-sky-50 border border-sky-200 hover:bg-sky-100 cursor-pointer disabled:opacity-60"
                >
                  {uploadingInline ? (
                    <Loader2 size={13} className="animate-spin" aria-hidden="true" />
                  ) : (
                    <ImagePlus size={13} aria-hidden="true" />
                  )}
                  <span>{uploadingInline ? "Đang chèn ảnh…" : "Chèn ảnh minh họa"}</span>
                </button>
              </div>
            </div>
            <textarea
              id="doctor-handbook-content"
              ref={contentRef}
              rows={9}
              value={form.content}
              onChange={(event) => setForm((prev) => ({ ...prev, content: event.target.value }))}
              placeholder="Hỗ trợ Markdown cơ bản: ## Tiêu đề phụ, **in đậm**, - gạch đầu dòng, ![mô tả](url ảnh)…"
              className="w-full p-3.5 rounded-xl border border-slate-300/90 bg-white text-sm text-slate-900 leading-relaxed focus:outline-none focus:border-sky-500 focus:ring-2 focus:ring-sky-500/20 resize-y"
              required
            />
          </div>

          <div className="rounded-xl bg-sky-50/90 border border-sky-200/80 px-3.5 py-2.5 text-xs text-sky-900 flex items-start gap-2">
            <Clock3 size={15} className="shrink-0 mt-0.5 text-sky-600" aria-hidden="true" />
            <span>
              Bài viết gửi lên sẽ có trạng thái <strong>Chờ Phòng CTSV duyệt</strong>. Sau khi được phê duyệt, sinh viên mới nhìn thấy trong mục Cẩm nang tinh thần.
            </span>
          </div>

          <div className="flex flex-wrap justify-end gap-2.5 pt-2">
            <button
              type="button"
              className="button secondary"
              disabled={submitting}
              onClick={closeModal}
            >
              Hủy
            </button>
            <button
              type="submit"
              className="button primary inline-flex items-center gap-1.5"
              disabled={submitting || uploadingCover || uploadingInline}
            >
              {submitting ? (
                <Loader2 size={15} className="animate-spin" aria-hidden="true" />
              ) : (
                <Send size={15} aria-hidden="true" />
              )}
              <span>
                {submitting
                  ? "Đang gửi…"
                  : editing
                  ? "Lưu & gửi duyệt lại"
                  : "Gửi Phòng CTSV duyệt"}
              </span>
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
