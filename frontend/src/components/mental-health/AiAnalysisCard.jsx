import { CalendarDays, HeartHandshake, Info, Sparkles } from "lucide-react";
import { Link } from "react-router-dom";
import "./AiAnalysisCard.css";

const labels = { OPTIONAL: "Tùy chọn", RECOMMENDED: "Nên đặt lịch", URGENT: "Nên đặt lịch sớm" };
const sections = [["overview", "Nhận xét tổng quan"], ["emotionalTrend", "Xu hướng cảm xúc"], ["selfCareAdvice", "Gợi ý tự chăm sóc"]];

export default function AiAnalysisCard({ analysis, onReanalyze, loading = false, showBookingButton = false, hasSevereScore = false, error = "" }) {
  const level = analysis?.recommendationLevel;
  const book = showBookingButton && (hasSevereScore || level === "RECOMMENDED" || level === "URGENT");
  const canAnalyze = Boolean(onReanalyze && (!analysis || analysis.isFallback));

  return <section className={analysis ? "ai-analysis" : "ai-analysis ai-analysis-empty"} aria-label="Phân tích AI" aria-busy={loading}>
    <header className="ai-analysis-heading">
      <h3>Phân tích kết quả DASS-21</h3>
      {labels[level] && <span className="ai-analysis-badge" data-level={level}>{labels[level]}</span>}
    </header>
    {analysis?.isFallback && <p className="ai-analysis-fallback">Nhận xét dự phòng (Hệ thống AI tạm bận)</p>}
    {analysis ? <dl className="ai-analysis-sections">
      {sections.map(([field, label]) => <div key={field}><dt>{label}</dt><dd>{analysis[field] || "Chưa có nhận xét."}</dd></div>)}
    </dl> : hasSevereScore ? <div className="ai-analysis-support">
      <HeartHandshake size={21} aria-hidden="true" />
      <div>
        <h4>Bạn có thể tìm sự hỗ trợ</h4>
        <p>Chuyên gia tâm lý của trường có thể lắng nghe và cùng bạn tìm hướng hỗ trợ phù hợp. Bạn có thể đặt lịch để trao đổi sớm.</p>
        {canAnalyze && <p className="ai-analysis-availability">Lần đánh giá này chưa có nhận xét AI.</p>}
      </div>
    </div> : <p>Lần đánh giá này chưa có nhận xét AI.</p>}
    {error && <p className="ai-analysis-error" role="alert">{error}</p>}
    {canAnalyze && <div className="ai-analysis-actions">
      <button className="button secondary" type="button" disabled={loading} onClick={onReanalyze}>
        <Sparkles size={16} aria-hidden="true" />
        {loading ? "Đang phân tích…" : analysis ? "Thử phân tích lại bằng AI" : "Tạo phân tích AI ngay"}
      </button>
    </div>}
    <footer className="ai-analysis-footer">
      <p className="ai-analysis-disclaimer"><Info size={16} aria-hidden="true" />
        Chỉ mang tính sàng lọc tham khảo, không thay thế chẩn đoán y khoa.
      </p>
      {book && <Link className="button primary" to="/lich-kham">
        <CalendarDays size={18} aria-hidden="true" /> Đặt lịch tư vấn tâm lý ngay
      </Link>}
    </footer>
  </section>;
}
