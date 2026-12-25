import { normalizeSearch } from "../../utils/search";
import { useState } from "react";
import {
  FileSpreadsheet,
  GraduationCap,
  KeyRound,
  LockKeyhole,
  LockKeyholeOpen,
  Pencil,
  Plus,
  RefreshCw,
  ShieldCheck,
  Users,
} from "lucide-react";
import { useAuth } from "../../hooks/useAuth";
import { useResource } from "../../hooks/useResource";
import { adminApi } from "../../api/adminApi";
import { ROLE_LABELS, roleOptions } from "../../config/roles";
import ImportStudentsModal from "../../components/admin/ImportStudentsModal";
import ClassManagementModal from "../../components/admin/ClassManagementModal";
import {
  ConfirmAction,
  DataTable,
  Feedback,
  RecordForm,
  SearchField,
} from "../../components/admin/AdminUI";

const staffTitles = [
  { value: "CHUYEN_GIA_TAM_LY", label: "Chuyên gia tâm lý" },
];
const staffSpecialties = [
  { value: "TAM_LY", label: "Tâm lý" },
];

function includeExisting(options, value, label = value) {
  return value && !options.some((option) => String(option.value) === String(value))
    ? [...options, { value, label }]
    : options;
}

const USERNAME_REGEX = /^[a-zA-Z0-9._-]{3,20}$/;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_REGEX = /^0\d{9,10}$/;

function validateAccountForm(cleaned, isEditing) {
  const errs = {};
  const fullName = String(cleaned.fullName || "").trim();
  if (fullName.length < 2) {
    errs.fullName = "Họ và tên phải có ít nhất 2 ký tự (không chỉ chứa khoảng trắng).";
  }

  if (!isEditing) {
    const username = String(cleaned.username || "").trim();
    if (!USERNAME_REGEX.test(username)) {
      errs.username =
        "Tên đăng nhập chỉ gồm 3–20 ký tự không dấu, số (không chứa khoảng trắng).";
    }
  }

  const email = String(cleaned.email || "").trim();
  if (email && !EMAIL_REGEX.test(email)) {
    errs.email = "Email không đúng định dạng hợp lệ.";
  }

  const phone = String(cleaned.phoneNumber || "").trim();
  if (phone && !PHONE_REGEX.test(phone)) {
    errs.phoneNumber =
      "Số điện thoại không hợp lệ (gồm 10–11 chữ số, bắt đầu bằng số 0).";
  }

  return errs;
}

export default function Accounts() {
  const { user } = useAuth();
  const { records, loading, error, reload } = useResource("accounts");
  const [query, setQuery] = useState("");
  const [role, setRole] = useState("");
  const [status, setStatus] = useState("");
  const [page, setPage] = useState(1);
  const [editing, setEditing] = useState(null);
  const classes = useResource("classes", Boolean(editing));
  const [action, setAction] = useState(null);
  const [importOpen, setImportOpen] = useState(false);
  const [classModalOpen, setClassModalOpen] = useState(false);
  const [message, setMessage] = useState("");

  const filtered = records.filter(
    (record) =>
      normalizeSearch(`${record.fullName} ${record.username}`).includes(
        normalizeSearch(query),
      ) &&
      (!role || record.role === role) &&
      (!status || record.status === status),
  );

  function changeFilter(setter, value) {
    setter(value);
    setPage(1);
  }

  const defaultClassId = classes.records[0]?.id ? String(classes.records[0].id) : "";

  async function save(values) {
    let payload = values;
    if (values.role === "NHAN_VIEN_Y_TE") {
      payload = {
        ...values,
        title: values.title || "CHUYEN_GIA_TAM_LY",
        specialty: values.specialty || "TAM_LY",
      };
    } else if (values.role === "SINH_VIEN" && !values.classId && defaultClassId) {
      payload = {
        ...values,
        classId: defaultClassId,
      };
    }
    await adminApi.save("accounts", payload);
    setMessage(editing.id ? "Đã cập nhật tài khoản." : "Đã thêm tài khoản.");
    reload();
  }

  async function confirmAction() {
    if (action.type === "reset") {
      const result = await adminApi.resetPassword(action.record.id);
      setMessage(
        result?.message ||
          "Đã cấp lại mật khẩu mặc định theo chính sách hệ thống.",
      );
    } else {
      const nextStatus =
        action.record.status === "ACTIVE" ? "LOCKED" : "ACTIVE";
      await adminApi.setStatus(action.record, nextStatus);
      setMessage(
        nextStatus === "LOCKED"
          ? "Đã khóa tài khoản."
          : "Đã mở khóa tài khoản.",
      );
      reload();
    }
  }

  const columns = [
    {
      key: "fullName",
      label: "Người dùng",
      render: (record) => (
        <div className="person-cell">
          <span className={`avatar avatar-${record.role.toLowerCase()}`}>
            {record.fullName
              .split(" ")
              .filter(Boolean)
              .slice(-2)
              .map((part) => part[0])
              .join("")}
          </span>
          <div>
            <strong className="text-sm font-semibold text-slate-900">{record.fullName}</strong>
            <span className="text-xs text-slate-500 tabular-nums">
              {record.username?.toLowerCase() === user?.username?.toLowerCase()
                ? "Tài khoản của bạn"
                : `Mã: ${record.username}`}
            </span>
          </div>
        </div>
      ),
    },
    {
      key: "username",
      label: "Tên đăng nhập",
      render: (record) => (
        <span className="record-code">{record.username}</span>
      ),
    },
    {
      key: "role",
      label: "Vai trò",
      render: (record) => (
        <span className={`role-tag role-${record.role.toLowerCase()}`}>
          {ROLE_LABELS[record.role]}
        </span>
      ),
    },
    {
      key: "status",
      label: "Trạng thái",
      render: (record) => (
        <span
          className={`status-tag ${record.status === "ACTIVE" ? "active" : "locked"}`}
        >
          <i />
          {record.status === "ACTIVE" ? "Hoạt động" : "Đã khóa"}
        </span>
      ),
    },
    {
      key: "actions",
      label: "Thao tác",
      render: (record) => {
        const self = record.username?.toLowerCase() === user?.username?.toLowerCase();
        return (
          <div className="inline-flex items-center gap-1.5">
            <button
              type="button"
              className="w-8 h-8 rounded-lg inline-flex items-center justify-center border bg-blue-50/70 border-blue-200/70 text-blue-600 hover:bg-blue-100 transition-colors"
              aria-label={`Sửa ${record.fullName}`}
              title="Sửa tài khoản"
              onClick={() => setEditing(record)}
            >
              <Pencil size={15} />
            </button>
            <button
              type="button"
              className="w-8 h-8 rounded-lg inline-flex items-center justify-center border bg-amber-50/70 border-amber-200/70 text-amber-600 hover:bg-amber-100 transition-colors disabled:opacity-40"
              aria-label={`Đặt lại mật khẩu ${record.fullName}`}
              title={self ? "Đổi mật khẩu qua menu cá nhân" : "Đặt lại mật khẩu"}
              disabled={self}
              onClick={() => setAction({ type: "reset", record })}
            >
              <KeyRound size={15} />
            </button>
            <button
              type="button"
              className={`w-8 h-8 rounded-lg inline-flex items-center justify-center border transition-colors disabled:opacity-40 ${
                record.status === "ACTIVE"
                  ? "bg-rose-50/70 border-rose-200/70 text-rose-600 hover:bg-rose-100"
                  : "bg-emerald-50/70 border-emerald-200/70 text-emerald-600 hover:bg-emerald-100"
              }`}
              aria-label={`${record.status === "ACTIVE" ? "Khóa" : "Mở khóa"} ${record.fullName}`}
              title={
                self
                  ? "Không thể tự khóa tài khoản"
                  : record.status === "ACTIVE"
                    ? "Khóa tài khoản"
                    : "Mở khóa tài khoản"
              }
              disabled={self}
              onClick={() => setAction({ type: "status", record })}
            >
              {record.status === "ACTIVE" ? (
                <LockKeyhole size={15} />
              ) : (
                <LockKeyholeOpen size={15} />
              )}
            </button>
          </div>
        );
      },
    },
  ];

  const stats = [
    {
      label: "Tổng tài khoản",
      value: records.length,
      icon: Users,
      cardClass: "border-t-blue-500 bg-gradient-to-br from-white via-white to-blue-50/70",
      iconClass: "bg-blue-100/80 text-blue-600",
      valueClass: "text-slate-900",
    },
    {
      label: "Đang hoạt động",
      value: records.filter((record) => record.status === "ACTIVE").length,
      icon: ShieldCheck,
      cardClass: "border-t-emerald-500 bg-gradient-to-br from-white via-white to-emerald-50/70",
      iconClass: "bg-emerald-100/80 text-emerald-600",
      valueClass: "text-emerald-700",
    },
    {
      label: "Đã khóa",
      value: records.filter((record) => record.status === "LOCKED").length,
      icon: LockKeyhole,
      cardClass: "border-t-rose-500 bg-gradient-to-br from-white via-white to-rose-50/70",
      iconClass: "bg-rose-100/80 text-rose-600",
      valueClass: "text-rose-600",
    },
  ];

  return (
    <div className="w-full max-w-[1440px] mx-auto space-y-5">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900 tracking-tight m-0">
            Quản lý tài khoản
          </h1>
          <p className="text-xs sm:text-sm text-slate-500 mt-0.5 mb-0">
            Quản lý người dùng và quyền truy cập hệ thống UniCare.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2.5 self-start sm:self-auto">
          <button
            type="button"
            className="h-10 px-4 rounded-xl border border-slate-200 bg-white text-slate-700 text-sm font-semibold hover:border-blue-300 hover:bg-blue-50/60 hover:text-blue-700 transition-all inline-flex items-center gap-1.5"
            onClick={() => setClassModalOpen(true)}
          >
            <GraduationCap size={18} />
            <span>Quản lý lớp học</span>
          </button>
          <button
            type="button"
            className="h-10 px-4 rounded-xl border border-emerald-200 bg-emerald-50/70 text-emerald-700 text-sm font-semibold hover:bg-emerald-100/80 transition-all inline-flex items-center gap-1.5"
            onClick={() => setImportOpen(true)}
          >
            <FileSpreadsheet size={18} />
            <span>Import Excel SV</span>
          </button>
          <button
            type="button"
            className="h-10 px-4 rounded-xl bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] text-white text-sm font-semibold shadow-md shadow-blue-500/20 hover:opacity-95 transition-all inline-flex items-center gap-1.5"
            onClick={() =>
              setEditing({
                username: "",
                fullName: "",
                role: "SINH_VIEN",
                status: "ACTIVE",
              })
            }
          >
            <Plus size={18} />
            <span>Thêm tài khoản</span>
          </button>
        </div>
      </div>
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        {stats.map(({ label, value, icon: Icon, cardClass, iconClass, valueClass }) => (
          <div
            className={`rounded-2xl border border-slate-200/90 border-t-[3px] p-4 shadow-card hover:-translate-y-0.5 hover:shadow-md transition-all duration-200 flex items-center gap-4 ${cardClass}`}
            key={label}
          >
            <span className={`w-11 h-11 rounded-xl flex items-center justify-center shrink-0 ${iconClass}`}>
              <Icon size={22} />
            </span>
            <div>
              <p className="text-xs font-semibold uppercase tracking-wider text-slate-500 m-0">
                {label}
              </p>
              <strong className={`text-2xl font-bold tabular-nums leading-tight mt-0.5 block ${valueClass}`}>
                {loading || error ? "—" : value.toLocaleString("vi-VN")}
              </strong>
            </div>
          </div>
        ))}
      </div>
      <Feedback message={message} />
      <section
        className="bg-white rounded-2xl border border-slate-200/90 shadow-card overflow-hidden"
        aria-label="Danh sách tài khoản"
      >
        <div className="px-6 py-4 border-b border-slate-100 flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-[15px] font-bold text-slate-900 flex items-center gap-2 m-0">
              <span>Danh sách tài khoản</span>
              <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-blue-50 text-blue-700 border border-blue-200/80 tabular-nums">
                {filtered.length}
              </span>
            </h2>
            <p className="text-xs text-slate-500 mt-0.5 mb-0">
              Tra cứu, cập nhật và quản lý trạng thái người dùng.
            </p>
          </div>
          <button
            type="button"
            className="h-9 px-3.5 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700 inline-flex items-center gap-1.5 transition-colors disabled:opacity-50"
            onClick={reload}
            disabled={loading}
          >
            <RefreshCw size={15} className={loading ? "animate-spin text-blue-600" : ""} />
            <span>Tải lại</span>
          </button>
        </div>

        <div className="px-6 py-3.5 border-b border-slate-100 bg-slate-50/40 flex flex-wrap items-center gap-3">
          <div className="flex-1 min-w-[220px]">
            <SearchField
              value={query}
              onChange={(value) => changeFilter(setQuery, value)}
              placeholder="Tìm theo họ tên, tên đăng nhập…"
            />
          </div>
          <select
            aria-label="Lọc theo vai trò"
            value={role}
            onChange={(event) => changeFilter(setRole, event.target.value)}
            className="h-10 px-3 rounded-xl text-sm bg-white border border-slate-200 text-slate-700 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
          >
            <option value="">Tất cả vai trò</option>
            {roleOptions.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </select>
          <select
            aria-label="Lọc theo trạng thái"
            value={status}
            onChange={(event) => changeFilter(setStatus, event.target.value)}
            className="h-10 px-3 rounded-xl text-sm bg-white border border-slate-200 text-slate-700 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-600"
          >
            <option value="">Tất cả trạng thái</option>
            <option value="ACTIVE">Hoạt động</option>
            <option value="LOCKED">Đã khóa</option>
          </select>
        </div>
        <DataTable
          columns={columns}
          records={filtered}
          loading={loading}
          error={error}
          onRetry={reload}
          emptyText={query || role || status ? "Thử thay đổi từ khóa hoặc bộ lọc." : "Chưa có tài khoản. Chọn Thêm tài khoản để tạo mới."}
          page={page}
          onPageChange={setPage}
        />
      </section>
      <p className="privacy-note">
        <ShieldCheck size={16} />
        Phòng CTSV quản lý tài khoản và được xem hồ sơ tư vấn ở chế độ chỉ đọc tại Kết quả tư vấn (UC-13.C).
      </p>
      {editing && (
        <RecordForm
          title={editing.id ? "Chỉnh sửa tài khoản" : "Thêm tài khoản"}
          initialValues={{ ...editing, email: editing.email ?? "", phoneNumber: editing.phoneNumber ?? "" }}
          validate={(cleaned) => validateAccountForm(cleaned, Boolean(editing.id))}
          fields={(values) => [
            { name: "fullName", label: "Họ và tên", maxLength: 100 },
            {
              name: "username",
              label: "Tên đăng nhập / MSSV / Mã nhân viên",
              minLength: 3,
              maxLength: 20,
              disabled: Boolean(editing.id),
            },
            {
              name: "role",
              label: "Vai trò",
              options: roleOptions,
              defaultValue: "SINH_VIEN",
              hidePlaceholder: true,
              disabled: editing.username?.toLowerCase() === user?.username?.toLowerCase(),
            },
            ...(values.role === "SINH_VIEN" ? [{
              name: "classId",
              label: classes.loading ? "Lớp (đang tải…)" : "Lớp",
              defaultValue: defaultClassId,
              hidePlaceholder: true,
              options: includeExisting(
                classes.records.map(({ id, classCode, className }) => {
                  const code = String(classCode || "").trim();
                  const name = String(className || "").trim();
                  const label =
                    code && name && code.toLowerCase() !== name.toLowerCase()
                      ? `${code} · ${name}`
                      : code || name || `Lớp #${id}`;
                  return { value: id, label };
                }),
                editing.classId,
                editing.className || editing.classCode || String(editing.classId)
              ),
              optional: !editing.classId && !defaultClassId,
              disabled: classes.loading || Boolean(classes.error) || (!editing.classId && classes.records.length === 0),
            }] : []),
            ...(editing.id && values.role === "NHAN_VIEN_Y_TE" ? [
              { name: "title", label: "Chức danh", optional: true, options: includeExisting(staffTitles, editing.title) },
              { name: "specialty", label: "Chuyên môn", optional: true, options: includeExisting(staffSpecialties, editing.specialty) },
            ] : []),
            { name: "email", label: "Email", type: "email", maxLength: 100, optional: true },
            { name: "phoneNumber", label: "Số điện thoại", type: "tel", maxLength: 15, optional: true },
          ]}
          note={classes.error
            ? <>Chưa tải được danh sách lớp. <button type="button" className="button secondary" onClick={classes.reload}>Tải lại danh sách lớp</button></>
            : editing.id
              ? "Tên đăng nhập không thay đổi. Khóa/mở khóa qua thao tác riêng trong bảng."
              : "Tài khoản mới ở trạng thái hoạt động, mật khẩu mặc định: UniCare@123."
          }
          onSave={save}
          onClose={() => setEditing(null)}
          submitLabel={editing.id ? "Lưu thay đổi" : "Thêm tài khoản"}
        />
      )}
      {action && (
        <ConfirmAction
          title={
            action.type === "reset"
              ? "Reset mật khẩu?"
              : action.record.status === "ACTIVE"
                ? "Khóa tài khoản?"
                : "Mở khóa tài khoản?"
          }
          description={
            action.type === "reset"
              ? `Cấp lại mật khẩu mặc định UniCare@123 cho ${action.record.fullName} (${action.record.username}). Mật khẩu hiện tại sẽ không còn hiệu lực.`
              : `${action.record.fullName} (${action.record.username}) sẽ ${action.record.status === "ACTIVE" ? "không thể" : "có thể"} đăng nhập hệ thống.`
          }
          confirmLabel={
            action.type === "reset"
              ? "Reset mật khẩu"
              : action.record.status === "ACTIVE"
                ? "Khóa tài khoản"
                : "Mở khóa tài khoản"
          }
          danger={action.type === "status" && action.record.status === "ACTIVE"}
          onConfirm={confirmAction}
          onClose={() => setAction(null)}
        />
      )}
      <ImportStudentsModal
        isOpen={importOpen}
        onClose={() => setImportOpen(false)}
        onImported={(res) => {
          setMessage(`Đã import thành công ${res.successCount} tài khoản sinh viên.`);
          reload();
        }}
      />
      <ClassManagementModal
        isOpen={classModalOpen}
        onClose={() => setClassModalOpen(false)}
        onChanged={() => {
          classes.reload();
        }}
      />
    </div>
  );
}
