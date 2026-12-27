import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  AlertCircle,
  AlertTriangle,
  ArrowDown,
  ArrowUp,
  BookOpen,
  Check,
  CheckCircle2,
  ChevronDown,
  Clock3,
  Eye,
  FileText,
  Image as ImageIcon,
  ImagePlus,
  Loader2,
  PenSquare,
  Plus,
  RefreshCw,
  Send,
  Trash2,
  XCircle,
} from "lucide-react";
import { handbookApi } from "../../api/handbookApi";
import {
  createBlock,
  extractPlainExcerpt,
  getHandbookThumbnail,
  parseMarkdownToBlocks,
  serializeBlocksToMarkdown,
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

function renderInlineBold(text) {
  const parts = String(text || "").split(/(\*\*[^*]+\*\*)/g);
  return parts.map((part, idx) =>
    part.startsWith("**") && part.endsWith("**") ? (
      <strong key={idx} className="font-semibold text-slate-900">
        {part.slice(2, -2)}
      </strong>
    ) : (
      <span key={idx}>{part}</span>
    )
  );
}

function renderMarkdownTextBlock(text, blockId) {
  const lines = String(text || "").split(/\r?\n/);
  const elements = [];
  let listItems = [];

  const flushList = (keySuffix) => {
    if (listItems.length === 0) return;
    elements.push(
      <ul
        key={`${blockId}-ul-${keySuffix}`}
        className="list-disc pl-5 space-y-1 text-sm text-slate-700 leading-relaxed"
      >
        {listItems.map((li, idx) => (
          <li key={idx}>{renderInlineBold(li)}</li>
        ))}
      </ul>
    );
    listItems = [];
  };

  lines.forEach((rawLine, idx) => {
    const line = rawLine.trim();
    if (!line) {
      flushList(idx);
      return;
    }
    const headingMatch = line.match(/^(#{1,4})\s+(.+)$/);
    if (headingMatch) {
      flushList(idx);
      const level = headingMatch[1].length;
      const headingClass =
        level === 1
          ? "text-xl font-bold text-slate-900 pt-2"
          : level === 2
          ? "text-lg font-bold text-slate-900 pt-2"
          : level === 3
          ? "text-base font-bold text-slate-900 pt-2"
          : "text-sm font-bold text-slate-900 pt-2";
      elements.push(
        <h3 key={`${blockId}-h-${idx}`} className={headingClass}>
          {renderInlineBold(headingMatch[2])}
        </h3>
      );
      return;
    }
    const listMatch = line.match(/^[-*•]\s+(.+)$/);
    if (listMatch) {
      listItems.push(listMatch[1]);
      return;
    }
    flushList(idx);
    elements.push(
      <p key={`${blockId}-p-${idx}`} className="text-sm text-slate-700 leading-relaxed">
        {renderInlineBold(line)}
      </p>
    );
  });

  flushList("end");
  return elements;
}

const EMPTY_FORM = {
  title: "",
  topic: "STRESS_MANAGEMENT",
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
  const [previewArticle, setPreviewArticle] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [blocks, setBlocks] = useState(() => [createBlock("text", { text: "" })]);
  const [formError, setFormError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [uploadingInline, setUploadingInline] = useState(false);
  const [topicMenuOpen, setTopicMenuOpen] = useState(false);

  const inlineInputRef = useRef(null);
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
    setBlocks([createBlock("text", { text: "" })]);
    setFormError("");
    setTopicMenuOpen(false);
    setModalOpen(true);
  }

  function openEditModal(article) {
    setEditing(article);
    setForm({
      title: article.title || "",
      topic: article.topic || "STRESS_MANAGEMENT",
    });
    setBlocks(parseMarkdownToBlocks(article.content || ""));
    setFormError("");
    setTopicMenuOpen(false);
    setModalOpen(true);
  }

  function closeModal() {
    if (submitting || uploadingInline) return;
    setModalOpen(false);
    setEditing(null);
    setTopicMenuOpen(false);
    setFormError("");
  }

  function handleAddTextBlock() {
    setBlocks((prev) => [...prev, createBlock("text", { text: "" })]);
  }

  function handleUpdateBlock(id, patch) {
    setBlocks((prev) =>
      prev.map((block) => (block.id === id ? { ...block, ...patch } : block))
    );
  }

  function handleMoveBlock(index, direction) {
    setBlocks((prev) => {
      const targetIndex = index + direction;
      if (targetIndex < 0 || targetIndex >= prev.length) return prev;
      const next = [...prev];
      const [moved] = next.splice(index, 1);
      next.splice(targetIndex, 0, moved);
      return next;
    });
  }

  function handleRemoveBlock(id) {
    setBlocks((prev) => {
      const next = prev.filter((block) => block.id !== id);
      return next.length > 0 ? next : [createBlock("text", { text: "" })];
    });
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
      setBlocks((prev) => [...prev, createBlock("image", { url, caption: "" })]);
    } catch (err) {
      setFormError(getErrorMessage(err, "Thêm ảnh minh họa thất bại. Vui lòng thử lại."));
    } finally {
      setUploadingInline(false);
    }
  }

  async function handleSubmit(event) {
    event.preventDefault();
    const title = form.title.trim();
    const content = serializeBlocksToMarkdown(blocks).trim();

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
            const thumbnail = getHandbookThumbnail(article);
            const timestamp = article.publishedAt || article.reviewedAt;
            const formattedDate = timestamp ? dateFormat.format(new Date(timestamp)) : null;

            return (
              <li key={article.id} className="unicare-card p-4 sm:p-5">
                <div className="flex flex-col sm:flex-row gap-4">
                  {thumbnail && (
                    <img
                      src={thumbnail.url}
                      alt={thumbnail.caption || article.title}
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

                    <div className="pt-1 flex flex-wrap justify-end gap-2">
                      <button
                        type="button"
                        className="button secondary inline-flex items-center gap-1.5"
                        onClick={() =>
                          setPreviewArticle({
                            ...article,
                            blocks: parseMarkdownToBlocks(article.content || ""),
                          })
                        }
                      >
                        <Eye size={15} aria-hidden="true" />
                        <span>Xem trước</span>
                      </button>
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
        busy={submitting || uploadingInline}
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

          {editing?.status === "PUBLISHED" && (
            <div className="rounded-xl bg-amber-50 border border-amber-200 px-3.5 py-2.5 text-sm text-amber-800 flex items-start gap-2">
              <AlertTriangle size={16} className="shrink-0 mt-0.5 text-amber-600" aria-hidden="true" />
              <span>
                Sau khi lưu chỉnh sửa, bài viết sẽ chuyển về trạng thái Chờ Phòng CTSV duyệt lại.
              </span>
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

          <div className="space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="text-sm font-semibold text-slate-800">
                Nội dung bài viết *
              </span>
              <span className="text-xs text-slate-500">
                Ảnh minh họa đầu tiên sẽ tự động dùng làm ảnh đại diện cho bài viết.
              </span>
            </div>

            <div className="space-y-3">
              {blocks.map((block, index) => (
                <div
                  key={block.id}
                  className="rounded-xl border border-slate-200 bg-slate-50/70 p-3 space-y-2.5"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-700">
                      {block.type === "image" ? (
                        <>
                          <ImageIcon size={14} className="text-brand-600" aria-hidden="true" />
                          <span>Ảnh minh họa</span>
                        </>
                      ) : (
                        <>
                          <FileText size={14} className="text-brand-600" aria-hidden="true" />
                          <span>Đoạn văn bản</span>
                        </>
                      )}
                    </span>

                    <div className="flex items-center gap-1">
                      <button
                        type="button"
                        onClick={() => handleMoveBlock(index, -1)}
                        disabled={index === 0 || submitting}
                        title="Di chuyển lên"
                        aria-label="Di chuyển block lên"
                        className="w-7 h-7 rounded-lg border border-slate-200 bg-white text-slate-600 hover:bg-slate-100 hover:text-slate-900 disabled:opacity-40 flex items-center justify-center cursor-pointer"
                      >
                        <ArrowUp size={14} aria-hidden="true" />
                      </button>
                      <button
                        type="button"
                        onClick={() => handleMoveBlock(index, 1)}
                        disabled={index === blocks.length - 1 || submitting}
                        title="Di chuyển xuống"
                        aria-label="Di chuyển block xuống"
                        className="w-7 h-7 rounded-lg border border-slate-200 bg-white text-slate-600 hover:bg-slate-100 hover:text-slate-900 disabled:opacity-40 flex items-center justify-center cursor-pointer"
                      >
                        <ArrowDown size={14} aria-hidden="true" />
                      </button>
                      <button
                        type="button"
                        onClick={() => handleRemoveBlock(block.id)}
                        disabled={submitting}
                        title="Xóa block"
                        aria-label="Xóa block"
                        className="w-7 h-7 rounded-lg border border-rose-200 bg-rose-50 text-rose-700 hover:bg-rose-100 disabled:opacity-40 flex items-center justify-center cursor-pointer"
                      >
                        <Trash2 size={14} aria-hidden="true" />
                      </button>
                    </div>
                  </div>

                  {block.type === "image" ? (
                    <div className="space-y-2.5">
                      <img
                        src={block.url}
                        alt={block.caption || "Xem trước ảnh minh họa"}
                        className="w-full max-h-64 object-cover rounded-xl border border-slate-200 bg-white"
                      />
                      <input
                        type="text"
                        maxLength={200}
                        value={block.caption}
                        onChange={(event) =>
                          handleUpdateBlock(block.id, { caption: event.target.value })
                        }
                        placeholder="Nhập chú thích cho ảnh minh họa (tùy chọn)…"
                        className="w-full h-10 px-3 rounded-xl border border-slate-200 bg-white text-sm text-slate-900 focus:outline-none focus:border-brand-600 focus:ring-2 focus:ring-brand-600/20"
                      />
                    </div>
                  ) : (
                    <textarea
                      rows={5}
                      value={block.text}
                      onChange={(event) =>
                        handleUpdateBlock(block.id, { text: event.target.value })
                      }
                      placeholder="Nhập nội dung đoạn văn bản (hỗ trợ ## Tiêu đề phụ, **in đậm**, - gạch đầu dòng)…"
                      className="w-full p-3 rounded-xl border border-slate-200 bg-white text-sm text-slate-900 leading-relaxed focus:outline-none focus:border-brand-600 focus:ring-2 focus:ring-brand-600/20 resize-y"
                    />
                  )}
                </div>
              ))}
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                disabled={submitting || uploadingInline}
                onClick={handleAddTextBlock}
                className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl text-xs font-semibold text-slate-700 bg-white border border-slate-200 hover:bg-slate-50 hover:text-slate-900 cursor-pointer disabled:opacity-60"
              >
                <FileText size={14} aria-hidden="true" />
                <span>Thêm đoạn văn</span>
              </button>

              <input
                ref={inlineInputRef}
                type="file"
                accept="image/*"
                hidden
                onChange={handleInlineUpload}
              />
              <button
                type="button"
                disabled={submitting || uploadingInline}
                onClick={() => inlineInputRef.current?.click()}
                className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl text-xs font-semibold text-brand-700 bg-brand-50 border border-brand-200 hover:bg-brand-100 cursor-pointer disabled:opacity-60"
              >
                {uploadingInline ? (
                  <Loader2 size={14} className="animate-spin" aria-hidden="true" />
                ) : (
                  <ImagePlus size={14} aria-hidden="true" />
                )}
                <span>{uploadingInline ? "Đang tải ảnh…" : "Thêm ảnh minh họa"}</span>
              </button>
            </div>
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
              disabled={submitting || uploadingInline}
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
      <Modal
        isOpen={Boolean(previewArticle)}
        onClose={() => setPreviewArticle(null)}
        title={previewArticle?.title || "Xem trước bài viết"}
        description={
          previewArticle
            ? `Chủ đề: ${TOPIC_LABEL_MAP[previewArticle.topic] || previewArticle.topic}`
            : ""
        }
        className="w-[min(720px,calc(100vw-24px))]"
      >
        {previewArticle && (
          <div className="space-y-4">
            <div className="space-y-3 max-h-[60vh] overflow-y-auto pr-1">
              {previewArticle.blocks.map((block) =>
                block.type === "image" && block.url ? (
                  <figure key={block.id} className="space-y-1.5">
                    <img
                      src={block.url}
                      alt={block.caption || "Ảnh minh họa"}
                      className="w-full max-h-80 object-cover rounded-xl border border-slate-200 bg-slate-50"
                    />
                    {block.caption && (
                      <figcaption className="text-xs text-slate-500 text-center italic">
                        {block.caption}
                      </figcaption>
                    )}
                  </figure>
                ) : block.text?.trim() ? (
                  <div key={block.id} className="space-y-2">
                    {renderMarkdownTextBlock(block.text, block.id)}
                  </div>
                ) : null
              )}
            </div>

            <div className="flex flex-wrap justify-end gap-2.5 pt-2 border-t border-slate-200/80">
              <button
                type="button"
                className="button secondary"
                onClick={() => setPreviewArticle(null)}
              >
                Đóng
              </button>
              <button
                type="button"
                className="button primary inline-flex items-center gap-1.5"
                onClick={() => {
                  const target = previewArticle;
                  setPreviewArticle(null);
                  openEditModal(target);
                }}
              >
                <PenSquare size={15} aria-hidden="true" />
                <span>Chỉnh sửa bài viết</span>
              </button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
