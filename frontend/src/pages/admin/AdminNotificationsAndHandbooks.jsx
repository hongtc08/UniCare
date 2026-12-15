import { useState, useEffect, useCallback } from "react";
import { createPortal } from "react-dom";
import {
  Bell,
  BookOpen,
  Send,
  Save,
  Plus,
  Search,
  Edit3,
  Trash2,
  Eye,
  EyeOff,
  Users,
  X,
  RefreshCw,
  ImagePlus,
  Type,
  ArrowUp,
  ArrowDown,
  AlertTriangle,
  Loader2,
  Upload,
} from "lucide-react";
import { notificationApi } from "../../api/notificationApi";
import Toast from "../../components/common/Toast";
import {
  createBlock,
  extractPlainExcerpt,
  parseMarkdownToBlocks,
  serializeBlocksToMarkdown,
  uploadOrCompressHandbookImage,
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

const BROADCAST_TOPIC_LABEL_MAP = {
  BLOOD_DONATION: "Hiến máu nhân đạo",
  EPIDEMIC_ALERT: "Cảnh báo dịch bệnh",
  CAMPUS_CHECKUP: "Khám sức khỏe định kỳ",
  HEALTH_CHECKUP: "Khám sức khỏe định kỳ",
  MENTAL_HEALTH: "Sức khỏe tinh thần",
  HEALTH_INSURANCE: "Bảo hiểm y tế",
  VACCINATION: "Tiêm chủng phòng ngừa",
  COUNSELING: "Tư vấn tâm lý",
  GENERAL: "Thông báo chung",
  SYSTEM: "Thông báo hệ thống",
};

function formatBroadcastTopic(rawTopic) {
  if (!rawTopic) return "";
  const normalized = String(rawTopic).trim().toUpperCase();
  return BROADCAST_TOPIC_LABEL_MAP[normalized] || rawTopic;
}

const EMPTY_BROADCAST_FORM = {
  id: null,
  topic: "",
  title: "",
  content: "",
};

const EMPTY_HANDBOOK_FORM = {
  id: null,
  title: "",
  topic: "STRESS_MANAGEMENT",
  status: "PUBLISHED",
  blocks: [createBlock("text", { text: "" })],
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

/**
 * Trang Quản trị Phát Thông báo (Toàn trường) & Cẩm nang Sức khỏe Tinh thần (/admin/notifications - UC-12).
 */
export default function AdminNotificationsAndHandbooks() {
  const [activeTab, setActiveTab] = useState("broadcast");
  const [toast, setToast] = useState(null);

  const showToast = useCallback((message, type = "success") => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 4000);
  }, []);

  // ======================== TAB 1: PHÁT THÔNG BÁO (TOÀN TRƯỜNG) ========================
  const [broadcasts, setBroadcasts] = useState([]);
  const [broadcastLoading, setBroadcastLoading] = useState(true);
  const [broadcastSubmitting, setBroadcastSubmitting] = useState(false);
  const [broadcastForm, setBroadcastForm] = useState(EMPTY_BROADCAST_FORM);
  const [broadcastErrors, setBroadcastErrors] = useState({});
  const [confirmSendOpen, setConfirmSendOpen] = useState(false);
  const [broadcastRevision, setBroadcastRevision] = useState(0);

  const loadBroadcastData = useCallback(() => {
    setBroadcastLoading(true);
    setBroadcastRevision((prev) => prev + 1);
  }, []);

  useEffect(() => {
    let active = true;

    notificationApi
      .getBroadcastNotifications()
      .then((list) => {
        if (!active) return;
        setBroadcasts(Array.isArray(list) ? list : []);
      })
      .catch((err) => {
        if (!active) return;
        showToast(
          err?.response?.data?.message ||
            err?.message ||
            "Không thể tải dữ liệu thông báo diện rộng.",
          "error"
        );
      })
      .finally(() => {
        if (active) setBroadcastLoading(false);
      });

    return () => {
      active = false;
    };
  }, [broadcastRevision, showToast]);

  const validateBroadcast = () => {
    const errs = {};
    if (!broadcastForm.title.trim()) {
      errs.title = "Vui lòng nhập tiêu đề thông báo";
    } else if (broadcastForm.title.trim().length > 200) {
      errs.title = "Tiêu đề không được vượt quá 200 ký tự";
    }
    if (!broadcastForm.content.trim()) {
      errs.content = "Vui lòng nhập nội dung thông báo";
    }
    setBroadcastErrors(errs);
    return Object.keys(errs).length === 0;
  };

  const handleRequestSendBroadcast = () => {
    if (broadcastSubmitting || !validateBroadcast()) return;
    setConfirmSendOpen(true);
  };

  const handleSaveBroadcast = async (targetStatus) => {
    if (broadcastSubmitting || !validateBroadcast()) return;

    const payload = {
      topic: broadcastForm.topic.trim() || null,
      title: broadcastForm.title.trim(),
      content: broadcastForm.content.trim(),
      targetScope: "ALL",
      facultyIds: [],
      status: targetStatus,
    };

    try {
      setBroadcastSubmitting(true);
      if (broadcastForm.id) {
        await notificationApi.updateBroadcastNotification(broadcastForm.id, payload);
      } else {
        await notificationApi.createBroadcastNotification(payload);
      }
      setConfirmSendOpen(false);
      showToast(
        targetStatus === "SENT"
          ? "Đã phát thông báo tới toàn trường thành công!"
          : "Đã lưu bản nháp thông báo.",
        "success"
      );
      setBroadcastForm(EMPTY_BROADCAST_FORM);
      setBroadcastErrors({});
      loadBroadcastData();
    } catch (err) {
      showToast(
        err?.response?.data?.message ||
          err?.message ||
          "Không thể lưu thông báo.",
        "error"
      );
    } finally {
      setBroadcastSubmitting(false);
    }
  };

  const handleEditDraft = (item) => {
    setBroadcastForm({
      id: item.id,
      topic: item.topic || "",
      title: item.title || "",
      content: item.content || "",
    });
    setBroadcastErrors({});
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  // ======================== TAB 2: QUẢN LÝ CẨM NANG (BLOCKS + PREVIEW) ========================
  const [handbooks, setHandbooks] = useState([]);
  const [handbookLoading, setHandbookLoading] = useState(true);
  const [handbookFilter, setHandbookFilter] = useState({
    keyword: "",
    topic: "",
    status: "",
  });
  const [handbookModalOpen, setHandbookModalOpen] = useState(false);
  const [handbookForm, setHandbookForm] = useState(EMPTY_HANDBOOK_FORM);
  const [handbookErrors, setHandbookErrors] = useState({});
  const [handbookSubmitting, setHandbookSubmitting] = useState(false);
  const [compressingBlockId, setCompressingBlockId] = useState(null);
  const [previewArticle, setPreviewArticle] = useState(null);
  const [confirmDeleteHandbook, setConfirmDeleteHandbook] = useState(null);
  const [deletingHandbook, setDeletingHandbook] = useState(false);
  const [handbookRevision, setHandbookRevision] = useState(0);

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

  const openCreateHandbook = () => {
    setHandbookForm({
      ...EMPTY_HANDBOOK_FORM,
      blocks: [createBlock("text", { text: "" })],
    });
    setHandbookErrors({});
    setHandbookModalOpen(true);
  };

  const openEditHandbook = (item) => {
    setHandbookForm({
      id: item.id,
      title: item.title || "",
      topic: item.topic || "STRESS_MANAGEMENT",
      status: item.status || "PUBLISHED",
      blocks: parseMarkdownToBlocks(item.content || ""),
    });
    setHandbookErrors({});
    setHandbookModalOpen(true);
  };

  const addHandbookBlock = (type) => {
    setHandbookForm((prev) => ({
      ...prev,
      blocks: [...prev.blocks, createBlock(type)],
    }));
  };

  const updateHandbookBlock = (id, patch) => {
    setHandbookForm((prev) => ({
      ...prev,
      blocks: prev.blocks.map((b) => (b.id === id ? { ...b, ...patch } : b)),
    }));
    if (handbookErrors.content) {
      setHandbookErrors((prev) => ({ ...prev, content: undefined }));
    }
  };

  const removeHandbookBlock = (id) => {
    setHandbookForm((prev) => {
      const next = prev.blocks.filter((b) => b.id !== id);
      return {
        ...prev,
        blocks: next.length > 0 ? next : [createBlock("text", { text: "" })],
      };
    });
  };

  const moveHandbookBlock = (index, direction) => {
    setHandbookForm((prev) => {
      const targetIndex = index + direction;
      if (targetIndex < 0 || targetIndex >= prev.blocks.length) return prev;
      const next = [...prev.blocks];
      const [moved] = next.splice(index, 1);
      next.splice(targetIndex, 0, moved);
      return { ...prev, blocks: next };
    });
  };

  const handleImageFileSelect = async (blockId, file) => {
    if (!file) return;
    try {
      setCompressingBlockId(blockId);
      const compressedDataUrl = await uploadOrCompressHandbookImage(file, {
        maxWidth: 800,
        quality: 0.7,
      });
      updateHandbookBlock(blockId, { url: compressedDataUrl });
      showToast("Đã nén và chèn ảnh minh họa thành công.", "success");
    } catch (err) {
      showToast(err?.message || "Không thể xử lý tệp hình ảnh.", "error");
    } finally {
      setCompressingBlockId(null);
    }
  };

  const handleSubmitHandbook = async (e) => {
    e.preventDefault();
    if (handbookSubmitting) return;

    const serializedContent = serializeBlocksToMarkdown(handbookForm.blocks);
    const errs = {};
    if (!handbookForm.title.trim()) errs.title = "Vui lòng nhập tiêu đề bài viết";
    if (!handbookForm.topic) errs.topic = "Vui lòng chọn chủ đề";
    if (!serializedContent.trim()) {
      errs.content = "Vui lòng nhập ít nhất một đoạn nội dung hoặc ảnh minh họa";
    }
    if (Object.keys(errs).length > 0) {
      setHandbookErrors(errs);
      return;
    }

    const payload = {
      title: handbookForm.title.trim(),
      topic: handbookForm.topic,
      status: handbookForm.status,
      content: serializedContent,
    };

    try {
      setHandbookSubmitting(true);
      if (handbookForm.id) {
        await notificationApi.updateHandbook(handbookForm.id, payload);
        showToast("Đã cập nhật bài viết cẩm nang.", "success");
      } else {
        await notificationApi.createHandbook(payload);
        showToast("Đã tạo bài viết cẩm nang mới.", "success");
      }
      setHandbookModalOpen(false);
      loadHandbooks();
    } catch (err) {
      showToast(
        err?.response?.data?.message ||
          err?.message ||
          "Không thể lưu bài viết cẩm nang.",
        "error"
      );
    } finally {
      setHandbookSubmitting(false);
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
    } catch (err) {
      showToast(
        err?.response?.data?.message ||
          err?.message ||
          "Không thể xóa bài viết.",
        "error"
      );
    } finally {
      setDeletingHandbook(false);
    }
  };

  return (
    <div className="w-full max-w-[1440px] mx-auto space-y-5">
      <Toast toast={toast} onClose={() => setToast(null)} />

      {/* HEADER */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900 tracking-tight">
            Trung tâm Thông báo & Cẩm nang tinh thần
          </h1>
          <p className="text-xs sm:text-sm text-slate-500 mt-0.5">
            Phát thông báo toàn trường và biên soạn bài viết cẩm nang sức khỏe tinh thần cho sinh viên.
          </p>
        </div>

        <button
          type="button"
          onClick={() => (activeTab === "broadcast" ? loadBroadcastData() : loadHandbooks())}
          className="h-10 self-start sm:self-auto inline-flex items-center gap-1.5 px-3.5 text-xs font-semibold text-slate-700 bg-white hover:bg-slate-50 rounded-xl border border-slate-200/90 shadow-xs transition-colors"
        >
          <RefreshCw
            className={`w-3.5 h-3.5 ${
              (activeTab === "broadcast" && broadcastLoading) ||
              (activeTab === "handbook" && handbookLoading)
                ? "animate-spin text-blue-600"
                : ""
            }`}
          />
          <span>Làm mới</span>
        </button>
      </div>

      {/* TABS CHUYỂN ĐỔI */}
      <div className="inline-flex rounded-xl bg-white border border-slate-200/90 p-1 shadow-xs gap-1">
        <button
          type="button"
          onClick={() => setActiveTab("broadcast")}
          className={`h-9 inline-flex items-center gap-2 px-4 rounded-lg text-sm font-semibold transition-all ${
            activeTab === "broadcast"
              ? "bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] text-white shadow-sm"
              : "text-slate-600 hover:bg-slate-50 hover:text-slate-900"
          }`}
        >
          <Bell className="w-4 h-4" />
          <span>Phát thông báo toàn trường</span>
        </button>
        <button
          type="button"
          onClick={() => setActiveTab("handbook")}
          className={`h-9 inline-flex items-center gap-2 px-4 rounded-lg text-sm font-semibold transition-all ${
            activeTab === "handbook"
              ? "bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] text-white shadow-sm"
              : "text-slate-600 hover:bg-slate-50 hover:text-slate-900"
          }`}
        >
          <BookOpen className="w-4 h-4" />
          <span>Quản lý Cẩm nang</span>
        </button>
      </div>

      {/* ======================== TAB 1: PHÁT THÔNG BÁO TOÀN TRƯỜNG ======================== */}
      {activeTab === "broadcast" ? (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
          {/* CỘT TRÁI (5 cols): FORM SOẠN THÔNG BÁO */}
          <div className="lg:col-span-5 bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
            <div className="px-6 py-4 border-b border-blue-100 bg-gradient-to-r from-sky-50 via-blue-50/90 to-indigo-50/80 flex items-center justify-between gap-2">
              <div className="flex items-center gap-3">
                <div className="w-9 h-9 rounded-xl bg-white border border-blue-200/80 text-blue-600 shadow-xs flex items-center justify-center shrink-0">
                  <Send className="w-4 h-4" />
                </div>
                <div>
                  <h2 className="text-[15px] font-bold text-slate-900">
                    {broadcastForm.id ? "Chỉnh sửa bản nháp" : "Soạn thông báo mới"}
                  </h2>
                  <p className="text-xs text-blue-700 mt-0.5">
                    Phạm vi gửi: Toàn bộ sinh viên đang hoạt động
                  </p>
                </div>
              </div>
              {broadcastForm.id && (
                <button
                  type="button"
                  onClick={() => {
                    setBroadcastForm(EMPTY_BROADCAST_FORM);
                    setBroadcastErrors({});
                  }}
                  className="text-xs font-semibold text-slate-600 hover:text-slate-900 px-2.5 py-1 rounded-lg hover:bg-white/70"
                >
                  Hủy sửa
                </button>
              )}
            </div>

            <div className="p-6 space-y-4">
              {/* Phạm vi gửi cố định Toàn trường */}
              <div className="p-3.5 rounded-xl bg-blue-50/70 border border-blue-200/70 flex items-center gap-2.5 text-sm text-blue-900">
                <Users className="w-4 h-4 text-blue-600 shrink-0" />
                <span>
                  Đối tượng nhận: <strong>Toàn trường</strong> (Tất cả sinh viên)
                </span>
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1.5">
                  Chủ đề (tùy chọn)
                </label>
                <input
                  type="text"
                  maxLength={100}
                  value={broadcastForm.topic}
                  onChange={(e) =>
                    setBroadcastForm((prev) => ({ ...prev, topic: e.target.value }))
                  }
                  placeholder="VD: Sức khỏe học đường, Khảo sát DASS-21..."
                  className="w-full h-11 px-3.5 text-sm border border-slate-300 rounded-xl bg-white text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1.5">
                  Tiêu đề thông báo <span className="text-red-500">*</span>
                </label>
                <input
                  type="text"
                  maxLength={200}
                  value={broadcastForm.title}
                  onChange={(e) => {
                    setBroadcastForm((prev) => ({ ...prev, title: e.target.value }));
                    if (broadcastErrors.title) {
                      setBroadcastErrors((prev) => ({ ...prev, title: undefined }));
                    }
                  }}
                  placeholder="Nhập tiêu đề ngắn gọn, rõ ràng..."
                  className={`w-full h-11 px-3.5 text-sm border rounded-xl bg-white text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500/20 ${
                    broadcastErrors.title
                      ? "border-red-400 focus:border-red-500"
                      : "border-slate-300 focus:border-blue-600"
                  }`}
                />
                {broadcastErrors.title && (
                  <p className="mt-1 text-xs text-red-600 font-medium">
                    {broadcastErrors.title}
                  </p>
                )}
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1.5">
                  Nội dung thông báo <span className="text-red-500">*</span>
                </label>
                <textarea
                  rows={5}
                  value={broadcastForm.content}
                  onChange={(e) => {
                    setBroadcastForm((prev) => ({ ...prev, content: e.target.value }));
                    if (broadcastErrors.content) {
                      setBroadcastErrors((prev) => ({ ...prev, content: undefined }));
                    }
                  }}
                  placeholder="Nhập nội dung chi tiết thông báo gửi tới sinh viên..."
                  className={`w-full p-3.5 text-sm border rounded-xl bg-white text-slate-900 leading-relaxed focus:outline-none focus:ring-2 focus:ring-blue-500/20 ${
                    broadcastErrors.content
                      ? "border-red-400 focus:border-red-500"
                      : "border-slate-300 focus:border-blue-600"
                  }`}
                />
                {broadcastErrors.content && (
                  <p className="mt-1 text-xs text-red-600 font-medium">
                    {broadcastErrors.content}
                  </p>
                )}
              </div>

              <div className="pt-3 border-t border-slate-100 flex flex-wrap items-center justify-end gap-2.5">
                <button
                  type="button"
                  onClick={() => handleSaveBroadcast("DRAFT")}
                  disabled={broadcastSubmitting}
                  className="h-10 inline-flex items-center gap-1.5 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl transition-colors disabled:opacity-50"
                >
                  <Save className="w-4 h-4 text-slate-500" />
                  <span>Lưu nháp</span>
                </button>
                <button
                  type="button"
                  onClick={handleRequestSendBroadcast}
                  disabled={broadcastSubmitting}
                  className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta transition-all disabled:opacity-50"
                >
                  <Send className="w-4 h-4" />
                  <span>Phát thông báo</span>
                </button>
              </div>
            </div>
          </div>

          {/* CỘT PHẢI (7 cols): LỊCH SỬ THÔNG BÁO ĐÃ PHÁT & BẢN NHÁP */}
          <div className="lg:col-span-7 bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden">
            <div className="px-6 py-4 border-b border-slate-200/80 bg-[#F1F5F9] flex items-center justify-between">
              <h2 className="text-[15px] font-bold text-slate-900">
                Lịch sử thông báo diện rộng
              </h2>
              <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-blue-50 text-blue-700 border border-blue-200 tabular-nums">
                {broadcasts.length} thông báo
              </span>
            </div>

            {broadcastLoading ? (
              <div className="p-6 space-y-3 animate-pulse">
                {[1, 2, 3].map((i) => (
                  <div key={i} className="h-20 rounded-xl bg-slate-100" />
                ))}
              </div>
            ) : broadcasts.length === 0 ? (
              <div className="p-14 text-center space-y-2 text-slate-400">
                <Bell className="w-9 h-9 mx-auto text-slate-300" />
                <p className="text-sm font-semibold text-slate-700">
                  Chưa có thông báo nào được tạo
                </p>
                <p className="text-xs text-slate-500">
                  Soạn thông báo ở khung bên trái để gửi tới toàn thể sinh viên.
                </p>
              </div>
            ) : (
              <div className="divide-y divide-slate-100">
                {broadcasts.map((item) => {
                  const isSent = item.status === "SENT";
                  return (
                    <div
                      key={item.id}
                      className="p-5 hover:bg-slate-50/70 transition-colors flex flex-col sm:flex-row sm:items-start justify-between gap-4"
                    >
                      <div className="space-y-1.5 min-w-0 flex-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <span
                            className={`px-2.5 py-0.5 rounded-full text-xs font-semibold border ${
                              isSent
                                ? "bg-emerald-50 text-emerald-700 border-emerald-200"
                                : "bg-amber-50 text-amber-700 border-amber-200"
                            }`}
                          >
                            {isSent ? "Đã phát" : "Bản nháp"}
                          </span>
                          <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-medium bg-blue-50 text-blue-700 border border-blue-200/80">
                            <Users className="w-3.5 h-3.5" />
                            Toàn trường
                          </span>
                          {item.topic && (
                            <span className="px-2.5 py-0.5 rounded-full text-xs font-medium bg-slate-100 text-slate-700">
                              {formatBroadcastTopic(item.topic)}
                            </span>
                          )}
                        </div>
                        <h3 className="text-[15px] font-bold text-slate-900">
                          {item.title}
                        </h3>
                        <p className="text-sm text-slate-600 leading-relaxed line-clamp-2">
                          {item.content}
                        </p>
                        <p className="text-xs text-slate-500 tabular-nums">
                          {isSent ? "Phát lúc: " : "Cập nhật: "}
                          {formatDateTime(item.sentAt || item.createdAt)}
                        </p>
                      </div>

                      {!isSent && (
                        <button
                          type="button"
                          onClick={() => handleEditDraft(item)}
                          className="h-9 inline-flex items-center gap-1.5 px-3.5 text-xs font-semibold text-blue-700 bg-blue-50 hover:bg-blue-100 border border-blue-200 rounded-xl shrink-0"
                        >
                          <Edit3 className="w-3.5 h-3.5" />
                          <span>Sửa nháp</span>
                        </button>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        </div>
      ) : (
        /* ======================== TAB 2: QUẢN LÝ CẨM NANG ======================== */
        <div className="space-y-5">
          {/* Thanh bộ lọc & nút thêm */}
          <div className="bg-white rounded-2xl border border-slate-200/90 p-4 shadow-card flex flex-wrap items-center justify-between gap-3">
            <div className="flex flex-wrap items-center gap-2.5 flex-1">
              <div className="relative min-w-[220px] flex-1 max-w-xs">
                <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
                <input
                  type="text"
                  value={handbookFilter.keyword}
                  onChange={(e) =>
                    setHandbookFilter((prev) => ({ ...prev, keyword: e.target.value }))
                  }
                  placeholder="Tìm tiêu đề, nội dung..."
                  className="w-full h-10 pl-9 pr-3 text-sm border border-slate-200 rounded-xl bg-slate-50 focus:bg-white focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
                />
              </div>

              <select
                value={handbookFilter.topic}
                onChange={(e) =>
                  setHandbookFilter((prev) => ({ ...prev, topic: e.target.value }))
                }
                className="h-10 px-3 text-sm border border-slate-200 rounded-xl bg-white text-slate-700 focus:outline-none focus:border-blue-600"
              >
                <option value="">Tất cả chủ đề</option>
                {HANDBOOK_TOPICS.map((t) => (
                  <option key={t.value} value={t.value}>
                    {t.label}
                  </option>
                ))}
              </select>

              <select
                value={handbookFilter.status}
                onChange={(e) =>
                  setHandbookFilter((prev) => ({ ...prev, status: e.target.value }))
                }
                className="h-10 px-3 text-sm border border-slate-200 rounded-xl bg-white text-slate-700 focus:outline-none focus:border-blue-600"
              >
                <option value="">Tất cả trạng thái</option>
                <option value="PUBLISHED">Đang hiển thị</option>
                <option value="HIDDEN">Đang ẩn</option>
              </select>
            </div>

            <button
              type="button"
              onClick={openCreateHandbook}
              className="h-10 inline-flex items-center gap-1.5 px-4 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta transition-all"
            >
              <Plus className="w-4 h-4" />
              <span>Thêm bài viết mới</span>
            </button>
          </div>

          {/* Danh sách bài viết */}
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
                  Chưa có bài viết cẩm nang phù hợp
                </p>
              </div>
            ) : (
              <div className="divide-y divide-slate-100">
                {handbooks.map((item) => {
                  const isPublished = item.status === "PUBLISHED";
                  const blocks = parseMarkdownToBlocks(item.content || "");
                  const firstImg = blocks.find((b) => b.type === "image" && b.url);
                  return (
                    <div
                      key={item.id}
                      className="p-5 hover:bg-slate-50/70 transition-colors flex flex-col sm:flex-row sm:items-center justify-between gap-4"
                    >
                      <div className="flex items-start gap-4 min-w-0 flex-1">
                        {firstImg && (
                          <img
                            src={firstImg.url}
                            alt={firstImg.caption || item.title}
                            className="w-20 h-20 rounded-xl object-cover border border-slate-200 shrink-0 hidden sm:block"
                          />
                        )}
                        <div className="space-y-1.5 min-w-0 flex-1">
                          <div className="flex flex-wrap items-center gap-2">
                            <span
                              className={`px-2.5 py-0.5 rounded-full text-xs font-semibold border ${
                                isPublished
                                  ? "bg-emerald-50 text-emerald-700 border-emerald-200"
                                  : "bg-slate-100 text-slate-600 border-slate-200"
                              }`}
                            >
                              {isPublished ? "Đang đăng" : "Đang ẩn"}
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
                          <p className="text-xs text-slate-500 tabular-nums">
                            Đăng ngày: {formatDateTime(item.publishedAt)}
                            {item.publisherName ? ` · ${item.publisherName}` : ""}
                          </p>
                        </div>
                      </div>

                      <div className="flex flex-wrap items-center gap-2 shrink-0">
                        <button
                          type="button"
                          onClick={() =>
                            setPreviewArticle({
                              title: item.title,
                              topic: item.topic,
                              blocks,
                            })
                          }
                          className="h-9 inline-flex items-center gap-1 px-3 text-xs font-semibold text-indigo-700 bg-indigo-50 hover:bg-indigo-100 border border-indigo-200 rounded-xl"
                        >
                          <Eye className="w-3.5 h-3.5" />
                          <span>Xem trước</span>
                        </button>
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
                              <span>Đăng</span>
                            </>
                          )}
                        </button>
                        <button
                          type="button"
                          onClick={() => openEditHandbook(item)}
                          className="h-9 inline-flex items-center gap-1 px-3 text-xs font-semibold text-blue-700 bg-blue-50 hover:bg-blue-100 border border-blue-200 rounded-xl"
                        >
                          <Edit3 className="w-3.5 h-3.5" />
                          <span>Sửa</span>
                        </button>
                        <button
                          type="button"
                          onClick={() => setConfirmDeleteHandbook(item)}
                          className="h-9 inline-flex items-center gap-1 px-3 text-xs font-semibold text-rose-700 bg-rose-50 hover:bg-rose-100 border border-rose-200 rounded-xl"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                          <span>Xóa</span>
                        </button>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        </div>
      )}

      {/* MODAL XÁC NHẬN PHÁT THÔNG BÁO TOÀN TRƯỜNG */}
      {confirmSendOpen &&
        createPortal(
          <div
            className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
            role="dialog"
            aria-modal="true"
            onClick={(e) => {
              if (e.target === e.currentTarget && !broadcastSubmitting) {
                setConfirmSendOpen(false);
              }
            }}
          >
            <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-md w-full overflow-hidden">
              <div className="p-6 flex items-start gap-4">
                <div className="w-11 h-11 rounded-xl bg-blue-50 text-blue-600 border border-blue-100 flex items-center justify-center shrink-0">
                  <Send className="w-5 h-5" />
                </div>
                <div className="space-y-1.5">
                  <h3 className="text-base font-bold text-slate-900">
                    Xác nhận phát thông báo toàn trường
                  </h3>
                  <p className="text-sm text-slate-600 leading-relaxed">
                    Thông báo <strong className="text-slate-900">“{broadcastForm.title}”</strong> sẽ được gửi ngay tới toàn bộ sinh viên đang hoạt động trên hệ thống.
                  </p>
                </div>
              </div>
              <div className="px-6 py-4 bg-slate-50/80 border-t border-slate-200/80 flex items-center justify-end gap-2.5">
                <button
                  type="button"
                  onClick={() => setConfirmSendOpen(false)}
                  disabled={broadcastSubmitting}
                  className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl"
                >
                  Hủy
                </button>
                <button
                  type="button"
                  onClick={() => handleSaveBroadcast("SENT")}
                  disabled={broadcastSubmitting}
                  className="h-10 inline-flex items-center gap-1.5 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta disabled:opacity-50"
                >
                  {broadcastSubmitting ? (
                    <>
                      <Loader2 className="w-4 h-4 animate-spin" />
                      <span>Đang phát...</span>
                    </>
                  ) : (
                    <span>Xác nhận phát ngay</span>
                  )}
                </button>
              </div>
            </div>
          </div>,
          document.body
        )}

      {/* MODAL THÊM / SỬA CẨM NANG (TRÌNH SOẠN BLOCKS + CHÈN ẢNH) */}
      {handbookModalOpen &&
        createPortal(
          <div
            className="fixed inset-0 !m-0 z-[9999] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
            role="dialog"
            aria-modal="true"
          >
            <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-3xl w-full max-h-[92vh] flex flex-col overflow-hidden">
              <div className="px-6 py-4 bg-gradient-to-r from-sky-50 via-blue-50/90 to-indigo-50/80 border-b border-blue-200/80 flex items-center justify-between gap-3 shrink-0">
                <div className="flex items-center gap-3">
                  <div className="w-9 h-9 rounded-xl bg-white border border-blue-100 text-blue-600 shadow-xs flex items-center justify-center shrink-0">
                    <BookOpen className="w-5 h-5" />
                  </div>
                  <div>
                    <h3 className="text-base font-bold text-slate-900">
                      {handbookForm.id
                        ? "Chỉnh sửa bài viết Cẩm nang"
                        : "Soạn bài viết Cẩm nang tinh thần"}
                    </h3>
                    <p className="text-xs text-blue-700 mt-0.5">
                      Thêm đoạn văn bản và chèn ảnh minh họa trực tiếp vào từng đoạn.
                    </p>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => setHandbookModalOpen(false)}
                  className="w-9 h-9 text-slate-500 hover:text-slate-800 hover:bg-blue-100/70 rounded-lg flex items-center justify-center"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>

              <form
                onSubmit={handleSubmitHandbook}
                className="flex flex-col flex-1 min-h-0 overflow-hidden"
              >
                <div className="p-6 space-y-4 overflow-y-auto flex-1 min-h-0">
                  <div>
                    <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1.5">
                      Tiêu đề bài viết <span className="text-red-500">*</span>
                    </label>
                    <input
                      type="text"
                      maxLength={200}
                      value={handbookForm.title}
                      onChange={(e) => {
                        setHandbookForm((prev) => ({ ...prev, title: e.target.value }));
                        if (handbookErrors.title) {
                          setHandbookErrors((prev) => ({ ...prev, title: undefined }));
                        }
                      }}
                      placeholder="VD: Kỹ thuật hít thở 4-7-8 giúp giảm căng thẳng mùa thi"
                      className="w-full h-11 px-3.5 text-sm border border-slate-300 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
                    />
                    {handbookErrors.title && (
                      <p className="mt-1 text-xs text-red-600 font-medium">
                        {handbookErrors.title}
                      </p>
                    )}
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    <div>
                      <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1.5">
                        Chủ đề tinh thần <span className="text-red-500">*</span>
                      </label>
                      <select
                        value={handbookForm.topic}
                        onChange={(e) =>
                          setHandbookForm((prev) => ({ ...prev, topic: e.target.value }))
                        }
                        className="w-full h-11 px-3 text-sm border border-slate-300 rounded-xl bg-white focus:outline-none focus:border-blue-600"
                      >
                        {HANDBOOK_TOPICS.map((t) => (
                          <option key={t.value} value={t.value}>
                            {t.label}
                          </option>
                        ))}
                      </select>
                    </div>

                    <div>
                      <label className="block text-xs font-semibold text-slate-700 uppercase tracking-wider mb-1.5">
                        Trạng thái hiển thị
                      </label>
                      <select
                        value={handbookForm.status}
                        onChange={(e) =>
                          setHandbookForm((prev) => ({ ...prev, status: e.target.value }))
                        }
                        className="w-full h-11 px-3 text-sm border border-slate-300 rounded-xl bg-white focus:outline-none focus:border-blue-600"
                      >
                        <option value="PUBLISHED">Đăng công khai</option>
                        <option value="HIDDEN">Ẩn tạm thời</option>
                      </select>
                    </div>
                  </div>

                  {/* BLOCKS EDITOR */}
                  <div className="space-y-3">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <label className="text-xs font-semibold text-slate-700 uppercase tracking-wider">
                        Nội dung từng đoạn & Ảnh minh họa <span className="text-red-500">*</span>
                      </label>
                      <div className="flex items-center gap-2">
                        <button
                          type="button"
                          onClick={() => addHandbookBlock("text")}
                          className="h-8 inline-flex items-center gap-1 px-3 text-xs font-semibold text-slate-700 bg-slate-100 hover:bg-slate-200 rounded-lg"
                        >
                          <Type className="w-3.5 h-3.5" />
                          <span>+ Đoạn văn</span>
                        </button>
                        <button
                          type="button"
                          onClick={() => addHandbookBlock("image")}
                          className="h-8 inline-flex items-center gap-1 px-3 text-xs font-semibold text-blue-700 bg-blue-50 hover:bg-blue-100 border border-blue-200 rounded-lg"
                        >
                          <ImagePlus className="w-3.5 h-3.5" />
                          <span>+ Chèn ảnh</span>
                        </button>
                      </div>
                    </div>

                    {handbookForm.blocks.map((block, index) => (
                      <div
                        key={block.id}
                        className="p-3.5 rounded-xl border border-slate-200 bg-slate-50/70 space-y-2.5"
                      >
                        <div className="flex items-center justify-between gap-2">
                          <span className="text-xs font-semibold text-slate-500">
                            {block.type === "image"
                              ? `Ảnh minh họa #${index + 1}`
                              : `Đoạn văn #${index + 1}`}
                          </span>
                          <div className="flex items-center gap-1">
                            <button
                              type="button"
                              onClick={() => moveHandbookBlock(index, -1)}
                              disabled={index === 0}
                              className="p-1 text-slate-500 hover:text-slate-800 rounded disabled:opacity-30"
                              title="Di chuyển lên"
                            >
                              <ArrowUp className="w-3.5 h-3.5" />
                            </button>
                            <button
                              type="button"
                              onClick={() => moveHandbookBlock(index, 1)}
                              disabled={index === handbookForm.blocks.length - 1}
                              className="p-1 text-slate-500 hover:text-slate-800 rounded disabled:opacity-30"
                              title="Di chuyển xuống"
                            >
                              <ArrowDown className="w-3.5 h-3.5" />
                            </button>
                            <button
                              type="button"
                              onClick={() => removeHandbookBlock(block.id)}
                              className="p-1 text-rose-500 hover:text-rose-700 rounded"
                              title="Xóa khối này"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          </div>
                        </div>

                        {block.type === "text" ? (
                          <textarea
                            rows={3}
                            value={block.text}
                            onChange={(e) =>
                              updateHandbookBlock(block.id, { text: e.target.value })
                            }
                            placeholder="Nhập nội dung đoạn văn hướng dẫn cho sinh viên..."
                            className="w-full p-3 text-sm bg-white border border-slate-300 rounded-xl leading-relaxed focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
                          />
                        ) : (
                          <div className="space-y-2.5">
                            <div className="flex flex-wrap items-center gap-2">
                              <label className="h-9 inline-flex items-center gap-1.5 px-3 text-xs font-semibold text-blue-700 bg-white border border-blue-200 hover:bg-blue-50 rounded-lg cursor-pointer">
                                {compressingBlockId === block.id ? (
                                  <Loader2 className="w-3.5 h-3.5 animate-spin" />
                                ) : (
                                  <Upload className="w-3.5 h-3.5" />
                                )}
                                <span>Tải ảnh từ máy (tự nén)</span>
                                <input
                                  type="file"
                                  accept="image/*"
                                  className="hidden"
                                  onChange={(e) => {
                                    handleImageFileSelect(block.id, e.target.files?.[0]);
                                    e.target.value = "";
                                  }}
                                />
                              </label>
                              <input
                                type="url"
                                value={block.url}
                                onChange={(e) =>
                                  updateHandbookBlock(block.id, { url: e.target.value })
                                }
                                placeholder="Hoặc dán đường dẫn ảnh (https://...)"
                                className="flex-1 min-w-[200px] h-9 px-3 text-xs bg-white border border-slate-300 rounded-lg focus:outline-none focus:border-blue-600"
                              />
                            </div>
                            <input
                              type="text"
                              value={block.caption}
                              onChange={(e) =>
                                updateHandbookBlock(block.id, { caption: e.target.value })
                              }
                              placeholder="Chú thích ảnh (tùy chọn)..."
                              className="w-full h-9 px-3 text-xs bg-white border border-slate-200 rounded-lg focus:outline-none focus:border-blue-600"
                            />
                            {block.url && (
                              <img
                                src={block.url}
                                alt={block.caption || "Xem trước ảnh"}
                                className="max-h-48 rounded-xl border border-slate-200 object-cover"
                              />
                            )}
                          </div>
                        )}
                      </div>
                    ))}

                    {handbookErrors.content && (
                      <p className="text-xs text-red-600 font-medium">
                        {handbookErrors.content}
                      </p>
                    )}
                  </div>
                </div>

                <div className="px-6 py-4 bg-slate-50/80 border-t border-slate-200/80 flex flex-wrap items-center justify-between gap-2.5 shrink-0">
                  <button
                    type="button"
                    onClick={() =>
                      setPreviewArticle({
                        title: handbookForm.title || "Chưa có tiêu đề",
                        topic: handbookForm.topic,
                        blocks: handbookForm.blocks,
                      })
                    }
                    className="h-10 inline-flex items-center gap-1.5 px-4 text-sm font-medium text-indigo-700 bg-indigo-50 hover:bg-indigo-100 border border-indigo-200 rounded-xl"
                  >
                    <Eye className="w-4 h-4" />
                    <span>Xem trước dạng Feed</span>
                  </button>

                  <div className="flex items-center gap-2.5">
                    <button
                      type="button"
                      onClick={() => setHandbookModalOpen(false)}
                      className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl"
                    >
                      Hủy
                    </button>
                    <button
                      type="submit"
                      disabled={handbookSubmitting}
                      className="h-10 px-5 text-sm font-semibold text-white bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:from-[#2F57E0] hover:to-[#4338CA] rounded-xl shadow-cta disabled:opacity-50"
                    >
                      {handbookSubmitting ? "Đang lưu..." : "Lưu bài viết"}
                    </button>
                  </div>
                </div>
              </form>
            </div>
          </div>,
          document.body
        )}

      {/* MODAL XEM TRƯỚC DẠNG FEED */}
      {previewArticle &&
        createPortal(
          <div
            className="fixed inset-0 !m-0 z-[10000] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
            role="dialog"
            aria-modal="true"
            onClick={(e) => {
              if (e.target === e.currentTarget) setPreviewArticle(null);
            }}
          >
            <div className="bg-white rounded-2xl shadow-2xl border border-slate-200/90 max-w-2xl w-full max-h-[88vh] flex flex-col overflow-hidden">
              <div className="px-6 py-4 border-b border-slate-200 bg-slate-50 flex items-center justify-between shrink-0">
                <div className="flex items-center gap-2">
                  <span className="px-2.5 py-0.5 rounded-full bg-purple-50 text-purple-700 border border-purple-200 text-xs font-semibold">
                    {TOPIC_LABEL_MAP[previewArticle.topic] || previewArticle.topic}
                  </span>
                  <span className="text-xs text-slate-500">Chế độ xem trước dạng Feed</span>
                </div>
                <button
                  type="button"
                  onClick={() => setPreviewArticle(null)}
                  className="w-9 h-9 text-slate-500 hover:text-slate-800 hover:bg-slate-200/60 rounded-lg flex items-center justify-center"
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
                    <p
                      key={b.id}
                      className="text-sm text-slate-700 leading-relaxed whitespace-pre-line"
                    >
                      {b.text}
                    </p>
                  ) : null
                )}
              </div>
              <div className="px-6 py-4 bg-slate-50 border-t border-slate-200 flex justify-end shrink-0">
                <button
                  type="button"
                  onClick={() => setPreviewArticle(null)}
                  className="h-10 px-4 text-sm font-medium text-slate-700 bg-white border border-slate-300 hover:bg-slate-50 rounded-xl"
                >
                  Đóng xem trước
                </button>
              </div>
            </div>
          </div>,
          document.body
        )}

      {/* CONFIRM DELETE MODAL CHO CẨM NANG */}
      {confirmDeleteHandbook &&
        createPortal(
          <div
            className="fixed inset-0 !m-0 z-[10000] flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-[2px]"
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
