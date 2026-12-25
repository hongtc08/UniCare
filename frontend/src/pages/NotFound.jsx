import { Link } from "react-router-dom";
import { useAuth } from "../hooks/useAuth";
import { ROLE_HOME } from "../config/roles";

export default function NotFound() {
  const { user, isAuthenticated } = useAuth();
  const home = isAuthenticated ? ROLE_HOME[user?.role] || "/profile" : "/login";
  return <main className="min-h-[60vh] flex items-center justify-center p-6">
    <section className="text-center max-w-md space-y-4" aria-labelledby="not-found-title">
      <p className="text-5xl font-bold text-blue-600">404</p>
      <h1 id="not-found-title" className="text-2xl font-bold text-slate-900">Không tìm thấy trang</h1>
      <p className="text-sm text-slate-600">Đường dẫn không tồn tại hoặc đã được thay đổi.</p>
      <Link className="button primary" to={home}>Về trang chủ</Link>
    </section>
  </main>;
}
