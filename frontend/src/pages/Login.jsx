import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { useAuth } from "../hooks/useAuth";
import authApi from "../api/authApi";
import {
  AlertCircle,
  CalendarCheck,
  Eye,
  EyeOff,
  Heart,
  Loader2,
  Lock,
  ShieldCheck,
  Sparkles,
  User,
} from "lucide-react";

const BRAND_HIGHLIGHTS = [
  {
    Icon: Sparkles,
    title: "Đánh giá DASS-21 & Tóm tắt AI",
  },
  {
    Icon: CalendarCheck,
    title: "Đặt lịch tư vấn tâm lý 1–1",
  },
  {
    Icon: ShieldCheck,
    title: "Bảo mật thông tin tuyệt đối",
  },
];

const Login = () => {
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [errorMessage, setErrorMessage] = useState("");
  const [loading, setLoading] = useState(false);

  const { login } = useAuth();
  const navigate = useNavigate();

  const handleNavigateByRole = (role) => {
    switch (role) {
      case "SINH_VIEN":
        navigate("/dashboard");
        break;
      case "NHAN_VIEN_Y_TE":
        navigate("/medical-list");
        break;
      case "BAN_QUAN_LY":
        navigate("/dashboard");
        break;
      default:
        navigate("/dashboard");
        break;
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setErrorMessage("");
    if (!username.trim() || !password.trim()) {
      setErrorMessage("Vui lòng nhập tên đăng nhập và mật khẩu, không chỉ chứa khoảng trắng.");
      return;
    }
    setLoading(true);

    try {
      const response = await authApi.login({
        username: username.trim(),
        password: password,
      });

      const data = response?.data ?? response;
      const { token, role, fullName } = data;
      const userId = data.userId || data.id;

      login({ username: username.trim(), fullName, role, userId: userId || undefined }, token);
      handleNavigateByRole(role);
    } catch (error) {
      const message =
        error.response?.data?.message ||
        (error.response?.status === 401
          ? "Tên đăng nhập hoặc mật khẩu không chính xác."
          : error.response?.status === 403
            ? "Tài khoản của bạn đã bị khóa hoặc không có quyền truy cập."
            : "Không thể kết nối đến máy chủ. Vui lòng thử lại sau.");
      setErrorMessage(message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen w-full grid grid-cols-1 lg:grid-cols-12">
      {/* CỘT TRÁI — BRAND PANEL (MESH GRADIENT ĐA LỚP, ẨN TRÊN MOBILE) */}
      <div className="hidden lg:flex lg:col-span-5 xl:col-span-6 bg-gradient-to-br from-[#1D4ED8] via-[#3B66F5] to-[#4338CA] text-white p-10 xl:p-14 flex-col justify-between relative overflow-hidden">
        {/* 3 đốm sáng gradient mờ tạo chiều sâu */}
        <div
          aria-hidden="true"
          className="w-80 h-80 bg-cyan-300/25 rounded-full blur-3xl pointer-events-none select-none absolute -top-20 -right-20 z-0"
        />
        <div
          aria-hidden="true"
          className="w-96 h-96 bg-violet-400/30 rounded-full blur-3xl pointer-events-none select-none absolute -bottom-24 -left-24 z-0"
        />
        <div
          aria-hidden="true"
          className="w-64 h-64 bg-blue-300/20 rounded-full blur-2xl pointer-events-none select-none absolute top-1/2 right-8 -translate-y-1/2 z-0"
        />

        {/* 2 họa tiết hình tròn mờ đặt lệch góc */}
        <div
          aria-hidden="true"
          className="absolute -top-24 -right-24 w-80 h-80 rounded-full bg-white/10 pointer-events-none select-none z-0"
        />
        <div
          aria-hidden="true"
          className="absolute -bottom-28 -left-20 w-72 h-72 rounded-full bg-white/10 pointer-events-none select-none z-0"
        />

        {/* Họa tiết nhịp tim / sóng y tế tinh tế (Subtle ECG Wave SVG) */}
        <svg
          aria-hidden="true"
          viewBox="0 0 600 140"
          fill="none"
          className="w-full h-36 pointer-events-none select-none absolute bottom-16 left-0 z-0"
          preserveAspectRatio="none"
        >
          <path
            d="M0 80 H130 L155 80 L172 36 L192 114 L212 52 L228 80 H330 L355 80 L372 44 L390 106 L408 58 L424 80 H600"
            stroke="rgba(255,255,255,0.14)"
            strokeWidth="1.5"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
        </svg>

        <div className="relative z-10 max-w-md space-y-8 my-auto">
          {/* Logo UniCare */}
          <div className="flex items-center gap-3">
            <div className="w-11 h-11 rounded-2xl bg-white/15 backdrop-blur-md border border-white/20 flex items-center justify-center shrink-0">
              <Heart className="w-5 h-5 text-white" />
            </div>
            <div>
              <div className="text-xl font-bold leading-tight tracking-tight">
                UniCare
              </div>
              <div className="text-[10px] font-semibold uppercase tracking-widest text-blue-100/90 mt-0.5">
                Y TẾ HỌC ĐƯỜNG
              </div>
            </div>
          </div>

          <div>
            <h1 className="text-3xl xl:text-4xl font-bold leading-tight tracking-tight">
              Đồng hành cùng sức khỏe tinh thần sinh viên
            </h1>
            <p className="text-sm xl:text-[15px] text-blue-100/90 mt-3.5 leading-relaxed">
              Nền tảng sàng lọc tâm lý DASS-21, kết nối chuyên gia và quản lý hồ sơ sức khỏe học đường.
            </p>
          </div>

          {/* 3 thẻ tính năng glassmorphism */}
          <div className="space-y-3 pt-2">
            {BRAND_HIGHLIGHTS.map(({ Icon, title }) => (
              <div
                key={title}
                className="bg-white/10 backdrop-blur-md border border-white/15 hover:bg-white/15 transition-colors rounded-2xl p-3.5 flex items-center gap-3.5"
              >
                <div className="w-9 h-9 rounded-xl bg-white/15 flex items-center justify-center shrink-0">
                  <Icon className="w-4 h-4 text-white" />
                </div>
                <span className="text-sm font-medium text-white/95">{title}</span>
              </div>
            ))}
          </div>
        </div>

        <p className="relative z-10 text-xs text-blue-100/70">
          © 2026 UniCare · Hệ thống Y tế Học đường
        </p>
      </div>

      {/* CỘT PHẢI — KHU VỰC FORM ĐĂNG NHẬP (NỀN TRẮNG TINH) */}
      <div className="lg:col-span-7 xl:col-span-6 bg-white flex items-center justify-center p-6 sm:p-10 lg:p-14 relative overflow-hidden">
        <div className="relative z-10 w-full max-w-[420px]">
          {/* Logo gọn trên Mobile */}
          <div className="flex lg:hidden items-center gap-3 mb-8">
            <div className="w-10 h-10 rounded-xl bg-gradient-to-br from-[#2563EB] to-[#4F46E5] text-white flex items-center justify-center shadow-md shadow-blue-500/20 shrink-0">
              <Heart className="w-5 h-5" />
            </div>
            <div>
              <div className="text-lg font-bold text-slate-900 leading-tight tracking-tight">
                UniCare
              </div>
              <div className="text-[10px] font-semibold uppercase tracking-widest text-slate-500">
                Y TẾ HỌC ĐƯỜNG
              </div>
            </div>
          </div>

          <div>
            <div className="w-10 h-1 rounded-full bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] mb-4" />
            <h2 className="text-2xl font-bold text-slate-900 tracking-tight">
              Chào mừng trở lại
            </h2>
            <p className="text-sm text-slate-500 mt-1.5">
              Đăng nhập bằng tài khoản sinh viên hoặc cán bộ nhà trường
            </p>
          </div>

          <form onSubmit={handleSubmit} className="space-y-5 mt-8">
            <div>
              <label
                htmlFor="login-username"
                className="block text-sm font-semibold text-slate-700 mb-1.5"
              >
                Tên đăng nhập (MSSV / Mã NV)
              </label>
              <div className="relative">
                <span className="absolute inset-y-0 left-0 flex items-center pl-3.5 text-slate-400 pointer-events-none">
                  <User className="w-5 h-5" />
                </span>
                <input
                  id="login-username"
                  type="text"
                  required
                  disabled={loading}
                  className="w-full h-12 pl-11 pr-3.5 border border-slate-200 rounded-xl bg-slate-50/50 text-sm text-slate-900 placeholder:text-slate-400 focus:bg-white focus:outline-none focus:border-blue-500 focus:ring-4 focus:ring-blue-500/10 transition-all disabled:bg-slate-100 disabled:text-slate-500"
                  value={username}
                  onChange={(e) => setUsername(e.target.value)}
                  placeholder="VD: 24520579 hoặc NV001"
                  autoComplete="username"
                />
              </div>
            </div>

            <div>
              <label
                htmlFor="login-password"
                className="block text-sm font-semibold text-slate-700 mb-1.5"
              >
                Mật khẩu
              </label>
              <div className="relative">
                <span className="absolute inset-y-0 left-0 flex items-center pl-3.5 text-slate-400 pointer-events-none">
                  <Lock className="w-5 h-5" />
                </span>
                <input
                  id="login-password"
                  type={showPassword ? "text" : "password"}
                  required
                  disabled={loading}
                  className="w-full h-12 pl-11 pr-11 border border-slate-200 rounded-xl bg-slate-50/50 text-sm text-slate-900 placeholder:text-slate-400 focus:bg-white focus:outline-none focus:border-blue-500 focus:ring-4 focus:ring-blue-500/10 transition-all disabled:bg-slate-100 disabled:text-slate-500"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="••••••••"
                  autoComplete="current-password"
                />
                <button
                  type="button"
                  onClick={() => setShowPassword(!showPassword)}
                  tabIndex={-1}
                  aria-label={showPassword ? "Ẩn mật khẩu" : "Hiện mật khẩu"}
                  className="absolute inset-y-0 right-0 flex items-center pr-3.5 text-slate-400 hover:text-slate-600 transition-colors focus:outline-none"
                >
                  {showPassword ? (
                    <EyeOff className="w-5 h-5" />
                  ) : (
                    <Eye className="w-5 h-5" />
                  )}
                </button>
              </div>
            </div>

            {/* Thông báo lỗi nổi bật */}
            {errorMessage && (
              <div
                role="alert"
                className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 flex items-start gap-2.5 text-rose-700 text-sm"
              >
                <AlertCircle className="w-5 h-5 shrink-0 mt-0.5 text-rose-600" />
                <span>{errorMessage}</span>
              </div>
            )}

            <button
              type="submit"
              disabled={loading}
              className="w-full h-12 rounded-xl bg-gradient-to-r from-[#3B66F5] to-[#4F46E5] hover:brightness-105 active:scale-[0.99] text-white font-semibold text-sm shadow-lg shadow-blue-500/25 transition-all flex items-center justify-center gap-2 disabled:opacity-60 disabled:cursor-not-allowed"
            >
              {loading ? (
                <>
                  <Loader2 className="w-5 h-5 animate-spin" />
                  <span>Đang đăng nhập...</span>
                </>
              ) : (
                <span>Đăng nhập</span>
              )}
            </button>
          </form>

          <div className="border-t border-slate-100 mt-6 pt-5">
            <p className="text-xs text-slate-500 text-center text-balance leading-relaxed">
              Quên mật khẩu? Vui lòng liên hệ Phòng CTSV để được hỗ trợ.
            </p>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Login;
