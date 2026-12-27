import { useState, useEffect, useCallback } from "react";
import { createPortal } from "react-dom";
import {
  AlertTriangle,
  BookOpen,
  CheckCircle2,
  Eye,
  EyeOff,
  Loader2,
  RefreshCw,
  Search,
  Trash2,
  UserCheck,
  X,
  XCircle,
} from "lucide-react";
import { notificationApi } from "../../api/notificationApi";
import Toast from "../common/Toast";
import GlassSelect from "../common/GlassSelect";
import {
  extractPlainExcerpt,
  getHandbookThumbnail,
  parseMarkdownToBlocks,
} from "../../utils/handbookImageHelper";

const HANDBOOK_TOPICS = [
  { value: "STRESS_MANAGEMENT", label: "Quản lý căng thẳng" },
  { value: "RELAXATION", label: "Kỹ thuật thư giãn" },
  { value: "SLEEP_HYGIENE", label: "Vệ sinh giấc ngủ" },
  { value: "ANXIETY_COPING", label: "Đối phó lo âu" },
  { value: "EMOTION_BALANCE", label: "Cân bằng cảm xúc" },
];

const TOPIC_LABEL_MAP = Object.fromEntries(
  HANDBOOK_TOPICS.map((item) => [item.value, item.label])
);

const HANDBOOK_STATUS_TABS = [
  { value: "PENDING", label: "Chờ duyệt" },
  { value: "PUBLISHED", label: "Đã đăng" },
  { value: "HIDDEN", label: "Đang ẩn" },
  { value: "REJECTED", label: "Đã từ chối" },
  { value: "", label: "Tất cả" },
];

const HANDBOOK_STATUS_BADGE = {
  PENDING: {
    label: "Chờ duyệt",
    className: "bg-amber-50 text-amber-700 border-amber-200",
  },
  PUBLISHED: {
    label: "Đã đăng",
    className: "bg-emerald-50 text-emerald-700 border-emerald-200",
  },
  REJECTED: {
    label: "Đã từ chối",
    className: "bg-rose-50 text-rose-700 border-rose-200",
  },
  HIDDEN: {
    label: "Đang ẩn",
    className: "bg-slate-100 text-slate-600 border-slate-200",
  },
};

function formatDateTime(value) {
  if (!value) return "—";
  const d = new Date(value);
  return Number.isNaN(d.getTime())
    ? "—"
    : d.toLocaleString("vi-VN", {
        day: "2-digit",
        month: "2-digit",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit",
      });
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
    if (line.startsWith("#### ")) {
      flushList(idx);
      elements.push(
        <h5
          key={`${blockId}-h5-${idx}`}
          className="text-sm font-bold text-slate-900 pt-2"
        >
          {renderInlineBold(line.slice(5))}
        </h5>
      );
      return;
    }
    if (line.startsWith("### ")) {
      flushList(idx);
      elements.push(
        <h4
          key={`${blockId}-h4-${idx}`}
          className="text-base font-bold text-slate-900 pt-2"
        >
          {renderInlineBold(line.slice(4))}
        </h4>
      );
      return;
    }
    if (line.startsWith("## ")) {
      flushList(idx);
      elements.push(
        <h3
          key={`${blockId}-h3-${idx}`}
          className="text-lg font-bold text-slate-900 pt-2"
        >
          {renderInlineBold(line.slice(3))}
        </h3>
      );
      return;
    }
    if (line.startsWith("# ")) {
      flushList(idx);
      elements.push(
        <h2
          key={`${blockId}-h2-${idx}`}
          className="text-xl font-bold text-slate-900 pt-2"
        >
          {renderInlineBold(line.slice(2))}
        </h2>
      );
      return;
    }
    if (line.startsWith("- ") || line.startsWith("* ")) {
      listItems.push(line.slice(2));
      return;
    }
    flushList(idx);
    elements.push(
      <p
        key={`${blockId}-p-${idx}`}
        className="text-sm text-slate-700 leading-relaxed"
      >
        {renderInlineBold(line)}
      </p>
    );
  });

  flushList("end");
  return elements;
}

/**
 * Panel Duyệt Cẩm nang từ Chuyên gia tâm lý dành riêng cho Phòng CTSV / Ban quản lý (BAN_QUAN_LY).
 * Nhúng tại Tab "Duyệt cẩm nang" trong trang /health-knowledge.
 */
export default function AdminHandbookApprovalPanel({ onStatusChanged }) {
  const [toast, setToast] = useState(null);
  const [handbooks, setHandbooks] = useState([]);
  const [handbookLoading, setHandbookLoading] = useState(true);
  const [handbookFilter, setHandbookFilter] = useState({
    keyword: "",
    topic: "",
    status: "PENDING",
  });
  const [previewArticle, setPreviewArticle] = useState(null);
  const [confirmApproveHandbook, setConfirmApproveHandbook] = useState(null);
  const [approvingHandbook, setApprovingHandbook] = useState(false);
  const [rejectModalArticle, setRejectModalArticle] = useState(null);
  const [rejectReason, setRejectReason] = useState("");
  const [rejectError, setRejectError] = useState("");
  const [rejectingHandbook, setRejectingHandbook] = useState(false);
  const [confirmDeleteHandbook, setConfirmDeleteHandbook] = useState(null);
  const [deletingHandbook, setDeletingHandbook] = useState(false);
  const [handbookRevision, setHandbookRevision] = useState(0);

  const showToast = useCallback((message, type = "success") => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 4000);
  }, []);

  const loadHandbooks = useCallback(() => {
    setHandbookLoading(true);
    setHandbookRevision((prev) => prev + 1);
  }, []);

  useEffect(() => {
    let active = true;

    notificationApi
      .getAdminHandbooks(handbookFilter)
      .then((list) => {
        if (!active) return;
        setHandbooks(Array.isArray(list) ? list : []);
      })
      .catch((err) => {
        if (!active) return;
        showToast(
          err?.response?.data?.message ||
            err?.message ||
            "Không thể tải danh sách cẩm nang sức khỏe tinh thần.",
          "error"
        );
      })
      .finally(() => {
        if (active) setHandbookLoading(false);
      });

    return () => {
      active = false;
    };
  }, [handbookFilter, handbookRevision, showToast]);

  const handleConfirmApproveHandbook = async () => {
    if (!confirmApproveHandbook || approvingHandbook) return;
    try {
      setApprovingHandbook(true);
      await notificationApi.approveHandbook(confirmApproveHandbook.id);
      showToast("Đã duyệt và đăng bài viết cẩm nang thành công!", "success");
      setConfirmApproveHandbook(null);
      loadHandbooks();
      onStatusChanged?.();
    } catch (err) {
      showToast(
        err?.response?.data?.message ||
          err?.message ||
          "Không thể duyệt bài viết cẩm nang.",
        "error"
      );
    } finally {
      setApprovingHandbook(false);
    }
  };

  const openRejectModal = (item) => {
    setRejectModalArticle(item);
    setRejectReason("");
    setRejectError("");
  };

  const handleConfirmRejectHandbook = async (e) => {
    e.preventDefault();
    if (!rejectModalArticle || rejectingHandbook) return;
    const trimmed = rejectReason.trim();
    if (!trimmed) {
      setRejectError("Vui lòng nhập lý do từ chối bài viết.");
      return;
    }
    try {
      setRejectingHandbook(true);
      setRejectError("");
      await notificationApi.rejectHandbook(rejectModalArticle.id, trimmed);
      showToast("Đã từ chối bài viết và gửi phản hồi cho tác giả.", "success");
      setRejectModalArticle(null);
      setRejectReason("");
      loadHandbooks();
      onStatusChanged?.();
    } catch (err) {
      showToast(
        err?.response?.data?.message ||
          err?.message ||
          "Không thể từ chối bài viết cẩm nang.",
        "error"
      );
    } finally {
      setRejectingHandbook(false);
    }
  };

  const handleToggleHandbookStatus = async (item) => {
    const nextStatus = item.status === "PUBLISHED" ? "HIDDEN" : "PUBLISHED";
    try {
      await notificationApi.updateHandbookStatus(item.id, nextStatus);
      showToast(
        nextStatus === "PUBLISHED" ? "Đã hiển thị bài viết." : "Đã ẩn bài viết.",
        "success"
      );
      loadHandbooks();
      onStatusChanged?.();
    } catch (err) {
      showToast(
        err?.response?.data?.message ||
          err?.message ||
          "Không thể cập nhật trạng thái bài viết.",
        "error"
      );
    }
  };

  const handleConfirmDeleteHandbook = async () => {
    if (!confirmDeleteHandbook || deletingHandbook) return;
    try {
      setDeletingHandbook(true);
      await notificationApi.deleteHandbook(confirmDeleteHandbook.id);
      showToast("Đã xóa bài viết cẩm nang.", "success");
      setConfirmDeleteHandbook(null);
      loadHandbooks();
      onStatusChanged?.();
    } catch (err) {
      showToast(
        err?.response?.data?.message ||
          err?.message ||
          "Không thể xóa bài viết cẩm nang.",
        "error"
      );
    } finally {
      setDeletingHandbook(false);
    }
  };

  return (
    <div className="space-y-5">
      {toast && (
        <Toast
          message={toast.message}
          type={toast.type}
          onClose={() => setToast(null)}
        />
      )}

      {/* Thanh bộ lọc trạng thái dạng pill + tìm kiếm & chủ đề */}
      <div className="bg-white rounded-2xl border border-slate-200/90 p-4 shadow-card">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div
            className="flex flex-wrap items-center gap-1.5"
            role="group"
            aria-label="Lọc theo trạng thái duyệt"
          >
            {HANDBOOK_STATUS_TABS.map((tab) => {
              const active = handbookFilter.status === tab.value;
              return (
                <button
                  key={tab.value || "ALL"}
                  type="button"
                  onClick={() => {
                    setHandbookLoading(true);
                    setHandbookFilter((prev) => ({ ...prev, status: tab.value }));
                  }}
                  className={`h-9 px-3.5 rounded-xl text-xs font-semibold transition-all ${
                    active
                      ? "bg-blue-600 text-white shadow-sm"
                      : "bg-slate-50 text-slate-600 hover:bg-slate-100 hover:text-slate-900"
                  }`}
                >
                  {tab.label}
                </button>
              );
            })}
          </div>

          <div className="flex flex-wrap items-center gap-2.5 flex-1 sm:flex-initial justify-end">
            <div className="relative min-w-[220px] flex-1 sm:w-64">
              <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
              <input
                type="text"
                value={handbookFilter.keyword}
                onChange={(e) =>
                  setHandbookFilter((prev) => ({ ...prev, keyword: e.target.value }))
                }
                placeholder="Tìm tiêu đề, tác giả..."
                className="w-full h-10 pl-9 pr-3 text-sm border border-slate-200 rounded-xl bg-slate-50 focus:bg-white focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
              />
            </div>

            <GlassSelect
              aria-label="Lọc theo chủ đề"
              value={handbookFilter.topic}
              onChange={(e) => {
                setHandbookLoading(true);
                setHandbookFilter((prev) => ({ ...prev, topic: e.target.value }));
              }}
              className="h-10 min-w-[175px]"
            >
              <option value="">Tất cả chủ đề</option>
              {HANDBOOK_TOPICS.map((t) => (
                <option key={t.value} value={t.value}>
                  {t.label}
                </option>
              ))}
            </GlassSelect>

            <button
              type="button"
              onClick={loadHandbooks}
              disabled={handbookLoading}
              className="h-10 px-3.5 text-slate-700 bg-white hover:bg-slate-50 rounded-xl border border-slate-200/90 shadow-xs transition-colors inline-flex items-center gap-1.5 text-xs font-semibold disabled:opacity-50"
            >
              <RefreshCw
                className={`w-3.5 h-3.5 ${handbookLoading ? "animate-spin text-blue-600" : ""}`}
              />
              <span>Làm mới</span>
            </button>
          </div>
        </div>
      </div>

      {/* Danh sách bài viết chờ duyệt / đã duyệt */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
        {handbookLoading ? (
          <div className="p-6 space-y-3 animate-pulse">
            {[1, 2, 3].map((i) => (
              <div key={i} className="h-24 rounded-xl bg-slate-100" />
            ))}
          </div>
        ) : handbooks.length === 0 ? (
          <div className="p-14 text-center space-y-2 text-slate-400">
            <BookOpen className="w-9 h-9 mx-auto text-slate-300" />
            <p className="text-sm font-semibold text-slate-700">
              {handbookFilter.status === "PENDING"
                ? "Không có bài viết nào đang chờ duyệt"
                : "Chưa có bài viết cẩm nang phù hợp"}
            </p>
            <p className="text-xs text-slate-500">
              Bài viết do Chuyên gia tâm lý soạn thảo và gửi duyệt sẽ xuất hiện tại đây.
            </p>
          </div>
        ) : (
          <div className="divide-y divide-slate-100">
            {handbooks.map((item) => {
              const statusKey = String(item.status || "PENDING").toUpperCase();
              const statusMeta =
                HANDBOOK_STATUS_BADGE[statusKey] || HANDBOOK_STATUS_BADGE.PENDING;
              const isPending = statusKey === "PENDING";
              const isPublished = statusKey === "PUBLISHED";
              const isRejected = statusKey === "REJECTED";
              const blocks = parseMarkdownToBlocks(item.content || "");
              const thumbnail = getHandbookThumbnail(item);
              const authorDisplay =
                item.authorName || item.publisherName || "Chuyên gia tâm lý";
              const submittedAt =
                item.submittedAt || item.createdAt || item.publishedAt;

              return (
                <div
                  key={item.id}
                  className="p-5 hover:bg-slate-50/70 transition-colors flex flex-col lg:flex-row lg:items-start justify-between gap-4"
                >
                  <div className="flex items-start gap-4 min-w-0 flex-1">
                    {thumbnail && (
                      <img
                        src={thumbnail.url}
                        alt={thumbnail.caption || item.title}
                        className="w-20 h-20 rounded-xl object-cover border border-slate-200 shrink-0 hidden sm:block"
                      />
                    )}
                    <div className="space-y-1.5 min-w-0 flex-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <span
                          className={`px-2.5 py-0.5 rounded-full text-xs font-semibold border ${statusMeta.className}`}
                        >
                          {statusMeta.label}
                        </span>
                        <span className="px-2.5 py-0.5 rounded-full bg-purple-50 text-purple-700 border border-purple-200 text-xs font-semibold">
                          {TOPIC_LABEL_MAP[item.topic] || item.topic}
                        </span>
                      </div>
                      <h3 className="text-[15px] font-bold text-slate-900">
                        {item.title}
                      </h3>
                      <p className="text-sm text-slate-600 line-clamp-2 leading-relaxed">
                        {extractPlainExcerpt(item.content)}
                      </p>
                      <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-slate-500 tabular-nums">
                        <span className="inline-flex items-center gap-1 font-medium text-slate-700">
                          <UserCheck className="w-3.5 h-3.5 text-indigo-500" />
                          {authorDisplay}
                        </span>
                        {!isPending && submittedAt && (
                          <>
                            <span>·</span>
                            <span>
                              {isPublished ? "Đăng ngày: " : "Ngày gửi: "}
                              {formatDateTime(submittedAt)}
                            </span>
                          </>
                        )}
                      </div>

                      {isRejected && item.rejectReason && (
                        <div className="mt-2 p-3 rounded-xl bg-rose-50/80 border border-rose-200 border-l-4 border-l-rose-500 text-xs text-rose-800 leading-relaxed">
                          <strong className="font-semibold text-rose-900">
                            Lý do từ chối:{" "}
                          </strong>
                          <span>{item.rejectReason}</span>
                        </div>
                      )}
                    </div>
                  </div>

                  <div className="flex flex-wrap items-center gap-2 shrink-0">
                    <button
                      type="button"
                      onClick={() =>
                        setPreviewArticle({
                          ...item,
                          blocks,
                        })
                      }
                      className="h-9 inline-flex items-center gap-1.5 px-3 text-xs font-semibold text-indigo-700 bg-indigo-50 hover:bg-indigo-100 border border-indigo-200 rounded-xl transition-colors"
                    >
                      <Eye className="w-3.5 h-3.5" />
                      <span>Xem trước</span>
                    </button>

                    {isPending && (
                      <>
                        <button
                          type="button"
                          onClick={() => setConfirmApproveHandbook(item)}
                          className="h-9 inline-flex items-center gap-1.5 px-3.5 text-xs font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-xs transition-all"
                        >
                          <CheckCircle2 className="w-3.5 h-3.5" />
                          <span>Duyệt bài</span>
                        </button>
                        <button
                          type="button"
                          onClick={() => openRejectModal(item)}
                          className="h-9 inline-flex items-center gap-1.5 px-3 text-xs font-semibold text-rose-700 bg-rose-50 hover:bg-rose-100 border border-rose-200 rounded-xl transition-colors"
                        >
                          <XCircle className="w-3.5 h-3.5" />
                          <span>Từ chối</span>
                        </button>
                      </>
                    )}

                    {(isPublished || statusKey === "HIDDEN") && (
                      <button
                        type="button"
                        onClick={() => handleToggleHandbookStatus(item)}
                        className="h-9 inline-flex items-center gap-1 px-3 text-xs font-semibold text-slate-700 bg-white border border-slate-200 hover:bg-slate-50 rounded-xl"
                      >
                        {isPublished ? (
                          <>
                            <EyeOff className="w-3.5 h-3.5" />
                            <span>Ẩn</span>
                          </>
                        ) : (
                          <>
                            <Eye className="w-3.5 h-3.5" />
                            <span>Hiển thị</span>
                          </>
                        )}
                      </button>
                    )}

                    {!isPending && (
                      <button
                        type="button"
                        onClick={() => setConfirmDeleteHandbook(item)}
                        className="h-9 inline-flex items-center gap-1 px-3 text-xs font-semibold text-rose-700 bg-rose-50 hover:bg-rose-100 border border-rose-200 rounded-xl"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                        <span>Xóa</span>
                      </button>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>

      {/* MODAL XEM TRƯỚC BÀI VIẾT CẨM NANG (RENDER MARKDOWN + ẢNH) */}
      {previewArticle &&
        createPortal(
          <div
            className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
            role="dialog"
            aria-modal="true"
            onClick={(e) => {
              if (e.target === e.currentTarget) setPreviewArticle(null);
            }}
          >
            <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-2xl w-full max-h-[88vh] flex flex-col overflow-hidden">
              <div className="px-6 py-4 border-b border-emerald-100 bg-emerald-50/70 flex items-center justify-between gap-3 shrink-0">
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-9 h-9 rounded-xl bg-white border border-emerald-200/80 text-emerald-600 shadow-xs flex items-center justify-center shrink-0">
                    <BookOpen className="w-5 h-5" />
                  </div>
                  <div className="min-w-0">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="px-2.5 py-0.5 rounded-full bg-white text-emerald-700 border border-emerald-200 text-xs font-semibold">
                        {TOPIC_LABEL_MAP[previewArticle.topic] || previewArticle.topic}
                      </span>
                      {(previewArticle.authorName || previewArticle.publisherName) && (
                        <span className="text-xs text-slate-600">
                          Tác giả:{" "}
                          <strong>
                            {previewArticle.authorName || previewArticle.publisherName}
                          </strong>
                        </span>
                      )}
                    </div>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => setPreviewArticle(null)}
                  className="w-9 h-9 text-slate-500 hover:text-slate-800 hover:bg-emerald-100/70 rounded-lg flex items-center justify-center shrink-0"
                  aria-label="Đóng"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
              <div className="p-6 overflow-y-auto flex-1 space-y-4">
                <h2 className="text-xl font-bold text-slate-900 leading-snug">
                  {previewArticle.title}
                </h2>
                {previewArticle.blocks.map((b) =>
                  b.type === "image" && b.url ? (
                    <figure key={b.id} className="space-y-1.5">
                      <img
                        src={b.url}
                        alt={b.caption || "Ảnh minh họa"}
                        className="w-full max-h-80 object-cover rounded-xl border border-slate-200"
                      />
                      {b.caption && (
                        <figcaption className="text-xs text-slate-500 text-center italic">
                          {b.caption}
                        </figcaption>
                      )}
                    </figure>
                  ) : b.text?.trim() ? (
                    <div key={b.id} className="space-y-2">
                      {renderMarkdownTextBlock(b.text, b.id)}
                    </div>
                  ) : null
                )}
              </div>
              <div className="px-6 py-4 bg-slate-50 border-t border-slate-200 flex flex-wrap items-center justify-end gap-2.5 shrink-0">
                <button
                  type="button"
                  onClick={() => setPreviewArticle(null)}
                  className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl"
                >
                  Đóng
                </button>
                {String(previewArticle.status || "").toUpperCase() === "PENDING" && (
                  <>
                    <button
                      type="button"
                      onClick={() => {
                        const target = previewArticle;
                        setPreviewArticle(null);
                        openRejectModal(target);
                      }}
                      className="h-10 inline-flex items-center gap-1.5 px-4 text-sm font-semibold text-rose-700 bg-rose-50 hover:bg-rose-100 border border-rose-200 rounded-xl"
                    >
                      <XCircle className="w-4 h-4" />
                      <span>Từ chối</span>
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        const target = previewArticle;
                        setPreviewArticle(null);
                        setConfirmApproveHandbook(target);
                      }}
                      className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta"
                    >
                      <CheckCircle2 className="w-4 h-4" />
                      <span>Duyệt bài</span>
                    </button>
                  </>
                )}
              </div>
            </div>
          </div>,
          document.body
        )}

      {/* MODAL XÁC NHẬN DUYỆT BÀI CẨM NANG */}
      {confirmApproveHandbook &&
        createPortal(
          <div
            className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
            role="dialog"
            aria-modal="true"
            onClick={(e) => {
              if (e.target === e.currentTarget && !approvingHandbook) {
                setConfirmApproveHandbook(null);
              }
            }}
          >
            <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-md w-full overflow-hidden">
              <div className="p-6 flex items-start gap-4">
                <div className="w-11 h-11 rounded-xl bg-emerald-50 text-emerald-600 border border-emerald-200/80 flex items-center justify-center shrink-0">
                  <CheckCircle2 className="w-5 h-5" />
                </div>
                <div className="space-y-1.5">
                  <h3 className="text-base font-bold text-slate-900">
                    Xác nhận duyệt bài viết Cẩm nang
                  </h3>
                  <p className="text-sm text-slate-600 leading-relaxed">
                    Bài viết{" "}
                    <strong className="text-slate-900">
                      “{confirmApproveHandbook.title}”
                    </strong>{" "}
                    sẽ được xuất bản công khai cho toàn bộ sinh viên và gửi thông báo đến tác giả.
                  </p>
                </div>
              </div>
              <div className="px-6 py-4 bg-slate-50/80 border-t border-slate-200/80 flex items-center justify-end gap-2.5">
                <button
                  type="button"
                  onClick={() => setConfirmApproveHandbook(null)}
                  disabled={approvingHandbook}
                  className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl"
                >
                  Hủy
                </button>
                <button
                  type="button"
                  onClick={handleConfirmApproveHandbook}
                  disabled={approvingHandbook}
                  className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta disabled:opacity-50"
                >
                  {approvingHandbook ? (
                    <>
                      <Loader2 className="w-4 h-4 animate-spin" />
                      <span>Đang duyệt...</span>
                    </>
                  ) : (
                    <span>Xác nhận duyệt bài</span>
                  )}
                </button>
              </div>
            </div>
          </div>,
          document.body
        )}

      {/* MODAL TỪ CHỐI BÀI VIẾT CẨM NANG (BẮT BUỘC NHẬP LÝ DO) */}
      {rejectModalArticle &&
        createPortal(
          <div
            className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
            role="dialog"
            aria-modal="true"
            onClick={(e) => {
              if (e.target === e.currentTarget && !rejectingHandbook) {
                setRejectModalArticle(null);
              }
            }}
          >
            <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-lg w-full overflow-hidden">
              <div className="px-6 py-4 bg-rose-50/80 border-b border-rose-200/80 flex items-center justify-between gap-3">
                <div className="flex items-center gap-3">
                  <div className="w-9 h-9 rounded-xl bg-white border border-rose-200 text-rose-600 shadow-xs flex items-center justify-center shrink-0">
                    <XCircle className="w-5 h-5" />
                  </div>
                  <div>
                    <h3 className="text-base font-bold text-rose-950">
                      Từ chối bài viết Cẩm nang
                    </h3>
                    <p className="text-xs text-rose-700 mt-0.5 line-clamp-1">
                      {rejectModalArticle.title}
                    </p>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => setRejectModalArticle(null)}
                  disabled={rejectingHandbook}
                  className="w-9 h-9 text-rose-700 hover:bg-rose-100/80 rounded-lg flex items-center justify-center shrink-0"
                  aria-label="Đóng"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>

              <form onSubmit={handleConfirmRejectHandbook}>
                <div className="p-6 space-y-3">
                  <label
                    htmlFor="handbook-reject-reason"
                    className="block text-xs font-semibold text-slate-700 uppercase tracking-wider"
                  >
                    Lý do từ chối <span className="text-rose-600">*</span>
                  </label>
                  <textarea
                    id="handbook-reject-reason"
                    rows={4}
                    maxLength={500}
                    value={rejectReason}
                    onChange={(e) => {
                      setRejectReason(e.target.value);
                      if (rejectError) setRejectError("");
                    }}
                    placeholder="Nhập nhận xét hoặc lý do cần Chuyên gia tâm lý chỉnh sửa lại bài viết..."
                    className="w-full p-3.5 text-sm border border-slate-300 rounded-xl leading-relaxed focus:outline-none focus:ring-2 focus:ring-rose-500/20 focus:border-rose-500"
                  />
                  {rejectError && (
                    <p className="text-xs font-medium text-rose-600">{rejectError}</p>
                  )}
                </div>

                <div className="px-6 py-4 bg-slate-50/80 border-t border-slate-200/80 flex items-center justify-end gap-2.5">
                  <button
                    type="button"
                    onClick={() => setRejectModalArticle(null)}
                    disabled={rejectingHandbook}
                    className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl"
                  >
                    Hủy
                  </button>
                  <button
                    type="submit"
                    disabled={rejectingHandbook || !rejectReason.trim()}
                    className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-rose-600 hover:bg-rose-700 rounded-xl shadow-md shadow-rose-500/20 disabled:opacity-50"
                  >
                    {rejectingHandbook ? (
                      <>
                        <Loader2 className="w-4 h-4 animate-spin" />
                        <span>Đang gửi...</span>
                      </>
                    ) : (
                      <span>Xác nhận từ chối</span>
                    )}
                  </button>
                </div>
              </form>
            </div>
          </div>,
          document.body
        )}

      {/* CONFIRM DELETE MODAL CHO CẨM NANG */}
      {confirmDeleteHandbook &&
        createPortal(
          <div
            className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
            role="dialog"
            aria-modal="true"
            onClick={(e) => {
              if (e.target === e.currentTarget && !deletingHandbook) {
                setConfirmDeleteHandbook(null);
              }
            }}
          >
            <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-md w-full overflow-hidden">
              <div className="p-6 flex items-start gap-4">
                <div className="w-11 h-11 rounded-xl bg-red-50 text-red-600 border border-red-100 flex items-center justify-center shrink-0">
                  <AlertTriangle className="w-5 h-5" />
                </div>
                <div className="space-y-1.5">
                  <h3 className="text-base font-bold text-slate-900">
                    Xác nhận xóa bài viết Cẩm nang
                  </h3>
                  <p className="text-sm text-slate-600 leading-relaxed">
                    Bạn có chắc muốn xóa vĩnh viễn bài viết{" "}
                    <strong className="text-slate-900">
                      “{confirmDeleteHandbook.title}”
                    </strong>
                    ?
                  </p>
                </div>
              </div>
              <div className="px-6 py-4 bg-slate-50/80 border-t border-slate-200/80 flex items-center justify-end gap-2.5">
                <button
                  type="button"
                  onClick={() => setConfirmDeleteHandbook(null)}
                  disabled={deletingHandbook}
                  className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl"
                >
                  Hủy
                </button>
                <button
                  type="button"
                  onClick={handleConfirmDeleteHandbook}
                  disabled={deletingHandbook}
                  className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-red-600 hover:bg-red-700 rounded-xl shadow-md shadow-red-500/25 disabled:opacity-50"
                >
                  {deletingHandbook ? (
                    <>
                      <Loader2 className="w-4 h-4 animate-spin" />
                      <span>Đang xóa...</span>
                    </>
                  ) : (
                    <span>Xóa bài viết</span>
                  )}
                </button>
              </div>
            </div>
          </div>,
          document.body
        )}
    </div>
  );
}
