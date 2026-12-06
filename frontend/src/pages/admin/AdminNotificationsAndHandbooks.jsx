import { useState, useEffect, useCallback, useMemo } from "react";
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
  Building2,
  X,
  RefreshCw,
} from "lucide-react";
import { notificationApi } from "../../api/notificationApi";
import Toast from "../../components/common/Toast";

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

const EMPTY_BROADCAST_FORM = {
  id: null,
  topic: "",
  title: "",
  content: "",
  targetScope: "ALL",
  facultyIds: [],
};

const EMPTY_HANDBOOK_FORM = {
  id: null,
  title: "",
  topic: "STRESS_MANAGEMENT",
  status: "PUBLISHED",
  content: "",
};

function formatDateTime(value) {
  if (!value) return "—";
  const d = new Date(value);
  return Number.isNaN(d.getTime()) ? "—" : d.toLocaleString("vi-VN");
}

/**
 * Trang Quản trị Phát Thông báo & Cẩm nang Sức khỏe Tinh thần (/admin/notifications - UC-12).
 */
export default function AdminNotificationsAndHandbooks() {
  const [activeTab, setActiveTab] = useState("broadcast");
  const [toast, setToast] = useState(null);

  const showToast = useCallback((message, type = "success") => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 4000);
  }, []);

  // ======================== TAB 1: PHÁT THÔNG BÁO ========================
  const [broadcasts, setBroadcasts] = useState([]);
  const [faculties, setFaculties] = useState([]);
  const [broadcastLoading, setBroadcastLoading] = useState(true);
  const [broadcastSubmitting, setBroadcastSubmitting] = useState(false);
  const [broadcastForm, setBroadcastForm] = useState(EMPTY_BROADCAST_FORM);
  const [broadcastErrors, setBroadcastErrors] = useState({});

  const [broadcastRevision, setBroadcastRevision] = useState(0);

  const loadBroadcastData = useCallback(() => {
    setBroadcastLoading(true);
    setBroadcastRevision((prev) => prev + 1);
  }, []);

  useEffect(() => {
    let active = true;

    Promise.all([
      notificationApi.getBroadcastNotifications(),
      notificationApi.getFaculties(),
    ])
      .then(([list, facultyList]) => {
        if (!active) return;
        setBroadcasts(list);
        setFaculties(facultyList);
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

  const facultyNameMap = useMemo(() => {
    const map = {};
    faculties.forEach((f) => {
      map[Number(f.id)] = f.name || f.facultyName || f.code || `Khoa #${f.id}`;
    });
    return map;
  }, [faculties]);

  const toggleFacultySelection = (facultyId) => {
    const idNum = Number(facultyId);
    setBroadcastForm((prev) => {
      const exists = prev.facultyIds.includes(idNum);
      const nextIds = exists
        ? prev.facultyIds.filter((id) => id !== idNum)
        : [...prev.facultyIds, idNum];
      return { ...prev, facultyIds: nextIds };
    });
    if (broadcastErrors.facultyIds) {
      setBroadcastErrors((prev) => ({ ...prev, facultyIds: undefined }));
    }
  };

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
    if (
      broadcastForm.targetScope === "FACULTY" &&
      broadcastForm.facultyIds.length === 0
    ) {
      errs.facultyIds = "Vui lòng chọn ít nhất một Khoa đào tạo";
    }
    setBroadcastErrors(errs);
    return Object.keys(errs).length === 0;
  };

  const handleSaveBroadcast = async (targetStatus) => {
    if (broadcastSubmitting || !validateBroadcast()) return;

    const payload = {
      topic: broadcastForm.topic.trim() || null,
      title: broadcastForm.title.trim(),
      content: broadcastForm.content.trim(),
      targetScope: broadcastForm.targetScope,
      facultyIds:
        broadcastForm.targetScope === "FACULTY" ? broadcastForm.facultyIds : [],
      status: targetStatus,
    };

    try {
      setBroadcastSubmitting(true);
      if (broadcastForm.id) {
        await notificationApi.updateBroadcastNotification(broadcastForm.id, payload);
      } else {
        await notificationApi.createBroadcastNotification(payload);
      }
      showToast(
        targetStatus === "SENT"
          ? "Đã phát thông báo tới sinh viên thành công!"
          : "Đã lưu bản nháp thông báo.",
        "success"
      );
      setBroadcastForm(EMPTY_BROADCAST_FORM);
      setBroadcastErrors({});
      await loadBroadcastData();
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
      targetScope: item.targetScope === "FACULTY" ? "FACULTY" : "ALL",
      facultyIds: Array.isArray(item.facultyIds) ? item.facultyIds.map(Number) : [],
    });
    setBroadcastErrors({});
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  // ======================== TAB 2: QUẢN LÝ CẨM NANG ========================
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
        setHandbooks(list);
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
    setHandbookForm(EMPTY_HANDBOOK_FORM);
    setHandbookErrors({});
    setHandbookModalOpen(true);
  };

  const openEditHandbook = (item) => {
    setHandbookForm({
      id: item.id,
      title: item.title || "",
      topic: item.topic || "STRESS_MANAGEMENT",
      status: item.status || "PUBLISHED",
      content: item.content || "",
    });
    setHandbookErrors({});
    setHandbookModalOpen(true);
  };

  const handleSubmitHandbook = async (e) => {
    e.preventDefault();
    if (handbookSubmitting) return;

    const errs = {};
    if (!handbookForm.title.trim()) errs.title = "Vui lòng nhập tiêu đề bài viết";
    if (!handbookForm.topic) errs.topic = "Vui lòng chọn chủ đề";
    if (!handbookForm.content.trim()) errs.content = "Vui lòng nhập nội dung bài viết";
    if (Object.keys(errs).length > 0) {
      setHandbookErrors(errs);
      return;
    }

    const payload = {
      title: handbookForm.title.trim(),
      topic: handbookForm.topic,
      status: handbookForm.status,
      content: handbookForm.content.trim(),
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
      await loadHandbooks();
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
      await loadHandbooks();
    } catch (err) {
      showToast(
        err?.response?.data?.message ||
          err?.message ||
          "Không thể cập nhật trạng thái bài viết.",
        "error"
      );
    }
  };

  const handleDeleteHandbook = async (item) => {
    if (!window.confirm(`Bạn có chắc muốn xóa bài viết "${item.title}"?`)) return;
    try {
      await notificationApi.deleteHandbook(item.id);
      showToast("Đã xóa bài viết cẩm nang.", "success");
      await loadHandbooks();
    } catch (err) {
      showToast(
        err?.response?.data?.message ||
          err?.message ||
          "Không thể xóa bài viết.",
        "error"
      );
    }
  };

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 py-5 space-y-5">
      <Toast toast={toast} onClose={() => setToast(null)} />

      {/* HEADER */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h1 className="text-xl sm:text-2xl font-bold text-slate-900 tracking-tight">
            Trung tâm Thông báo & Cẩm nang tinh thần
          </h1>
          <p className="text-xs sm:text-sm text-slate-500 mt-0.5">
            Phát thông báo toàn trường / theo Khoa và quản lý bài viết cẩm nang chăm sóc sức khỏe tinh thần.
          </p>
        </div>

        {/* TABS */}
        <div className="inline-flex rounded-xl border border-slate-200 bg-white p-1 shadow-xs self-start sm:self-auto">
          <button
            type="button"
            onClick={() => setActiveTab("broadcast")}
            className={`inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg text-xs font-semibold transition-colors ${
              activeTab === "broadcast"
                ? "bg-blue-600 text-white shadow-xs"
                : "text-slate-600 hover:bg-slate-100"
            }`}
          >
            <Bell className="w-4 h-4" />
            <span>Phát thông báo</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab("handbooks")}
            className={`inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg text-xs font-semibold transition-colors ${
              activeTab === "handbooks"
                ? "bg-blue-600 text-white shadow-xs"
                : "text-slate-600 hover:bg-slate-100"
            }`}
          >
            <BookOpen className="w-4 h-4" />
            <span>Quản lý Cẩm nang tinh thần</span>
          </button>
        </div>
      </div>

      {/* ================= TAB 1: PHÁT THÔNG BÁO ================= */}
      {activeTab === "broadcast" && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
          {/* Form soạn thông báo */}
          <section className="lg:col-span-5 bg-white rounded-xl border border-slate-200/80 shadow-xs overflow-hidden">
            <div className="px-5 py-3.5 border-b border-slate-100 bg-slate-50/70 flex items-center justify-between">
              <h2 className="text-sm font-bold text-slate-800">
                {broadcastForm.id ? "Chỉnh sửa bản nháp thông báo" : "Soạn thông báo mới"}
              </h2>
              {broadcastForm.id && (
                <button
                  type="button"
                  onClick={() => {
                    setBroadcastForm(EMPTY_BROADCAST_FORM);
                    setBroadcastErrors({});
                  }}
                  className="text-xs font-medium text-slate-500 hover:text-slate-800"
                >
                  Hủy sửa
                </button>
              )}
            </div>

            <div className="p-5 space-y-4 text-xs">
              <div>
                <label className="block font-bold text-slate-700 uppercase tracking-wider mb-1">
                  Chủ đề (tùy chọn)
                </label>
                <input
                  type="text"
                  maxLength={50}
                  value={broadcastForm.topic}
                  onChange={(e) =>
                    setBroadcastForm((prev) => ({ ...prev, topic: e.target.value }))
                  }
                  placeholder="VD: Khảo sát DASS-21, Tuần lễ sức khỏe tinh thần..."
                  className="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                />
              </div>

              <div>
                <label className="block font-bold text-slate-700 uppercase tracking-wider mb-1">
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
                  className={`w-full px-3 py-2 text-sm border rounded-lg focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 ${
                    broadcastErrors.title
                      ? "border-red-400 bg-red-50/30"
                      : "border-slate-300"
                  }`}
                />
                {broadcastErrors.title && (
                  <p className="mt-1 text-red-600 font-medium">{broadcastErrors.title}</p>
                )}
              </div>

              <div>
                <label className="block font-bold text-slate-700 uppercase tracking-wider mb-1">
                  Nội dung chi tiết <span className="text-red-500">*</span>
                </label>
                <textarea
                  rows={4}
                  value={broadcastForm.content}
                  onChange={(e) => {
                    setBroadcastForm((prev) => ({ ...prev, content: e.target.value }));
                    if (broadcastErrors.content) {
                      setBroadcastErrors((prev) => ({ ...prev, content: undefined }));
                    }
                  }}
                  placeholder="Nhập nội dung thông báo gửi đến sinh viên..."
                  className={`w-full px-3 py-2 text-sm border rounded-lg focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 ${
                    broadcastErrors.content
                      ? "border-red-400 bg-red-50/30"
                      : "border-slate-300"
                  }`}
                />
                {broadcastErrors.content && (
                  <p className="mt-1 text-red-600 font-medium">{broadcastErrors.content}</p>
                )}
              </div>

              {/* Phạm vi nhận thông báo: Toàn trường hoặc Theo Khoa */}
              <div className="space-y-2">
                <label className="block font-bold text-slate-700 uppercase tracking-wider">
                  Phạm vi người nhận
                </label>
                <div className="grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    onClick={() =>
                      setBroadcastForm((prev) => ({
                        ...prev,
                        targetScope: "ALL",
                        facultyIds: [],
                      }))
                    }
                    className={`flex items-center justify-center gap-1.5 px-3 py-2 rounded-lg border font-semibold transition-colors ${
                      broadcastForm.targetScope === "ALL"
                        ? "bg-blue-50 text-blue-700 border-blue-300"
                        : "bg-white text-slate-600 border-slate-200 hover:bg-slate-50"
                    }`}
                  >
                    <Users className="w-4 h-4" />
                    <span>Toàn trường</span>
                  </button>
                  <button
                    type="button"
                    onClick={() =>
                      setBroadcastForm((prev) => ({
                        ...prev,
                        targetScope: "FACULTY",
                      }))
                    }
                    className={`flex items-center justify-center gap-1.5 px-3 py-2 rounded-lg border font-semibold transition-colors ${
                      broadcastForm.targetScope === "FACULTY"
                        ? "bg-blue-50 text-blue-700 border-blue-300"
                        : "bg-white text-slate-600 border-slate-200 hover:bg-slate-50"
                    }`}
                  >
                    <Building2 className="w-4 h-4" />
                    <span>Theo Khoa</span>
                  </button>
                </div>

                {broadcastForm.targetScope === "FACULTY" && (
                  <div className="p-3 rounded-lg bg-slate-50 border border-slate-200 space-y-2">
                    <p className="font-semibold text-slate-700">
                      Chọn các Khoa nhận thông báo ({broadcastForm.facultyIds.length} đã chọn):
                    </p>
                    {faculties.length === 0 ? (
                      <p className="text-slate-400 italic">Chưa có danh sách Khoa.</p>
                    ) : (
                      <div className="max-h-40 overflow-y-auto space-y-1.5 pr-1">
                        {faculties.map((f) => {
                          const checked = broadcastForm.facultyIds.includes(Number(f.id));
                          return (
                            <label
                              key={f.id}
                              className="flex items-center gap-2 p-1.5 rounded hover:bg-white cursor-pointer"
                            >
                              <input
                                type="checkbox"
                                checked={checked}
                                onChange={() => toggleFacultySelection(f.id)}
                                className="rounded border-slate-300 text-blue-600 focus:ring-blue-500"
                              />
                              <span className="text-slate-700 font-medium">
                                {f.name || f.facultyName}
                              </span>
                              {(f.code || f.facultyCode) && (
                                <span className="text-[11px] font-mono text-slate-400 ml-auto">
                                  {f.code || f.facultyCode}
                                </span>
                              )}
                            </label>
                          );
                        })}
                      </div>
                    )}
                    {broadcastErrors.facultyIds && (
                      <p className="text-red-600 font-medium">{broadcastErrors.facultyIds}</p>
                    )}
                  </div>
                )}
              </div>

              <div className="pt-2 flex items-center justify-end gap-2.5 border-t border-slate-100">
                <button
                  type="button"
                  disabled={broadcastSubmitting}
                  onClick={() => handleSaveBroadcast("DRAFT")}
                  className="inline-flex items-center gap-1.5 px-3.5 py-2 font-semibold text-slate-700 bg-white border border-slate-300 rounded-lg hover:bg-slate-50 disabled:opacity-50"
                >
                  <Save className="w-3.5 h-3.5" />
                  <span>Lưu nháp</span>
                </button>
                <button
                  type="button"
                  disabled={broadcastSubmitting}
                  onClick={() => handleSaveBroadcast("SENT")}
                  className="inline-flex items-center gap-1.5 px-4 py-2 font-bold text-white bg-blue-600 hover:bg-blue-700 rounded-lg disabled:opacity-50 shadow-xs"
                >
                  <Send className="w-3.5 h-3.5" />
                  <span>Phát thông báo</span>
                </button>
              </div>
            </div>
          </section>

          {/* Lịch sử phát thông báo */}
          <section className="lg:col-span-7 bg-white rounded-xl border border-slate-200/80 shadow-xs overflow-hidden">
            <div className="px-5 py-3.5 border-b border-slate-100 bg-slate-50/70 flex items-center justify-between">
              <h2 className="text-sm font-bold text-slate-800">
                Lịch sử thông báo ({broadcasts.length})
              </h2>
              <button
                type="button"
                onClick={loadBroadcastData}
                disabled={broadcastLoading}
                className="inline-flex items-center gap-1 text-xs font-semibold text-slate-600 hover:text-slate-900"
              >
                <RefreshCw
                  className={`w-3.5 h-3.5 ${broadcastLoading ? "animate-spin" : ""}`}
                />
                <span>Làm mới</span>
              </button>
            </div>

            {broadcastLoading ? (
              <div className="p-10 text-center text-xs text-slate-400">
                Đang tải lịch sử thông báo...
              </div>
            ) : broadcasts.length === 0 ? (
              <div className="p-12 text-center text-xs text-slate-400 space-y-1.5">
                <Bell className="w-8 h-8 mx-auto text-slate-300" />
                <p className="font-semibold text-slate-600">Chưa có thông báo nào</p>
              </div>
            ) : (
              <div className="divide-y divide-slate-100 max-h-[620px] overflow-y-auto">
                {broadcasts.map((item) => {
                  const isSent = item.status === "SENT";
                  const scopeLabel =
                    item.targetScope === "FACULTY"
                      ? `Theo Khoa (${(item.facultyIds || [])
                          .map((id) => facultyNameMap[Number(id)] || `#${id}`)
                          .join(", ")})`
                      : "Toàn trường";
                  return (
                    <div key={item.id} className="p-4 hover:bg-slate-50/70 space-y-2">
                      <div className="flex flex-wrap items-start justify-between gap-2">
                        <div className="space-y-0.5 min-w-0 flex-1">
                          <div className="flex flex-wrap items-center gap-2">
                            <span
                              className={`px-2 py-0.5 rounded-full text-[11px] font-semibold border ${
                                isSent
                                  ? "bg-emerald-50 text-emerald-700 border-emerald-200"
                                  : "bg-amber-50 text-amber-700 border-amber-200"
                              }`}
                            >
                              {isSent ? "Đã phát" : "Bản nháp"}
                            </span>
                            {item.topic && (
                              <span className="px-2 py-0.5 rounded bg-slate-100 text-slate-600 text-[11px] font-medium">
                                {item.topic}
                              </span>
                            )}
                          </div>
                          <h3 className="text-sm font-bold text-slate-800">{item.title}</h3>
                        </div>

                        {!isSent && (
                          <button
                            type="button"
                            onClick={() => handleEditDraft(item)}
                            className="inline-flex items-center gap-1 px-2.5 py-1 text-xs font-semibold text-blue-700 bg-blue-50 hover:bg-blue-100 border border-blue-200 rounded-lg"
                          >
                            <Edit3 className="w-3.5 h-3.5" />
                            <span>Sửa nháp</span>
                          </button>
                        )}
                      </div>

                      <p className="text-xs text-slate-600 line-clamp-2">{item.content}</p>

                      <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-[11px] text-slate-500">
                        <span>
                          Phạm vi: <strong className="text-slate-700">{scopeLabel}</strong>
                        </span>
                        {isSent && (
                          <span>
                            Số người nhận:{" "}
                            <strong className="text-blue-700">{item.recipientCount ?? 0}</strong>
                          </span>
                        )}
                        <span>Thời gian: {formatDateTime(item.createdAt)}</span>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </section>
        </div>
      )}

      {/* ================= TAB 2: QUẢN LÝ CẨM NANG TINH THẦN ================= */}
      {activeTab === "handbooks" && (
        <div className="space-y-4">
          {/* Thanh lọc + Thêm bài */}
          <div className="bg-white rounded-xl border border-slate-200/80 p-3.5 shadow-xs flex flex-wrap items-center justify-between gap-3">
            <div className="flex flex-wrap items-center gap-2.5 flex-1">
              <div className="relative min-w-[200px] flex-1 max-w-xs">
                <Search className="w-3.5 h-3.5 text-slate-400 absolute left-2.5 top-1/2 -translate-y-1/2" />
                <input
                  type="text"
                  value={handbookFilter.keyword}
                  onChange={(e) =>
                    setHandbookFilter((prev) => ({ ...prev, keyword: e.target.value }))
                  }
                  placeholder="Tìm tiêu đề hoặc nội dung..."
                  className="w-full pl-8 pr-3 py-1.5 text-xs sm:text-sm border border-slate-200 rounded-lg"
                />
              </div>

              <select
                value={handbookFilter.topic}
                onChange={(e) =>
                  setHandbookFilter((prev) => ({ ...prev, topic: e.target.value }))
                }
                className="px-3 py-1.5 text-xs sm:text-sm border border-slate-200 rounded-lg bg-white"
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
                className="px-3 py-1.5 text-xs sm:text-sm border border-slate-200 rounded-lg bg-white"
              >
                <option value="">Tất cả trạng thái</option>
                <option value="PUBLISHED">Đang hiển thị (PUBLISHED)</option>
                <option value="HIDDEN">Đang ẩn (HIDDEN)</option>
              </select>
            </div>

            <button
              type="button"
              onClick={openCreateHandbook}
              className="inline-flex items-center gap-1.5 px-4 py-2 text-xs font-bold text-white bg-blue-600 hover:bg-blue-700 rounded-lg shadow-xs"
            >
              <Plus className="w-4 h-4" />
              <span>Thêm bài viết mới</span>
            </button>
          </div>

          {/* Danh sách bài viết */}
          <div className="bg-white rounded-xl border border-slate-200/80 shadow-xs overflow-hidden">
            {handbookLoading ? (
              <div className="p-12 text-center text-xs text-slate-400">
                Đang tải danh sách cẩm nang...
              </div>
            ) : handbooks.length === 0 ? (
              <div className="p-12 text-center text-xs text-slate-400 space-y-1.5">
                <BookOpen className="w-8 h-8 mx-auto text-slate-300" />
                <p className="font-semibold text-slate-600">
                  Chưa có bài viết cẩm nang phù hợp
                </p>
              </div>
            ) : (
              <div className="divide-y divide-slate-100">
                {handbooks.map((item) => {
                  const isPublished = item.status === "PUBLISHED";
                  return (
                    <div
                      key={item.id}
                      className="p-4 sm:p-5 hover:bg-slate-50/60 flex flex-col sm:flex-row sm:items-center justify-between gap-4"
                    >
                      <div className="space-y-1.5 min-w-0 flex-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <span
                            className={`px-2 py-0.5 rounded-full text-[11px] font-semibold border ${
                              isPublished
                                ? "bg-emerald-50 text-emerald-700 border-emerald-200"
                                : "bg-slate-100 text-slate-600 border-slate-200"
                            }`}
                          >
                            {isPublished ? "Đang đăng" : "Đang ẩn"}
                          </span>
                          <span className="px-2 py-0.5 rounded bg-purple-50 text-purple-700 border border-purple-200 text-[11px] font-semibold">
                            {TOPIC_LABEL_MAP[item.topic] || item.topic}
                          </span>
                        </div>
                        <h3 className="text-sm font-bold text-slate-900">{item.title}</h3>
                        <p className="text-xs text-slate-600 line-clamp-2">{item.content}</p>
                        <p className="text-[11px] text-slate-400">
                          Đăng ngày: {formatDateTime(item.publishedAt)}
                          {item.publisherName ? ` · ${item.publisherName}` : ""}
                        </p>
                      </div>

                      <div className="flex items-center gap-2 shrink-0">
                        <button
                          type="button"
                          onClick={() => handleToggleHandbookStatus(item)}
                          className="inline-flex items-center gap-1 px-3 py-1.5 text-xs font-semibold text-slate-700 bg-white border border-slate-200 hover:bg-slate-50 rounded-lg"
                          title={isPublished ? "Ẩn bài viết" : "Hiển thị bài viết"}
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
                          className="inline-flex items-center gap-1 px-3 py-1.5 text-xs font-semibold text-blue-700 bg-blue-50 hover:bg-blue-100 border border-blue-200 rounded-lg"
                        >
                          <Edit3 className="w-3.5 h-3.5" />
                          <span>Sửa</span>
                        </button>
                        <button
                          type="button"
                          onClick={() => handleDeleteHandbook(item)}
                          className="inline-flex items-center gap-1 px-3 py-1.5 text-xs font-semibold text-rose-700 bg-rose-50 hover:bg-rose-100 border border-rose-200 rounded-lg"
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

      {/* MODAL THÊM / SỬA CẨM NANG */}
      {handbookModalOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-xs"
          role="dialog"
          aria-modal="true"
        >
          <div className="bg-white rounded-2xl shadow-xl border border-slate-200 max-w-2xl w-full overflow-hidden">
            <div className="px-5 py-4 border-b border-slate-100 bg-slate-50 flex items-center justify-between">
              <h3 className="text-sm font-bold text-slate-800">
                {handbookForm.id
                  ? "Chỉnh sửa bài viết Cẩm nang"
                  : "Thêm bài viết Cẩm nang tinh thần"}
              </h3>
              <button
                type="button"
                onClick={() => setHandbookModalOpen(false)}
                className="p-1.5 text-slate-400 hover:text-slate-600 rounded-lg"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleSubmitHandbook} className="p-5 space-y-4 text-xs">
              <div>
                <label className="block font-bold text-slate-700 uppercase tracking-wider mb-1">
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
                  className="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg"
                />
                {handbookErrors.title && (
                  <p className="mt-1 text-red-600 font-medium">{handbookErrors.title}</p>
                )}
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block font-bold text-slate-700 uppercase tracking-wider mb-1">
                    Chủ đề tinh thần <span className="text-red-500">*</span>
                  </label>
                  <select
                    value={handbookForm.topic}
                    onChange={(e) =>
                      setHandbookForm((prev) => ({ ...prev, topic: e.target.value }))
                    }
                    className="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg bg-white"
                  >
                    {HANDBOOK_TOPICS.map((t) => (
                      <option key={t.value} value={t.value}>
                        {t.label}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="block font-bold text-slate-700 uppercase tracking-wider mb-1">
                    Trạng thái hiển thị
                  </label>
                  <select
                    value={handbookForm.status}
                    onChange={(e) =>
                      setHandbookForm((prev) => ({ ...prev, status: e.target.value }))
                    }
                    className="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg bg-white"
                  >
                    <option value="PUBLISHED">Đăng công khai (PUBLISHED)</option>
                    <option value="HIDDEN">Ẩn tạm thời (HIDDEN)</option>
                  </select>
                </div>
              </div>

              <div>
                <label className="block font-bold text-slate-700 uppercase tracking-wider mb-1">
                  Nội dung bài viết <span className="text-red-500">*</span>
                </label>
                <textarea
                  rows={6}
                  value={handbookForm.content}
                  onChange={(e) => {
                    setHandbookForm((prev) => ({ ...prev, content: e.target.value }));
                    if (handbookErrors.content) {
                      setHandbookErrors((prev) => ({ ...prev, content: undefined }));
                    }
                  }}
                  placeholder="Nhập nội dung hướng dẫn chi tiết cho sinh viên..."
                  className="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg"
                />
                {handbookErrors.content && (
                  <p className="mt-1 text-red-600 font-medium">{handbookErrors.content}</p>
                )}
              </div>

              <div className="pt-3 border-t border-slate-100 flex items-center justify-end gap-2.5">
                <button
                  type="button"
                  onClick={() => setHandbookModalOpen(false)}
                  className="px-4 py-2 font-semibold text-slate-600 hover:bg-slate-100 rounded-lg"
                >
                  Hủy
                </button>
                <button
                  type="submit"
                  disabled={handbookSubmitting}
                  className="px-4 py-2 font-bold text-white bg-blue-600 hover:bg-blue-700 rounded-lg disabled:opacity-50"
                >
                  {handbookSubmitting ? "Đang lưu..." : "Lưu bài viết"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
